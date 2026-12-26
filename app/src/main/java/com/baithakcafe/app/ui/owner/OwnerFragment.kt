package com.baithakcafe.app.ui.owner

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentOwnerBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

@SuppressLint("SetTextI18n")
class OwnerFragment : Fragment(R.layout.fragment_owner) {

    private var _binding: FragmentOwnerBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOwnerBinding.bind(view)

        // Backend verification to prevent unauthorized access
        AuthManager.verifyRole(
            allowedRoles = listOf("owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                setupOwnerUI(user)
                loadFinancialData()
                loadStaffList()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_owner_to_login)
            }
        )

        binding.addEmployeeButton.setOnClickListener {
            showAddEmployeeDialog()
        }

        binding.seedDataButton.setOnClickListener {
            DashboardRepository.seedDefaultDataIfEmpty {
                if (isAdded) {
                    Toast.makeText(requireContext(), "Default Cafe Menu & Inventory seeded successfully!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.addFoodItemBtn.setOnClickListener {
            showAddEditFoodItemDialog()
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_owner_to_login)
        }
    }

    private fun setupOwnerUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Owner" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, "Owner")
    }

    private fun loadFinancialData() {
        DashboardRepository.getOwnerFinancials { summary ->
            if (!isAdded) return@getOwnerFinancials
            val locale = Locale.getDefault()
            binding.dailyRevenueTv.text = "PKR ${String.format(locale, "%.2f", summary.dailyRevenue)}"
            binding.monthlyRevenueTv.text = "PKR ${String.format(locale, "%.2f", summary.monthlyRevenue)}"
            binding.yearlyRevenueTv.text = "PKR ${String.format(locale, "%.2f", summary.yearlyRevenue)}"
            binding.totalExpensesTv.text = "PKR ${String.format(locale, "%.2f", summary.totalExpenses)}"
            binding.netProfitTv.text = "PKR +${String.format(locale, "%.2f", summary.netProfitLoss)}"

            binding.cashReceivedTv.text = "Cash Payments: PKR ${String.format(locale, "%.2f", summary.cashReceived)}"
            binding.easypaisaReceivedTv.text = "Easypaisa Payments: PKR ${String.format(locale, "%.2f", summary.easypaisaReceived)}"
            binding.salaryStatusTv.text = "Salary Payment Status: ${summary.salaryPaidStatus}"
        }
    }

    private fun loadStaffList() {
        AuthManager.db.collection("users")
            .whereIn("role", listOf("manager", "cashier", "kitchen", "owner"))
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!isAdded) return@addOnSuccessListener
                binding.staffContainer.removeAllViews()
                val staffList = querySnapshot.documents.mapNotNull { it.toObject(User::class.java) }

                if (staffList.isEmpty()) {
                    val emptyTv = TextView(requireContext()).apply {
                        text = "No employee accounts found."
                        setTextColor(requireContext().getColor(R.color.muted_text))
                    }
                    binding.staffContainer.addView(emptyTv)
                } else {
                    for (staff in staffList) {
                        addStaffItemView(staff)
                    }
                }
            }
            .addOnFailureListener { e ->
                if (!isAdded) return@addOnFailureListener
                Toast.makeText(requireContext(), "Error loading staff: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun addStaffItemView(staff: User) {
        val itemLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, paddingPx, 0, paddingPx)
        }

        val nameRoleTv = TextView(requireContext()).apply {
            val designationText = if (staff.role.lowercase() == "kitchen" && staff.kitchenDesignation.isNotEmpty()) {
                " (${staff.kitchenDesignation})"
            } else ""
            text = "${staff.name} [${staff.role.uppercase()}$designationText]"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val emailStatusTv = TextView(requireContext()).apply {
            text = "${staff.email} • Status: ${staff.accountStatus.uppercase()}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTopPx = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTopPx, 0, 0)
        }

        val toggleBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            val isActive = staff.accountStatus.lowercase() == "active"
            text = if (isActive) "Deactivate" else "Activate"
            textSize = 12f
            setOnClickListener {
                AuthManager.updateEmployeeStatus(staff.uid, !isActive, onSuccess = {
                    Toast.makeText(requireContext(), "Status updated for ${staff.name}", Toast.LENGTH_SHORT).show()
                    loadStaffList()
                }, onFailure = { errorMsg ->
                    Toast.makeText(requireContext(), "Update failed: $errorMsg", Toast.LENGTH_SHORT).show()
                })
            }
        }

        val resetPasswordBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Reset Password"
            textSize = 12f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                AuthManager.resetEmployeePassword(staff.email, onSuccess = {
                    Toast.makeText(requireContext(), "Reset email sent to ${staff.email}", Toast.LENGTH_LONG).show()
                }, onFailure = { errorMsg ->
                    Toast.makeText(requireContext(), "Reset failed: $errorMsg", Toast.LENGTH_SHORT).show()
                })
            }
        }

        buttonContainer.addView(toggleBtn)
        buttonContainer.addView(resetPasswordBtn)

        itemLayout.addView(nameRoleTv)
        itemLayout.addView(emailStatusTv)
        itemLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.staffContainer.addView(itemLayout)
        binding.staffContainer.addView(divider)
    }

    private fun showAddEmployeeDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Employee Full Name"
            inputType = InputType.TYPE_TEXT_VARIATION_PERSON_NAME
        }

        val emailEt = EditText(requireContext()).apply {
            hint = "Employee Email Address"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }

        val passwordEt = EditText(requireContext()).apply {
            hint = "Initial Password (min 6 chars)"
            inputType = InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val roleSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Manager", "Cashier", "Kitchen")
            )
        }

        val kitchenEt = EditText(requireContext()).apply {
            hint = "Kitchen Designation (e.g. Head Chef, Barista)"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(nameEt)
        layout.addView(emailEt)
        layout.addView(passwordEt)
        layout.addView(TextView(requireContext()).apply { text = "Select Role:"; setPadding(0, 12, 0, 4) })
        layout.addView(roleSpinner)
        layout.addView(kitchenEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add New Employee")
            .setView(layout)
            .setPositiveButton("Create Account") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val email = emailEt.text.toString().trim()
                val password = passwordEt.text.toString().trim()
                val role = roleSpinner.selectedItem.toString().lowercase()
                val kitchenDesig = kitchenEt.text.toString().trim()

                if (name.isEmpty() || email.isEmpty() || password.length < 6) {
                    Toast.makeText(requireContext(), "Please fill in all fields (password min 6 chars)", Toast.LENGTH_SHORT).show()
                } else {
                    AuthManager.createEmployeeAccount(
                        name = name,
                        email = email,
                        password = password,
                        role = role,
                        kitchenDesignation = kitchenDesig,
                        onSuccess = {
                            Toast.makeText(requireContext(), "Employee profile created for $name", Toast.LENGTH_SHORT).show()
                            loadStaffList()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_LONG).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showAddEditFoodItemDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Food Item Name"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf(
                    "Tea and Coffee",
                    "Breakfast",
                    "Sandwiches",
                    "Burgers",
                    "Snacks",
                    "Desserts",
                    "Cold Drinks",
                    "Special Items"
                )
            )
        }

        val priceEt = EditText(requireContext()).apply {
            hint = "Price in PKR (e.g. 250.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val descEt = EditText(requireContext()).apply {
            hint = "Short Description"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val ingredientsEt = EditText(requireContext()).apply {
            hint = "Ingredients (comma separated)"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(nameEt)
        layout.addView(TextView(requireContext()).apply { text = "Select Category:"; setPadding(0, 12, 0, 4) })
        layout.addView(categorySpinner)
        layout.addView(priceEt)
        layout.addView(descEt)
        layout.addView(ingredientsEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add / Edit Café Food Item")
            .setView(layout)
            .setPositiveButton("Save to Firestore") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val category = categorySpinner.selectedItem.toString()
                val price = priceEt.text.toString().toDoubleOrNull() ?: 0.0
                val desc = descEt.text.toString().trim()
                val ingredients = ingredientsEt.text.toString().trim()

                if (name.isEmpty() || price <= 0.0) {
                    Toast.makeText(requireContext(), "Please enter a valid item name and price", Toast.LENGTH_SHORT).show()
                } else {
                    val newItem = MenuItem(
                        name = name,
                        category = category,
                        price = price,
                        description = desc,
                        ingredients = ingredients,
                        imageResName = "ic_food_chai",
                        is3dAvailable = true,
                        isAvailable = true
                    )
                    DashboardRepository.saveMenuItem(newItem, onSuccess = {
                        Toast.makeText(requireContext(), "Saved '$name' to Cafe Menu!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { errorMsg ->
                        Toast.makeText(requireContext(), "Failed to save item: $errorMsg", Toast.LENGTH_LONG).show()
                    })
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
