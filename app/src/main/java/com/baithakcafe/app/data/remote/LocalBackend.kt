package com.baithakcafe.app.data.remote

import com.baithakcafe.app.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/** Points the `localtest` build at the Firebase emulators on the developer's PC. Does nothing in other builds. */
object LocalBackend {
    private const val HOST = "127.0.0.1" // forwarded to the PC with `adb reverse`; Android 17 blocks 10.0.2.2

    fun useIfEnabled(app: FirebaseApp) {
        if (!BuildConfig.USE_LOCAL_BACKEND) return
        FirebaseAuth.getInstance(app).useEmulator(HOST, 9099)
        FirebaseFirestore.getInstance(app).useEmulator(HOST, 8080)
    }
}
