package com.baithakcafe.app

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.navigation.fragment.NavHostFragment
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.databinding.ActivityMainBinding
import com.baithakcafe.app.ui.components.Motion

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val navController
        get() = (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController

    override fun onCreate(savedInstanceState: Bundle?) {
        val startedAt = SystemClock.uptimeMillis()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(getColor(R.color.transparent)),
            navigationBarStyle = SystemBarStyle.light(getColor(R.color.transparent), getColor(R.color.cafe_primary))
        )
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.content) { content, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.statusBarFill.updateLayoutParams { height = bars.top }
            content.updatePadding(left = bars.left, right = bars.right, bottom = maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }

        if (savedInstanceState == null) {
            // The menu loads underneath while the logo plays, so the splash never adds waiting time.
            playSplash(startedAt)
            AuthManager.restoreSession { user -> if (AuthManager.isStaff(user)) openDashboard(user) }
        }
    }

    /** Opens the dashboard for a staff role on top of the menu. */
    fun openDashboard(user: User) {
        if (isDestroyed || navController.currentDestination?.id != R.id.customerFragment) return
        navController.navigate(
            when (user.role) {
                "owner" -> R.id.action_open_owner
                "manager" -> R.id.action_open_manager
                "cashier" -> R.id.action_open_cashier
                "kitchen" -> R.id.action_open_kitchen
                else -> return
            }
        )
    }

    private fun playSplash(startedAt: Long) {
        if (!Motion.enabled) return // the phone's "remove animations" setting
        val splash = binding.splash
        splash.visibility = View.VISIBLE
        binding.splashLogo.startAnimation()
        Motion.riseIn(binding.splashName, delay = 700)
        Motion.riseIn(binding.splashTagline, delay = 950)

        val fadeAt = startedAt + SPLASH_MS - SPLASH_FADE_MS
        splash.postDelayed({
            splash.animate().alpha(0f).setDuration(SPLASH_FADE_MS).withEndAction {
                binding.splashLogo.stopAnimation()
                splash.visibility = View.GONE
            }.start()
            binding.splashLogo.animate().scaleX(1.25f).scaleY(1.25f).setDuration(SPLASH_FADE_MS).start()
        }, (fadeAt - SystemClock.uptimeMillis()).coerceAtLeast(0))
    }

    private companion object {
        const val SPLASH_MS = 3000L
        const val SPLASH_FADE_MS = 300L
    }
}
