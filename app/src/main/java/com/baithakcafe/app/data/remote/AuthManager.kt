package com.baithakcafe.app.data.remote

import android.content.Context
import com.baithakcafe.app.data.models.User
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

@Suppress("unused")
object AuthManager {

    private const val SECONDARY_APP_NAME = "BaithakEmployeeCreator"

    val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    val currentUid: String?
        get() = auth.currentUser?.uid

    fun isLoggedIn(): Boolean = auth.currentUser != null

    fun fetchUserProfile(uid: String, onResult: (User?) -> Unit) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    onResult(document.toObject(User::class.java))
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    fun verifyRole(
        allowedRoles: List<String>,
        onAuthorized: (User) -> Unit,
        onUnauthorized: (String) -> Unit
    ) {
        val uid = currentUid
        if (uid == null) {
            onUnauthorized("User not logged in")
            return
        }

        fetchUserProfile(uid) { user ->
            if (user == null) {
                onUnauthorized("User profile not found")
                return@fetchUserProfile
            }

            if (user.accountStatus.lowercase() != "active") {
                auth.signOut()
                onUnauthorized("Your account has been deactivated by an administrator.")
                return@fetchUserProfile
            }

            val role = user.role.lowercase()
            if (allowedRoles.map { it.lowercase() }.contains(role)) {
                onAuthorized(user)
            } else {
                onUnauthorized("Unauthorized access: Your role ($role) does not have access to this portal.")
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
                        fetchUserProfile(uid) { user ->
                            if (user != null) {
                                if (user.accountStatus.lowercase() == "active") {
                                    onSuccess(user)
                                } else {
                                    auth.signOut()
                                    onFailure("Account has been deactivated. Contact the owner.")
                                }
                            } else {
                                // Create default customer profile if missing in Firestore
                                val fallbackUser = User(
                                    uid = uid,
                                    name = email.substringBefore("@").replaceFirstChar { it.uppercase() },
                                    email = email,
                                    role = "customer",
                                    createdAt = System.currentTimeMillis(),
                                    accountStatus = "active"
                                )
                                db.collection("users").document(uid).set(fallbackUser)
                                    .addOnCompleteListener { onSuccess(fallbackUser) }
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
                            .addOnSuccessListener { onSuccess(newUser) }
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
                        db.collection("users").document(uid).set(guestUser)
                            .addOnSuccessListener { onSuccess(guestUser) }
                            .addOnFailureListener { e -> onFailure("Guest profile failed: ${e.localizedMessage}") }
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
        }

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(email, password)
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
        auth.signOut()
    }
}
