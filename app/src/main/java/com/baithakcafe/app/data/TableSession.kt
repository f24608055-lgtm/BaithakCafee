package com.baithakcafe.app.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/** The table this phone is ordering from. */
object TableSession {
    const val TABLE_COUNT = 20

    private val _number = MutableLiveData(1)
    val number: LiveData<Int> get() = _number

    val label: String get() = "Table #${_number.value}"
    val token: String get() = "SECURE-TBL-TOKEN-${_number.value}"

    fun select(table: Int) {
        _number.value = table.coerceIn(1, TABLE_COUNT)
    }
}
