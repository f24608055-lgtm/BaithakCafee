package com.baithakcafe.app.ui.auth

import android.os.Bundle
import android.transition.TransitionManager
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import com.baithakcafe.app.MainActivity
import com.baithakcafe.app.R
import com.baithakcafe.app.data.TableSession
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.databinding.SheetLoginBinding
import com.baithakcafe.app.ui.components.BaseSheet
import com.baithakcafe.app.ui.components.Motion

/** Small login panel over the menu; also handles sign-up and guest ordering. */
class LoginSheet : BaseSheet(R.layout.sheet_login) {

    private var _binding: SheetLoginBinding? = null
    private val b get() = _binding!!
    private var registering = false
    private val forOrder get() = arguments?.getBoolean(FOR_ORDER) == true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = SheetLoginBinding.bind(view)

        b.guestButton.isVisible = forOrder
        b.submitButton.setOnClickListener { submit() }
        b.passwordEditText.setOnEditorActionListener { _, action, _ ->
            (action == EditorInfo.IME_ACTION_DONE).also { if (it) submit() }
        }
        b.switchMode.setOnClickListener {
            registering = !registering
            TransitionManager.beginDelayedTransition(b.loginContent)
            showMode()
        }
        b.forgotPassword.setOnClickListener { sendReset() }
        b.guestButton.setOnClickListener {
            busy(true)
            AuthManager.signInAsGuest(TableSession.label, ::done, ::fail)
        }
        listOf(b.nameLayout to b.nameEditText, b.emailLayout to b.emailEditText, b.passwordLayout to b.passwordEditText)
            .forEach { (layout, field) -> field.doAfterTextChanged { layout.error = null } }

        showMode()
        Motion.stagger(b.loginContent)
        Motion.pop(b.loginArt, from = 0.3f)
    }

    private fun showMode() {
        b.loginTitle.text = if (registering) "Create account" else "Log in"
        b.loginSubtitle.text = when {
            forOrder -> "One quick step, then your order goes straight in."
            registering -> "Track orders and see what you had last time."
            else -> "Welcome back to Baithak."
        }
        b.submitButton.text = when {
            forOrder && registering -> "Create account and order"
            forOrder -> "Log in and order"
            registering -> "Create account"
            else -> "Log in"
        }
        b.switchMode.text = if (registering) "I already have an account" else "Create an account"
        b.nameLayout.isVisible = registering
        b.forgotPassword.isVisible = !registering
        b.loginError.isVisible = false
    }

    private fun submit() {
        if (!b.submitButton.isEnabled) return
        val name = b.nameEditText.text.toString().trim()
        val email = b.emailEditText.text.toString().trim()
        val password = b.passwordEditText.text.toString()
        b.nameLayout.error = if (registering && name.isEmpty()) "Enter your name" else null
        b.emailLayout.error = if (Patterns.EMAIL_ADDRESS.matcher(email).matches()) null else "Enter a valid email"
        b.passwordLayout.error = when {
            password.isEmpty() -> "Enter your password"
            registering && password.length < 6 -> "Use at least 6 characters"
            else -> null
        }
        if (listOf(b.nameLayout, b.emailLayout, b.passwordLayout).any { it.error != null }) {
            Motion.shake(b.submitButton)
            return
        }
        busy(true)
        if (registering) AuthManager.registerCustomer(name, email, password, ::done, ::fail)
        else AuthManager.login(email, password, ::done, ::fail)
    }

    private fun sendReset() {
        val email = b.emailEditText.text.toString().trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            b.emailLayout.error = "Enter your email first"
            return
        }
        AuthManager.resetEmployeePassword(
            email,
            onSuccess = { message("Reset link sent to $email. Check your inbox.", R.color.cafe_success) },
            onFailure = { message(it, R.color.cafe_error) }
        )
    }

    private fun done(user: User) {
        if (_binding == null) return
        val main = activity as? MainActivity
        if (forOrder) setFragmentResult(RESULT, bundleOf())
        dismiss()
        if (!forOrder && AuthManager.isStaff(user)) main?.openDashboard(user)
    }

    private fun fail(reason: String) {
        if (_binding == null) return
        busy(false)
        val wrongDetails = listOf("credential", "password", "no user record").any { reason.contains(it, ignoreCase = true) }
        message(if (!registering && wrongDetails) "That email and password don't match. Try again." else reason, R.color.cafe_error)
        Motion.shake(b.submitButton)
    }

    private fun message(text: String, color: Int) {
        val b = _binding ?: return
        b.loginError.text = text
        b.loginError.setTextColor(requireContext().getColor(color))
        b.loginError.isVisible = true
    }

    private fun busy(on: Boolean) {
        isCancelable = !on
        b.loginProgress.isVisible = on
        b.submitButton.isEnabled = !on
        b.guestButton.isEnabled = !on
        b.switchMode.isEnabled = !on
        b.loginError.isVisible = false
        if (on) b.submitButton.text = "" else showMode()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val RESULT = "logged_in"
        private const val FOR_ORDER = "for_order"

        /** Opened from checkout: offers guest ordering, and reports back instead of opening a dashboard. */
        fun forOrder() = LoginSheet().apply { arguments = bundleOf(FOR_ORDER to true) }
    }
}
