package com.baithakcafe.app.ui.customer

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import com.baithakcafe.app.R
import com.baithakcafe.app.data.CartStore
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.databinding.SheetDishBinding
import com.baithakcafe.app.ui.components.BaseSheet
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.FoodPhotos
import com.baithakcafe.app.ui.components.Motion

class DishSheet : BaseSheet(R.layout.sheet_dish) {

    private var item: MenuItem? = null
    private var quantity = 1
    private var drift: ValueAnimator? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val item = item ?: return dismiss() // recreated after the app was killed
        val b = SheetDishBinding.bind(view)

        b.dishStage.setBackgroundResource(CafeUiHelper.categoryTint(item.category))
        FoodPhotos.show(b.dishImage, item)
        b.dishName.text = item.name
        b.dishPrice.text = CafeUiHelper.formatRs(item.price)
        b.dishDescription.text = item.description
        b.dishIngredients.text = "Made with ${item.ingredients.replaceFirstChar { it.lowercase() }}"
        b.dishIngredients.isVisible = item.ingredients.isNotBlank()

        drift = Motion.drift(b.dishImage)

        fun show() {
            b.stepper.quantity.text = quantity.toString()
            b.stepper.minus.isEnabled = quantity > 1
            b.addButton.text = if (item.isAvailable) "Add, ${CafeUiHelper.formatRs(item.price * quantity)}" else "Sold out"
            b.addButton.isEnabled = item.isAvailable
        }
        b.stepper.root.isVisible = item.isAvailable
        b.noteLayout.isVisible = item.isAvailable
        b.stepper.minus.setOnClickListener { quantity--; show(); Motion.pop(b.stepper.quantity) }
        b.stepper.plus.setOnClickListener { quantity++; show(); Motion.pop(b.stepper.quantity) }
        b.addButton.setOnClickListener {
            CartStore.add(item, quantity, b.noteEditText.text.toString().trim())
            dismiss()
        }
        show()
    }

    override fun onDestroyView() {
        drift?.cancel()
        super.onDestroyView()
    }

    companion object {
        fun of(item: MenuItem) = DishSheet().apply { this.item = item }
    }
}
