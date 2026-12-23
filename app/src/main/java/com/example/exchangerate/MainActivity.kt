package com.example.exchangerate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.exchangerate.ui.ExchangeRateScreen
import com.example.exchangerate.ui.ExchangeRateViewModel
import com.example.exchangerate.ui.theme.ExchangeRateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExchangeRateTheme {
                val vm: ExchangeRateViewModel = viewModel()
                ExchangeRateScreen(viewModel = vm)
            }
        }
    }
}
