package com.baithakcafe.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.databinding.FragmentSplashBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SplashFragment : Fragment(R.layout.fragment_splash) {

    private var _binding: FragmentSplashBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSplashBinding.bind(view)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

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
        val currentUser = auth.currentUser
        if (currentUser != null) {
            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (!isAdded) return@addOnSuccessListener
                    val role = document?.getString("role")?.lowercase() ?: "customer"
                    val action = when (role) {
                        "owner" -> R.id.action_splash_to_owner
                        "manager" -> R.id.action_splash_to_manager
                        "cashier" -> R.id.action_splash_to_cashier
                        "kitchen" -> R.id.action_splash_to_kitchen
                        else -> R.id.action_splash_to_customer
                    }
                    try {
                        findNavController().navigate(action)
                    } catch (e: Exception) {
                        // Fallback in case of rapid navigation
                    }
                }
                .addOnFailureListener {
                    if (!isAdded) return@addOnFailureListener
                    try {
                        findNavController().navigate(R.id.action_splash_to_customer)
                    } catch (e: Exception) {
                        // Fallback
                    }
                }
        } else {
            try {
                findNavController().navigate(R.id.action_splash_to_login)
            } catch (e: Exception) {
                // Fallback
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
