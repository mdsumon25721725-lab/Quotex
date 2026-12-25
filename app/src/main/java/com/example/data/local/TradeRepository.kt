package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.Flow

class TradeRepository(
    context: Context,
    private val tradeDao: TradeDao
) {
    private val prefs = context.applicationContext.getSharedPreferences("qchart_prefs", Context.MODE_PRIVATE)

    companion object {
        const val INITIAL_DEMO_BALANCE = 10_000.0
        private const val KEY_TOP_UP_BONUS = "demo_top_up_bonus"
    }

    val allTrades: Flow<List<TradeEntity>> = tradeDao.observeAllTrades()
    val activeTrades: Flow<List<TradeEntity>> = tradeDao.observeActiveTrades()

    fun getTopUpBonus(): Double =
        java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_TOP_UP_BONUS, java.lang.Double.doubleToRawLongBits(0.0))
        )

    fun setTopUpBonus(amount: Double) {
        prefs.edit().putLong(KEY_TOP_UP_BONUS, java.lang.Double.doubleToRawLongBits(amount)).apply()
    }

    fun addRefillToReachMinimum(currentBalance: Double) {
        if (currentBalance < INITIAL_DEMO_BALANCE) {
            val needed = INITIAL_DEMO_BALANCE - currentBalance
            setTopUpBonus(getTopUpBonus() + needed)
        }
    }

    suspend fun openTrade(trade: TradeEntity): Long = tradeDao.insertTrade(trade)

    suspend fun settleTrade(trade: TradeEntity) = tradeDao.updateTrade(trade)

    suspend fun resetAll() {
        tradeDao.deleteAllTrades()
        setTopUpBonus(0.0)
    }
}
