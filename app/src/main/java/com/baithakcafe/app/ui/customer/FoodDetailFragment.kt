package com.baithakcafe.app.ui.customer

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.databinding.FragmentFoodDetailBinding
import java.util.Locale

@SuppressLint("SetTextI18n")
class FoodDetailFragment : Fragment(R.layout.fragment_food_detail) {

    private var _binding: FragmentFoodDetailBinding? = null
    private val binding get() = _binding!!
    private var quantity = 1
    private var currentMenuItem: MenuItem? = null

    companion object {
        var selectedMenuItemForDetail: MenuItem? = null
        var onAddToCartCallback: ((MenuItem, Int, String) -> Unit)? = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFoodDetailBinding.bind(view)

        val item = selectedMenuItemForDetail
        currentMenuItem = item

        if (item != null) {
            displayFoodItemDetails(item)
        } else {
            Toast.makeText(requireContext(), "No food item selected", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
            return
        }

        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.incrementBtn.setOnClickListener {
            quantity++
            updateQuantityUI()
        }

        binding.decrementBtn.setOnClickListener {
            if (quantity > 1) {
                quantity--
                updateQuantityUI()
            }
        }

        binding.addToCartBtn.setOnClickListener {
            val selectedItem = currentMenuItem
            if (selectedItem != null) {
                val instructions = binding.instructionsEditText.text?.toString()?.trim() ?: ""
                onAddToCartCallback?.invoke(selectedItem, quantity, instructions)
                Toast.makeText(requireContext(), "Added $quantity x ${selectedItem.name} to Cart!", Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }

        // Interactive 3D Model rotation animation simulation on touch/click
        binding.foodImageView.setOnClickListener {
            binding.foodImageView.animate().rotationYBy(360f).setDuration(1200).start()
            Toast.makeText(requireContext(), "Rotating 3D Model: ${item.name}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun displayFoodItemDetails(item: MenuItem) {
        val locale = Locale.getDefault()
        binding.foodNameTv.text = item.name
        binding.categoryPriceTv.text = "Category: ${item.category} • Price: PKR ${String.format(locale, "%.2f", item.price)}"
        binding.descriptionTv.text = item.description.ifEmpty { "Authentic Baithak Café recipe prepared with fresh local ingredients." }
        binding.ingredientsTv.text = item.ingredients.ifEmpty { "Fresh local spices, dairy, and organic ingredients." }

        if (item.isAvailable) {
            binding.availabilityTv.text = "Available"
            binding.availabilityTv.setTextColor(requireContext().getColor(R.color.cafe_primary))
            binding.addToCartBtn.isEnabled = true
        } else {
            binding.availabilityTv.text = "Currently Unavailable"
            binding.availabilityTv.setTextColor(requireContext().getColor(R.color.cafe_error))
            binding.addToCartBtn.isEnabled = false
        }

        val drawableResId = getDrawableId(item.imageResName)
        binding.foodImageView.setImageResource(drawableResId)

        // 3D Model animation
        binding.foodImageView.animate().rotationYBy(360f).setDuration(1500).start()
        updateQuantityUI()
    }

    private fun updateQuantityUI() {
        val item = currentMenuItem ?: return
        val locale = Locale.getDefault()
        binding.quantityTv.text = quantity.toString()
        val totalSubtotal = item.price * quantity
        binding.addToCartBtn.text = "Add $quantity to Cart - PKR ${String.format(locale, "%.2f", totalSubtotal)}"
    }

    private fun getDrawableId(resName: String): Int {
        return when (resName) {
            "ic_food_chai" -> R.drawable.ic_food_chai
            "ic_food_coffee" -> R.drawable.ic_food_coffee
            "ic_food_halwa_puri" -> R.drawable.ic_food_halwa_puri
            "ic_food_club_sandwich" -> R.drawable.ic_food_club_sandwich
            "ic_food_burger" -> R.drawable.ic_food_burger
            "ic_food_samosa" -> R.drawable.ic_food_samosa
            "ic_food_lava_cake" -> R.drawable.ic_food_lava_cake
            "ic_food_cold_drink" -> R.drawable.ic_food_cold_drink
            "ic_food_biryani" -> R.drawable.ic_food_biryani
            else -> R.drawable.ic_launcher_foreground
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
