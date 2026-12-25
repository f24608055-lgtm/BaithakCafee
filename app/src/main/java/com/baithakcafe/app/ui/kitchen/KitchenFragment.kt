package com.baithakcafe.app.ui.kitchen

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.databinding.FragmentKitchenBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class KitchenFragment : Fragment(R.layout.fragment_kitchen) {

    private var _binding: FragmentKitchenBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentKitchenBinding.bind(view)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val currentUser = auth.currentUser
        if (currentUser != null) {
            binding.emailTextView.text = currentUser.email ?: ""
            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (isAdded && document != null && document.exists()) {
                        val name = document.getString("name") ?: "Kitchen Staff"
                        val role = document.getString("role") ?: "kitchen"
                        binding.welcomeTextView.text = "Welcome, $name!"
                        binding.roleTextView.text = "Role: ${role.replaceFirstChar { it.uppercase() }}"
                    }
                }
                .addOnFailureListener {
                    if (isAdded) {
                        binding.welcomeTextView.text = "Welcome, Kitchen Staff!"
                    }
                }
        }

        binding.logoutButton.setOnClickListener {
            auth.signOut()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_kitchen_to_login)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
