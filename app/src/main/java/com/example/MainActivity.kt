package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainScreen
import com.example.ui.TerminalViewModel
import com.example.ui.theme.QChartTheme

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appContainer = AppContainer(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0E121B")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#161C29"))
        )

        setContent {
            QChartTheme {
                val terminalViewModel: TerminalViewModel = viewModel(
                    factory = TerminalViewModel.Factory(
                        marketClient = appContainer.marketClient,
                        tradeRepository = appContainer.tradeRepository
                    )
                )
                MainScreen(viewModel = terminalViewModel)
            }
        }
    }
}
