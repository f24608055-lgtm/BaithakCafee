package com.baithakcafe.app.ui.customer

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.databinding.FragmentQrTableScannerBinding

@SuppressLint("SetTextI18n")
class QrTableScannerFragment : Fragment(R.layout.fragment_qr_table_scanner) {

    private var _binding: FragmentQrTableScannerBinding? = null
    private val binding get() = _binding!!

    companion object {
        var activeTableNumber: String = "Table #1"
        var activeTableToken: String = "TBL-TOKEN-01"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQrTableScannerBinding.bind(view)

        val tableNumbers = (1..20).map { "Table #$it" }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, tableNumbers)
        binding.tableSpinner.adapter = adapter

        val currentIdx = tableNumbers.indexOf(activeTableNumber).coerceAtLeast(0)
        binding.tableSpinner.setSelection(currentIdx)

        binding.tableSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val num = position + 1
                activeTableNumber = "Table #$num"
                activeTableToken = "SECURE-TBL-TOKEN-$num"
                binding.tableTokenTv.text = getString(R.string.token_format, activeTableToken)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        binding.backBtn.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.scanQrBtn.setOnClickListener {
            Toast.makeText(requireContext(), "QR Code Scanned! Opening Menu for $activeTableNumber", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_qrScanner_to_customer)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
