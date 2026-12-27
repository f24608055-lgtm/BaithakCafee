package com.baithakcafe.app

import android.app.Application
import com.baithakcafe.app.data.MenuCatalog
import com.baithakcafe.app.data.remote.LocalBackend
import com.baithakcafe.app.ui.components.FoodPhotos
import com.google.firebase.FirebaseApp

class BaithakApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LocalBackend.useIfEnabled(FirebaseApp.getInstance())
        FoodPhotos.preload(this, MenuCatalog.items.take(4) + MenuCatalog.items.filter { it.id in MenuCatalog.popularIds.take(2) })
    }
}
