package ly.anoma.hex.keyboard

import android.content.Context
import kotlin.math.roundToInt

internal class KeySettings(context: Context) {
    private val prefs = context.getSharedPreferences("typing", Context.MODE_PRIVATE)
    val height = prefs.getInt(HEIGHT, 100).coerceIn(75, 125)
    val delay = prefs.getInt(DELAY, KeyboardMetrics.LONG_PRESS.toInt()).coerceIn(100, 700)
    val strength = prefs.getInt(STRENGTH, 0).coerceIn(0, 100)
    val symbols = prefs.getBoolean(SYMBOLS, false)
    val haptics = prefs.getBoolean("haptics", true)
    val numbers = prefs.getBoolean("numberRow", false)
    val popups = prefs.getBoolean("popups", false)
    val trail = prefs.getBoolean("glideTrail", true)

    companion object {
        const val HEIGHT = "keyboardHeight"
        const val DELAY = "holdDelay"
        const val STRENGTH = "vibrationStrength"
        const val SYMBOLS = "letterSymbols"

        fun rowDelta(row: Int, percent: Int) = (row * (percent - 100) / 100f).roundToInt()
    }
}
