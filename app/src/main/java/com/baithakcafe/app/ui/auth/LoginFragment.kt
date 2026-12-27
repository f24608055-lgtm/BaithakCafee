package com.baithakcafe.app.ui.auth

import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.databinding.FragmentLoginBinding
import com.baithakcafe.app.ui.customer.QrTableScannerFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentLoginBinding.bind(view)

        checkExistingSession()
        updateLogoutButtonVisibility()

        binding.loginButton.setOnClickListener {
            performLogin()
        }

        binding.forgotPasswordTextView.setOnClickListener {
            showForgotPasswordDialog()
        }

        binding.registerTextView.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }

        binding.guestButton.setOnClickListener {
            performGuestLogin()
        }

        binding.logoutSessionButton.setOnClickListener {
            AuthManager.logout()
            showLoading(false)
            updateLogoutButtonVisibility()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateLogoutButtonVisibility() {
        val currentUser = AuthManager.auth.currentUser
        if (currentUser != null) {
            val label = currentUser.email?.takeIf { it.isNotEmpty() } ?: "Guest Session"
            binding.logoutSessionButton.text = "Log out ($label)"
            binding.logoutSessionButton.visibility = View.VISIBLE
        } else {
            binding.logoutSessionButton.visibility = View.GONE
        }
    }

    private fun checkExistingSession() {
        val currentUid = AuthManager.currentUid ?: return
        val memUser = AuthManager.cachedUser?.takeIf { it.uid == currentUid }
        if (memUser != null && AuthManager.isAccountActive(memUser)) {
            navigateToRole(memUser.role)
            return
        }

        showLoading(true)
        AuthManager.fetchUserProfileResult(currentUid) { result ->
            if (!isAdded || _binding == null) return@fetchUserProfileResult
            showLoading(false)
            when (result) {
                is AuthManager.ProfileResult.Found -> {
                    if (AuthManager.isAccountActive(result.user)) {
                        navigateToRole(result.user.role)
                    } else {
                        AuthManager.logout()
                        updateLogoutButtonVisibility()
                        Toast.makeText(requireContext(), "Account deactivated.", Toast.LENGTH_LONG).show()
                    }
                }
                AuthManager.ProfileResult.Missing -> {
                    updateLogoutButtonVisibility()
                }
                is AuthManager.ProfileResult.Error -> {
                    // Do NOT sign out on transient network/permission errors
                    updateLogoutButtonVisibility()
                }
            }
        }
    }

    private fun navigateToRole(role: String) {
        if (!isAdded || _binding == null) return
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.loginFragment) return
        val action = when (role.trim().lowercase()) {
            "owner" -> R.id.action_login_to_owner
            "manager" -> R.id.action_login_to_manager
            "cashier" -> R.id.action_login_to_cashier
            "kitchen" -> R.id.action_login_to_kitchen
            else -> R.id.action_login_to_customer
        }
        try {
            navController.navigate(action)
        } catch (_: Exception) {
        }
    }

    private fun performLogin() {
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailEditText.error = "Enter a valid email address"
            binding.emailEditText.requestFocus()
            return
        }

        if (password.isEmpty()) {
            binding.passwordEditText.error = "Password cannot be empty"
            binding.passwordEditText.requestFocus()
            return
        }

        showLoading(true)

        AuthManager.login(
            email = email,
            password = password,
            onSuccess = { user ->
                if (!isAdded || _binding == null) return@login
                showLoading(false)
                Toast.makeText(requireContext(), "Login Successful", Toast.LENGTH_SHORT).show()
                navigateToRole(user.role)
            },
            onFailure = { errorMsg ->
                if (!isAdded || _binding == null) return@login
                showLoading(false)
                updateLogoutButtonVisibility()
                Toast.makeText(requireContext(), "Login Failed: $errorMsg", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun performGuestLogin() {
        showLoading(true)
        AuthManager.signInAsGuest(
            tableNumber = QrTableScannerFragment.activeTableNumber,
            onSuccess = { user ->
                if (!isAdded) return@signInAsGuest
                showLoading(false)
                Toast.makeText(requireContext(), "Welcome Guest (${user.name})", Toast.LENGTH_SHORT).show()
                findNavController().navigate(R.id.action_login_to_customer)
            },
            onFailure = { errorMsg ->
                if (!isAdded) return@signInAsGuest
                showLoading(false)
                Toast.makeText(requireContext(), "Guest Session Failed: $errorMsg", Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showForgotPasswordDialog() {
        val input = EditText(requireContext()).apply {
            hint = "Email Address"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            val paddingPx = (16 * resources.displayMetrics.density).toInt()
            setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            setText(binding.emailEditText.text.toString().trim())
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.reset_password)
            .setMessage(R.string.reset_password_instructions)
            .setView(input)
            .setPositiveButton(R.string.send_reset_link) { dialog, _ ->
                val resetEmail = input.text.toString().trim()
                if (resetEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(resetEmail).matches()) {
                    Toast.makeText(requireContext(), "Please enter a valid email address", Toast.LENGTH_SHORT).show()
                } else {
                    sendPasswordResetEmail(resetEmail)
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun sendPasswordResetEmail(email: String) {
        showLoading(true)
        AuthManager.resetEmployeePassword(
            email = email,
            onSuccess = {
                if (!isAdded) return@resetEmployeePassword
                showLoading(false)
                Toast.makeText(requireContext(), "Password reset link sent to $email", Toast.LENGTH_LONG).show()
            },
            onFailure = { errorMsg ->
                if (!isAdded) return@resetEmployeePassword
                showLoading(false)
                Toast.makeText(requireContext(), "Error sending reset email: $errorMsg", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun showLoading(isLoading: Boolean) {
        val b = _binding ?: return
        b.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        b.loginButton.isEnabled = !isLoading
        b.guestButton.isEnabled = !isLoading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
