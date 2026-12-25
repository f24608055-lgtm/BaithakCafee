package com.baithakcafe.app.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Remote helper verifying accessibility to Firebase Auth and Cloud Firestore (Spark Plan compatible).
 */
object RemoteFirebaseHelper {
    val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()
}
