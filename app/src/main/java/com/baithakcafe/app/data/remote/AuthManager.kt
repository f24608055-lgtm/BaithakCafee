package com.baithakcafe.app.data.remote

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.baithakcafe.app.data.models.User
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source

@Suppress("unused")
object AuthManager {

    private const val SECONDARY_APP_NAME = "BaithakEmployeeCreator"
    private val DEACTIVATED_STATUSES = setOf("deactivated", "inactive", "disabled", "suspended", "blocked")

    sealed class ProfileResult {
        data class Found(val user: User) : ProfileResult()
        data object Missing : ProfileResult()
        data class Error(val message: String) : ProfileResult()
    }

    @Volatile
    var cachedUser: User? = null
        private set

    private val _session = MutableLiveData<User?>(null)

    /** The signed-in, active user, or null while browsing without an account. */
    val session: LiveData<User?> get() = _session

    fun isStaff(user: User?): Boolean = user?.role in setOf("owner", "manager", "cashier", "kitchen")

    /** Restores a saved sign-in in the background; never blocks or redirects the app. */
    fun restoreSession(onReady: (User) -> Unit = {}) {
        val uid = currentUid ?: return
        fetchUserProfileResult(uid) { result ->
            when {
                result is ProfileResult.Found && !isAccountActive(result.user) -> logout()
                result is ProfileResult.Found -> onReady(result.user)
                result is ProfileResult.Missing && auth.currentUser?.isAnonymous == true ->
                    cacheIfCurrent(User(uid = uid, name = "Guest", role = "customer"))
            }
        }
    }

    val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    val currentUid: String?
        get() = auth.currentUser?.uid

    fun isLoggedIn(): Boolean = auth.currentUser != null

    fun isAccountActive(user: User): Boolean {
        val status = user.accountStatus.trim().lowercase()
        return status.isEmpty() || status !in DEACTIVATED_STATUSES
    }

    private fun parseUserSafely(uid: String, document: DocumentSnapshot): User? {
        return try {
            val raw = document.toObject(User::class.java)
            if (raw != null) {
                raw.copy(
                    uid = raw.uid.ifBlank { uid },
                    email = raw.email.ifBlank { auth.currentUser?.email.orEmpty() },
                    role = raw.role.trim().lowercase().ifBlank { "customer" },
                    accountStatus = raw.accountStatus.trim().lowercase().ifBlank { "active" }
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheIfCurrent(user: User) {
        if (user.uid.isNotBlank() && user.uid == currentUid) {
            cachedUser = user
            if (isAccountActive(user)) _session.value = user
        }
    }

    fun fetchUserProfileResult(uid: String, onResult: (ProfileResult) -> Unit) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    val user = parseUserSafely(uid, document)
                    if (user != null) {
                        cacheIfCurrent(user)
                        onResult(ProfileResult.Found(user))
                    } else {
                        val fallback = cachedUser?.takeIf { it.uid == uid }
                        if (fallback != null) {
                            onResult(ProfileResult.Found(fallback))
                        } else {
                            onResult(ProfileResult.Error("Unable to parse user profile"))
                        }
                    }
                } else {
                    onResult(ProfileResult.Missing)
                }
            }
            .addOnFailureListener { serverErr ->
                // Fall back to Firestore local cache or in-memory session cache on transient errors
                db.collection("users").document(uid).get(Source.CACHE)
                    .addOnSuccessListener { cachedDoc ->
                        if (cachedDoc != null && cachedDoc.exists()) {
                            val user = parseUserSafely(uid, cachedDoc)
                            if (user != null) {
                                cacheIfCurrent(user)
                                onResult(ProfileResult.Found(user))
                                return@addOnSuccessListener
                            }
                        }
                        val memUser = cachedUser?.takeIf { it.uid == uid }
                        if (memUser != null) {
                            onResult(ProfileResult.Found(memUser))
                        } else {
                            onResult(ProfileResult.Error(serverErr.localizedMessage ?: "Failed to load profile"))
                        }
                    }
                    .addOnFailureListener {
                        val memUser = cachedUser?.takeIf { it.uid == uid }
                        if (memUser != null) {
                            onResult(ProfileResult.Found(memUser))
                        } else {
                            onResult(ProfileResult.Error(serverErr.localizedMessage ?: "Failed to load profile"))
                        }
                    }
            }
    }

    fun fetchUserProfile(uid: String, onResult: (User?) -> Unit) {
        fetchUserProfileResult(uid) { result ->
            when (result) {
                is ProfileResult.Found -> onResult(result.user)
                ProfileResult.Missing, is ProfileResult.Error -> onResult(null)
            }
        }
    }

    fun verifyRole(
        allowedRoles: List<String>,
        onAuthorized: (User) -> Unit,
        onUnauthorized: (String) -> Unit
    ) {
        val uid = currentUid
        if (uid == null) {
            cachedUser = null
            onUnauthorized("User not logged in")
            return
        }

        val normalizedAllowed = allowedRoles.map { it.trim().lowercase() }

        // Fast path: if we already verified this exact Firebase UID in memory, authorize immediately
        val memUser = cachedUser?.takeIf { it.uid == uid }
        if (memUser != null) {
            if (!isAccountActive(memUser)) {
                logout()
                onUnauthorized("Your account has been deactivated by an administrator.")
                return
            }
            val role = memUser.role.trim().lowercase()
            if (normalizedAllowed.contains(role)) {
                onAuthorized(memUser)
                // Background refresh to catch admin deactivation without logging out on transient errors
                fetchUserProfileResult(uid) { refreshResult ->
                    if (refreshResult is ProfileResult.Found && !isAccountActive(refreshResult.user)) {
                        logout()
                        onUnauthorized("Your account has been deactivated by an administrator.")
                    }
                }
            } else {
                onUnauthorized("Unauthorized access: Your role ($role) does not have access to this portal.")
            }
            return
        }

        fetchUserProfileResult(uid) { result ->
            when (result) {
                is ProfileResult.Found -> {
                    val user = result.user
                    if (!isAccountActive(user)) {
                        logout()
                        onUnauthorized("Your account has been deactivated by an administrator.")
                        return@fetchUserProfileResult
                    }
                    val role = user.role.trim().lowercase()
                    if (normalizedAllowed.contains(role)) {
                        onAuthorized(user)
                    } else {
                        onUnauthorized("Unauthorized access: Your role ($role) does not have access to this portal.")
                    }
                }
                ProfileResult.Missing -> {
                    val authUser = auth.currentUser
                    if (authUser != null && authUser.isAnonymous && normalizedAllowed.contains("customer")) {
                        val guest = User(
                            uid = uid,
                            name = "Guest",
                            email = "guest_${uid.takeLast(6)}@baithakcafe.internal",
                            role = "customer",
                            createdAt = System.currentTimeMillis(),
                            accountStatus = "active"
                        )
                        cacheIfCurrent(guest)
                        onAuthorized(guest)
                    } else {
                        onUnauthorized("User profile not found. Please contact the owner.")
                    }
                }
                is ProfileResult.Error -> {
                    onUnauthorized("Could not verify account (${result.message}). Please try again.")
                }
            }
        }
    }

    fun login(
        email: String,
        password: String,
        onSuccess: (User) -> Unit,
        onFailure: (String) -> Unit
    ) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        fetchUserProfileResult(uid) { result ->
                            when (result) {
                                is ProfileResult.Found -> {
                                    val user = result.user
                                    if (isAccountActive(user)) {
                                        cacheIfCurrent(user)
                                        onSuccess(user)
                                    } else {
                                        logout()
                                        onFailure("Account has been deactivated. Contact the owner.")
                                    }
                                }
                                ProfileResult.Missing -> {
                                    // Create default customer profile ONLY when document genuinely does not exist
                                    val fallbackUser = User(
                                        uid = uid,
                                        name = email.substringBefore("@").replaceFirstChar { it.uppercase() },
                                        email = email,
                                        role = "customer",
                                        createdAt = System.currentTimeMillis(),
                                        accountStatus = "active"
                                    )
                                    cacheIfCurrent(fallbackUser)
                                    db.collection("users").document(uid).set(fallbackUser)
                                        .addOnCompleteListener { onSuccess(fallbackUser) }
                                }
                                is ProfileResult.Error -> {
                                    // Never overwrite an existing user's role on a read error!
                                    val memUser = cachedUser?.takeIf { it.uid == uid }
                                    if (memUser != null) {
                                        onSuccess(memUser)
                                    } else {
                                        onFailure("Signed in, but could not load profile (${result.message}). Check connection and tap Login again.")
                                    }
                                }
                            }
                        }
                    } else {
                        onFailure("User ID not found after login")
                    }
                } else {
                    onFailure(task.exception?.localizedMessage ?: "Authentication failed")
                }
            }
    }

    fun registerCustomer(
        name: String,
        email: String,
        password: String,
        onSuccess: (User) -> Unit,
        onFailure: (String) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        val newUser = User(
                            uid = uid,
                            name = name,
                            email = email,
                            role = "customer",
                            createdAt = System.currentTimeMillis(),
                            accountStatus = "active"
                        )
                        db.collection("users").document(uid).set(newUser)
                            .addOnSuccessListener {
                                cacheIfCurrent(newUser)
                                onSuccess(newUser)
                            }
                            .addOnFailureListener { e -> onFailure("Profile save failed: ${e.localizedMessage}") }
                    } else {
                        onFailure("Failed to obtain user ID")
                    }
                } else {
                    onFailure(task.exception?.localizedMessage ?: "Registration failed")
                }
            }
    }

    fun signInAsGuest(
        tableNumber: String = "Table #1",
        onSuccess: (User) -> Unit,
        onFailure: (String) -> Unit
    ) {
        auth.signInAnonymously()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        val guestUser = User(
                            uid = uid,
                            name = "Guest ($tableNumber)",
                            email = "guest_${uid.takeLast(6)}@baithakcafe.internal",
                            role = "customer",
                            createdAt = System.currentTimeMillis(),
                            accountStatus = "active"
                        )
                        cacheIfCurrent(guestUser)
                        db.collection("users").document(uid).set(guestUser)
                            .addOnSuccessListener { onSuccess(guestUser) }
                            .addOnFailureListener { onSuccess(guestUser) }
                    } else {
                        onFailure("Failed to get guest ID")
                    }
                } else {
                    onFailure(task.exception?.localizedMessage ?: "Guest login failed")
                }
            }
    }

    /**
     * Creates a real Firebase Auth account using a secondary FirebaseApp so the
     * currently signed-in Owner session is NOT interrupted, then saves the
     * employee profile under that Auth UID in Firestore.
     */
    fun createEmployeeAccount(
        context: Context,
        name: String,
        email: String,
        password: String,
        role: String,
        kitchenDesignation: String,
        onSuccess: (User) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val secondaryApp = try {
            FirebaseApp.getInstance(SECONDARY_APP_NAME)
        } catch (_: IllegalStateException) {
            val defaultOptions = FirebaseApp.getInstance().options
            FirebaseApp.initializeApp(context.applicationContext, defaultOptions, SECONDARY_APP_NAME)
                .also { LocalBackend.useIfEnabled(it) }
        }

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(email, password)
            .continueWithTask { created ->
                // The login may already exist (e.g. a half-finished setup): reuse it if the password matches.
                if (created.exception is FirebaseAuthUserCollisionException) {
                    secondaryAuth.signInWithEmailAndPassword(email, password)
                } else {
                    created
                }
            }
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val newUid = task.result?.user?.uid
                    secondaryAuth.signOut()
                    if (newUid.isNullOrEmpty()) {
                        onFailure("Failed to obtain new employee UID")
                        return@addOnCompleteListener
                    }

                    val employee = User(
                        uid = newUid,
                        name = name,
                        email = email,
                        role = role.lowercase(),
                        kitchenDesignation = if (role.lowercase() == "kitchen") kitchenDesignation else "",
                        createdAt = System.currentTimeMillis(),
                        accountStatus = "active"
                    )

                    db.collection("users").document(newUid).set(employee)
                        .addOnSuccessListener { onSuccess(employee) }
                        .addOnFailureListener { e ->
                            onFailure("Auth created, but profile save failed: ${e.localizedMessage}")
                        }
                } else {
                    onFailure(task.exception?.localizedMessage ?: "Failed to create employee login")
                }
            }
    }

    /** Legacy overload kept for callers without Context; creates profile doc only. */
    fun createEmployeeAccount(
        name: String,
        email: String,
        @Suppress("UNUSED_PARAMETER") password: String,
        role: String,
        kitchenDesignation: String,
        onSuccess: (User) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val newUid = db.collection("users").document().id
        val employee = User(
            uid = newUid,
            name = name,
            email = email,
            role = role.lowercase(),
            kitchenDesignation = if (role.lowercase() == "kitchen") kitchenDesignation else "",
            createdAt = System.currentTimeMillis(),
            accountStatus = "active"
        )

        db.collection("users").document(newUid).set(employee)
            .addOnSuccessListener { onSuccess(employee) }
            .addOnFailureListener { e -> onFailure("Failed to create employee profile: ${e.localizedMessage}") }
    }

    fun observeStaffList(onData: (List<User>) -> Unit): ListenerRegistration {
        return db.collection("users")
            .whereIn("role", listOf("owner", "manager", "cashier", "kitchen"))
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val staff = snapshot.documents
                        .mapNotNull { it.toObject(User::class.java) }
                        .sortedWith(compareBy({ roleSortOrder(it.role) }, { it.name.lowercase() }))
                    onData(staff)
                } else {
                    onData(emptyList())
                }
            }
    }

    fun observeKitchenStaff(onData: (List<User>) -> Unit): ListenerRegistration {
        return db.collection("users")
            .whereEqualTo("role", "kitchen")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val staff = snapshot.documents
                        .mapNotNull { it.toObject(User::class.java) }
                        .filter { it.accountStatus.equals("active", ignoreCase = true) }
                        .sortedBy { it.name.lowercase() }
                    onData(staff)
                } else {
                    onData(emptyList())
                }
            }
    }

    private fun roleSortOrder(role: String): Int = when (role.lowercase()) {
        "owner" -> 0
        "manager" -> 1
        "cashier" -> 2
        "kitchen" -> 3
        else -> 4
    }

    fun updateEmployeeStatus(
        uid: String,
        isActive: Boolean,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val status = if (isActive) "active" else "deactivated"
        db.collection("users").document(uid).update("accountStatus", status)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Update failed") }
    }

    fun updateEmployeeRole(
        uid: String,
        newRole: String,
        kitchenDesignation: String = "",
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val updates = mutableMapOf<String, Any>(
            "role" to newRole.lowercase(),
            "kitchenDesignation" to if (newRole.lowercase() == "kitchen") kitchenDesignation else ""
        )
        db.collection("users").document(uid).update(updates)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Update failed") }
    }

    fun deleteEmployeeProfile(
        uid: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        db.collection("users").document(uid).delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Delete failed") }
    }

    fun resetEmployeePassword(
        email: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onSuccess()
                } else {
                    onFailure(task.exception?.localizedMessage ?: "Password reset failed")
                }
            }
    }

    fun logout() {
        cachedUser = null
        _session.value = null
        auth.signOut()
    }
}
