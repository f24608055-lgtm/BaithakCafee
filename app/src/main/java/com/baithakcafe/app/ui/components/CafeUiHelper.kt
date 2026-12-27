package com.baithakcafe.app.ui.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.baithakcafe.app.R
import com.google.android.material.card.MaterialCardView
import java.util.Locale

/**
 * Shared UI factory helpers for consistent Baithak Café spacing, pills, cards,
 * typography, and food icon mapping across all portals.
 */
object CafeUiHelper {

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun formatPkr(amount: Double): String =
        "PKR ${String.format(Locale.US, "%,.2f", amount)}"

    fun formatPkrCompact(amount: Double): String =
        "PKR ${String.format(Locale.US, "%,.0f", amount)}"

    fun createStatusPill(
        context: Context,
        label: String,
        @ColorRes textColorRes: Int,
        @ColorRes bgColorRes: Int,
        @ColorRes strokeColorRes: Int? = null
    ): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 100).toFloat()
            setColor(ContextCompat.getColor(context, bgColorRes))
            if (strokeColorRes != null) {
                setStroke(dp(context, 1), ContextCompat.getColor(context, strokeColorRes))
            }
        }
        return TextView(context).apply {
            text = label
            background = bg
            setTextColor(ContextCompat.getColor(context, textColorRes))
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
            gravity = Gravity.CENTER
            maxLines = 1
        }
    }

    fun statusStyleFor(status: String): Triple<Int, Int, Int?> {
        return when (status.lowercase()) {
            "completed", "verified", "paid", "active", "present", "available", "ready" ->
                Triple(R.color.cafe_success, R.color.cafe_success_bg, null)
            "preparing", "in kitchen", "payment submitted", "payment verification",
            "pending confirmation", "pending", "late", "unpaid" ->
                Triple(R.color.cafe_warning, R.color.cafe_warning_bg, null)
            "cancelled", "rejected", "deactivated", "absent", "out of stock", "unavailable" ->
                Triple(R.color.cafe_error, R.color.cafe_error_bg, null)
            "confirmed", "awaiting payment", "on leave" ->
                Triple(R.color.cafe_info, R.color.cafe_info_bg, null)
            else ->
                Triple(R.color.cafe_primary, R.color.cafe_gold_soft, R.color.cafe_gold_border)
        }
    }

    fun createItemCard(
        context: Context,
        @ColorRes bgColorRes: Int = R.color.card_background,
        @ColorRes strokeColorRes: Int = R.color.divider_color,
        paddingDp: Int = 14,
        bottomMarginDp: Int = 10
    ): Pair<MaterialCardView, LinearLayout> {
        val card = MaterialCardView(context).apply {
            radius = dp(context, 18).toFloat()
            cardElevation = 0f
            strokeWidth = dp(context, 1)
            strokeColor = ContextCompat.getColor(context, strokeColorRes)
            setCardBackgroundColor(ContextCompat.getColor(context, bgColorRes))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(context, bottomMarginDp)
            }
        }
        val inner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(context, paddingDp)
            setPadding(p, p, p, p)
        }
        card.addView(inner)
        return card to inner
    }

    fun createHairlineDivider(context: Context, verticalMarginDp: Int = 8): View {
        return View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, 1)
            ).apply {
                val m = dp(context, verticalMarginDp)
                setMargins(0, m, 0, m)
            }
            setBackgroundColor(ContextCompat.getColor(context, R.color.divider_color))
        }
    }

    fun createEmptyStateText(context: Context, message: String): TextView {
        return TextView(context).apply {
            text = message
            setTextColor(ContextCompat.getColor(context, R.color.muted_text))
            textSize = 14f
            gravity = Gravity.CENTER
            val p = dp(context, 16)
            setPadding(p, p, p, p)
            background = ContextCompat.getDrawable(context, R.drawable.bg_surface_inset)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    /** Price as shown to customers, e.g. "Rs 1,250". */
    fun formatRs(amount: Double): String = "Rs ${String.format(Locale.US, "%,.0f", amount)}"

    @ColorRes
    fun categoryTint(category: String): Int = when (category) {
        "Tea and Coffee" -> R.color.tint_tea
        "Breakfast" -> R.color.tint_breakfast
        "Sandwiches" -> R.color.tint_sandwich
        "Burgers" -> R.color.tint_burger
        "Pizza" -> R.color.tint_pizza
        "BBQ and Karahi" -> R.color.tint_bbq
        "Rolls and Wraps" -> R.color.tint_roll
        "Snacks" -> R.color.tint_snack
        "Special Items" -> R.color.tint_special
        "Desserts" -> R.color.tint_dessert
        "Cold Drinks" -> R.color.tint_cold
        else -> R.color.cafe_surface_tint
    }

    fun getFoodDrawableId(resName: String): Int = when (resName) {
        "ic_food_chai" -> R.drawable.ic_food_chai
        "ic_food_green_tea" -> R.drawable.ic_food_green_tea
        "ic_food_coffee" -> R.drawable.ic_food_coffee
        "ic_food_halwa_puri" -> R.drawable.ic_food_halwa_puri
        "ic_food_omelette" -> R.drawable.ic_food_omelette
        "ic_food_paratha" -> R.drawable.ic_food_paratha
        "ic_food_nihari" -> R.drawable.ic_food_nihari
        "ic_food_toast" -> R.drawable.ic_food_toast
        "ic_food_pancakes" -> R.drawable.ic_food_pancakes
        "ic_food_club_sandwich" -> R.drawable.ic_food_club_sandwich
        "ic_food_panini" -> R.drawable.ic_food_panini
        "ic_food_burger" -> R.drawable.ic_food_burger
        "ic_food_pizza" -> R.drawable.ic_food_pizza
        "ic_food_karahi" -> R.drawable.ic_food_karahi
        "ic_food_tikka" -> R.drawable.ic_food_tikka
        "ic_food_kebab" -> R.drawable.ic_food_kebab
        "ic_food_naan" -> R.drawable.ic_food_naan
        "ic_food_roll" -> R.drawable.ic_food_roll
        "ic_food_samosa" -> R.drawable.ic_food_samosa
        "ic_food_pakora" -> R.drawable.ic_food_pakora
        "ic_food_fries" -> R.drawable.ic_food_fries
        "ic_food_loaded_fries" -> R.drawable.ic_food_loaded_fries
        "ic_food_wings" -> R.drawable.ic_food_wings
        "ic_food_nuggets" -> R.drawable.ic_food_nuggets
        "ic_food_biryani" -> R.drawable.ic_food_biryani
        "ic_food_daal" -> R.drawable.ic_food_daal
        "ic_food_lava_cake" -> R.drawable.ic_food_lava_cake
        "ic_food_brownie" -> R.drawable.ic_food_brownie
        "ic_food_gulab_jamun" -> R.drawable.ic_food_gulab_jamun
        "ic_food_kheer" -> R.drawable.ic_food_kheer
        "ic_food_ice_cream" -> R.drawable.ic_food_ice_cream
        "ic_food_cold_drink" -> R.drawable.ic_food_cold_drink
        "ic_food_orange_juice" -> R.drawable.ic_food_orange_juice
        "ic_food_shake" -> R.drawable.ic_food_shake
        "ic_food_cold_coffee" -> R.drawable.ic_food_cold_coffee
        "ic_food_lassi" -> R.drawable.ic_food_lassi
        "ic_food_water" -> R.drawable.ic_food_water
        else -> R.drawable.ic_baithak_logo
    }
}
