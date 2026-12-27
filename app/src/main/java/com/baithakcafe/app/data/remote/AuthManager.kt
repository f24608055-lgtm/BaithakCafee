package com.baithakcafe.app.data.remote

import com.baithakcafe.app.data.models.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Suppress("unused")
object AuthManager {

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
                    val user = document.toObject(User::class.java)
                    onResult(user)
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
                                // Default fallback user profile if missing
                                val fallbackUser = User(uid = uid, email = email, role = "customer")
                                onSuccess(fallbackUser)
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
        tableNumber: String = "1",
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
                            name = "Guest (Table $tableNumber)",
                            email = "guest_$uid@baithakcafe.internal",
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
            "kitchenDesignation" to kitchenDesignation
        )
        db.collection("users").document(uid).update(updates)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.localizedMessage ?: "Update failed") }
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
