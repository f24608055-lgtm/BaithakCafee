package com.baithakcafe.app

import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.utils.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessLogicUnitTest {

    @Test
    fun testRoundQtyAvoidsFloatingPointArtifacts() {
        val result = DashboardRepository.roundQty(10.0 - 0.015 - 0.015)
        assertEquals(9.97, result, 0.00001)
    }

    @Test
    fun testCsvEscapingHandlesQuotesAndNewlines() {
        val escaped = CsvExporter.escapeCsv("Baithak \"Special\" Chai\nHot")
        assertEquals("\"Baithak \"\"Special\"\" Chai Hot\"", escaped)
    }

    @Test
    fun testRecipeIngredientsExistForSeededMenuItems() {
        val chaiRecipe = DashboardRepository.getRecipeIngredientsForMenuItem("m1")
        assertTrue("Kadak Chai should have recipe ingredients", chaiRecipe.isNotEmpty())
        assertTrue(chaiRecipe.any { it.inventoryItemId == "inv_tea" })
        assertTrue(chaiRecipe.any { it.inventoryItemId == "inv_milk" })
    }

    @Test
    fun testKarachiDateFormattingLength() {
        val dateKey = DashboardRepository.todayDateKey()
        val monthKey = DashboardRepository.currentMonthKey()
        val yearKey = DashboardRepository.currentYearKey()
        assertEquals(10, dateKey.length)
        assertEquals(7, monthKey.length)
        assertEquals(4, yearKey.length)
    }
}
