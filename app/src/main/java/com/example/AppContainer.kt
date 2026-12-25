package com.example

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.TradeRepository
import com.example.data.remote.BinanceMarketClient

class AppContainer(context: Context) {
    private val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val marketClient: BinanceMarketClient by lazy { BinanceMarketClient() }
    val tradeRepository: TradeRepository by lazy {
        TradeRepository(context, database.tradeDao())
    }
}
