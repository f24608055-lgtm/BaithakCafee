package com.baithakcafe.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.databinding.FragmentSplashBinding

class SplashFragment : Fragment(R.layout.fragment_splash) {

    private var _binding: FragmentSplashBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSplashBinding.bind(view)

        // Elegant fade-in and scale animation for logo and titles
        val logo = binding.logoCard
        val title = binding.titleTextView
        val subtitle = binding.subtitleTextView

        logo.alpha = 0f
        logo.scaleX = 0.8f
        logo.scaleY = 0.8f
        title.alpha = 0f
        subtitle.alpha = 0f

        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(1000).start()
        title.animate().alpha(1f).setStartDelay(300).setDuration(800).start()
        subtitle.animate().alpha(1f).setStartDelay(600).setDuration(800).withEndAction {
            view.postDelayed({
                checkSessionAndNavigate()
            }, 1000)
        }.start()
    }

    private fun checkSessionAndNavigate() {
        if (!isAdded) return
        val currentUid = AuthManager.currentUid
        if (currentUid != null) {
            AuthManager.fetchUserProfile(currentUid) { user ->
                if (!isAdded) return@fetchUserProfile
                if (user != null && user.accountStatus.lowercase() == "active") {
                    val action = when (user.role.lowercase()) {
                        "owner" -> R.id.action_splash_to_owner
                        "manager" -> R.id.action_splash_to_manager
                        "cashier" -> R.id.action_splash_to_cashier
                        "kitchen" -> R.id.action_splash_to_kitchen
                        else -> R.id.action_splash_to_customer
                    }
                    try {
                        findNavController().navigate(action)
                    } catch (_: Exception) {
                        // Fallback
                    }
                } else {
                    if (user != null && user.accountStatus.lowercase() != "active") {
                        AuthManager.logout()
                        Toast.makeText(requireContext(), "Account deactivated.", Toast.LENGTH_LONG).show()
                    }
                    try {
                        findNavController().navigate(R.id.action_splash_to_login)
                    } catch (_: Exception) {
                        // Fallback
                    }
                }
            }
        } else {
            try {
                findNavController().navigate(R.id.action_splash_to_login)
            } catch (_: Exception) {
                // Fallback
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
