package com.example.data.remote

import android.util.Log
import com.example.data.model.AssetTicker
import com.example.data.model.Candle
import com.example.data.model.SUPPORTED_ASSETS
import com.example.data.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface WsStreamEvent {
    data object Connected : WsStreamEvent
    data class CandleUpdate(val candle: Candle) : WsStreamEvent
    data class Disconnected(val reason: String?) : WsStreamEvent
}

class BinanceMarketClient {
    companion object {
        private const val TAG = "BinanceMarketClient"
        private val REST_BASES = listOf(
            "https://data-api.binance.vision",
            "https://api.binance.com"
        )
        private val WS_BASES = listOf(
            "wss://data-stream.binance.vision:9443/ws",
            "wss://stream.binance.com:9443/ws"
        )
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun fetchKlines(
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 120
    ): Result<List<Candle>> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (base in REST_BASES) {
            try {
                val url = "$base/api/v3/klines?symbol=$symbol&interval=${timeframe.apiValue}&limit=$limit"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    val array = JSONArray(body)
                    val candles = ArrayList<Candle>(array.length())
                    for (i in 0 until array.length()) {
                        val row = array.getJSONArray(i)
                        val isLast = i == array.length() - 1
                        candles.add(
                            Candle(
                                openTimeMs = row.getLong(0),
                                open = row.getString(1).toDouble(),
                                high = row.getString(2).toDouble(),
                                low = row.getString(3).toDouble(),
                                close = row.getString(4).toDouble(),
                                volume = row.getString(5).toDouble(),
                                closeTimeMs = row.getLong(6),
                                isClosed = !isLast
                            )
                        )
                    }
                    return@withContext Result.success(candles)
                }
            } catch (e: Exception) {
                Log.w(TAG, "REST klines failed on $base for $symbol: ${e.message}")
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Unable to load market data"))
    }

    suspend fun fetchTickers(): Result<Map<String, AssetTicker>> = withContext(Dispatchers.IO) {
        val symbolsJson = SUPPORTED_ASSETS.joinToString(
            prefix = "[",
            postfix = "]"
        ) { "\"${it.symbol}\"" }
        val encoded = java.net.URLEncoder.encode(symbolsJson, "UTF-8")
        var lastError: Throwable? = null
        for (base in REST_BASES) {
            try {
                val url = "$base/api/v3/ticker/24hr?symbols=$encoded"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    val array = JSONArray(body)
                    val map = LinkedHashMap<String, AssetTicker>(array.length())
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val symbol = obj.getString("symbol")
                        map[symbol] = AssetTicker(
                            symbol = symbol,
                            lastPrice = obj.getString("lastPrice").toDouble(),
                            changePercent24h = obj.getString("priceChangePercent").toDouble(),
                            high24h = obj.getString("highPrice").toDouble(),
                            low24h = obj.getString("lowPrice").toDouble(),
                            quoteVolume24h = obj.getString("quoteVolume").toDouble()
                        )
                    }
                    return@withContext Result.success(map)
                }
            } catch (e: Exception) {
                Log.w(TAG, "REST tickers failed on $base: ${e.message}")
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Unable to load tickers"))
    }

    fun streamKline(
        symbol: String,
        timeframe: Timeframe,
        endpointIndex: Int = 0
    ): Flow<WsStreamEvent> = callbackFlow {
        val base = WS_BASES[endpointIndex % WS_BASES.size]
        val url = "$base/${symbol.lowercase()}@kline_${timeframe.apiValue}"
        val request = Request.Builder().url(url).build()

        val ws: WebSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(WsStreamEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val k = root.optJSONObject("k") ?: return
                    val candle = Candle(
                        openTimeMs = k.getLong("t"),
                        open = k.getString("o").toDouble(),
                        high = k.getString("h").toDouble(),
                        low = k.getString("l").toDouble(),
                        close = k.getString("c").toDouble(),
                        volume = k.getString("v").toDouble(),
                        closeTimeMs = k.getLong("T"),
                        isClosed = k.getBoolean("x")
                    )
                    trySend(WsStreamEvent.CandleUpdate(candle))
                } catch (e: Exception) {
                    Log.w(TAG, "WS parse error: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "WS failure on $url: ${t.message}")
                trySend(WsStreamEvent.Disconnected(t.message))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                trySend(WsStreamEvent.Disconnected(reason.ifBlank { "Closed ($code)" }))
            }
        })

        awaitClose {
            ws.cancel()
        }
    }
}
