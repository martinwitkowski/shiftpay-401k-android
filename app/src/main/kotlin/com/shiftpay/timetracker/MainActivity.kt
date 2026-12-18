package com.shiftpay.timetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shiftpay.timetracker.data.FileShiftPayStorage
import com.shiftpay.timetracker.ui.ShiftPayApp
import com.shiftpay.timetracker.ui.ShiftPayViewModel
import com.shiftpay.timetracker.ui.theme.ShiftPay401kTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storage = FileShiftPayStorage(applicationContext)

        enableEdgeToEdge()
        setContent {
            ShiftPay401kTheme {
                val vm: ShiftPayViewModel = viewModel(factory = ShiftPayViewModel.factory(storage))
                ShiftPayApp(viewModel = vm)
            }
        }
    }
}
