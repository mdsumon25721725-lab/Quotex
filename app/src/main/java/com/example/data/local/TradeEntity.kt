package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "demo_trades")
data class TradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val displayPair: String,
    val direction: String, // "UP" or "DOWN"
    val stakeAmount: Double,
    val payoutPercent: Int,
    val entryPrice: Double,
    val closePrice: Double? = null,
    val decimals: Int,
    val openedAtMs: Long,
    val expiresAtMs: Long,
    val status: String, // "ACTIVE", "WIN", "LOSS", "DRAW"
    val profitLoss: Double = 0.0,
    val signalAtEntry: String // SignalVerdict name
)
