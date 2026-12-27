package com.baithakcafe.app.ui.customer

import android.os.Bundle
import android.view.View
import android.widget.GridLayout
import com.baithakcafe.app.R
import com.baithakcafe.app.data.TableSession
import com.baithakcafe.app.databinding.SheetTableBinding
import com.baithakcafe.app.ui.components.BaseSheet
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.button.MaterialButton

class TableSheet : BaseSheet(R.layout.sheet_table) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val grid = SheetTableBinding.bind(view).tableGrid
        val density = resources.displayMetrics.density
        for (table in 1..TableSession.TABLE_COUNT) {
            val style = if (table == TableSession.number.value) com.google.android.material.R.attr.materialButtonStyle
            else com.google.android.material.R.attr.materialButtonOutlinedStyle
            grid.addView(
                MaterialButton(requireContext(), null, style).apply {
                    text = table.toString()
                    textSize = 17f
                    contentDescription = "Table $table"
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(0, 0, 0, 0)
                    setOnClickListener {
                        TableSession.select(table)
                        dismiss()
                    }
                },
                GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
                    width = 0
                    height = (60 * density).toInt()
                    setMargins((4 * density).toInt(), 0, (4 * density).toInt(), 0)
                }
            )
        }
        Motion.stagger(grid)
    }
}
