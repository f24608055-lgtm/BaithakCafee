package com.baithakcafe.app.ui.auth

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.databinding.FragmentRegisterBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterFragment : Fragment(R.layout.fragment_register) {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentRegisterBinding.bind(view)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        binding.registerButton.setOnClickListener {
            registerUser()
        }

        binding.loginTextView.setOnClickListener {
            findNavController().navigate(R.id.action_register_to_login)
        }
    }

    private fun registerUser() {
        val name = binding.nameEditText.text.toString().trim()
        val email = binding.emailEditText.text.toString().trim()
        val password = binding.passwordEditText.text.toString().trim()
        val confirmPassword = binding.confirmPasswordEditText.text.toString().trim()

        if (name.isEmpty()) {
            binding.nameEditText.error = "Full Name is required"
            binding.nameEditText.requestFocus()
            return
        }

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailEditText.error = "Enter a valid email address"
            binding.emailEditText.requestFocus()
            return
        }

        if (password.length < 6) {
            binding.passwordEditText.error = "Password must be at least 6 characters"
            binding.passwordEditText.requestFocus()
            return
        }

        if (password != confirmPassword) {
            binding.confirmPasswordEditText.error = "Passwords do not match"
            binding.confirmPasswordEditText.requestFocus()
            return
        }

        showLoading(true)

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val firebaseUser = task.result?.user
                    val uid = firebaseUser?.uid

                    if (uid != null) {
                        // Public registrations strictly receive the default role "customer"
                        val newUser = User(
                            uid = uid,
                            name = name,
                            email = email,
                            role = "customer",
                            createdAt = System.currentTimeMillis(),
                            accountStatus = "active"
                        )

                        db.collection("users").document(uid).set(newUser)
                            .addOnSuccessListener {
                                if (isAdded) {
                                    showLoading(false)
                                    Toast.makeText(requireContext(), "Account created successfully", Toast.LENGTH_SHORT).show()
                                    findNavController().navigate(R.id.action_register_to_customer)
                                }
                            }
                            .addOnFailureListener { e ->
                                if (isAdded) {
                                    showLoading(false)
                                    Toast.makeText(requireContext(), "Failed to save profile: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                    } else {
                        showLoading(false)
                        Toast.makeText(requireContext(), "Failed to get user ID", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    showLoading(false)
                    Toast.makeText(
                        requireContext(),
                        "Registration Failed: ${task.exception?.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun showLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.registerButton.isEnabled = !isLoading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
