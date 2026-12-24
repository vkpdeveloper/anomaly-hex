package ly.anoma.hex.keyboard

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalCurrencyTest {
    @Test fun theFirstRegionDecidesTheKey() {
        for ((region, key) in mapOf("IN" to '₹', "GB" to '£', "FR" to '€', "JP" to '¥', "TR" to '₺')) {
            assertEquals(key, LocalCurrency.symbol(listOf(Locale.ENGLISH, Locale.forLanguageTag("en-$region"), Locale.US)))
            assertEquals('$', LocalCurrency.holds(key).first())
            assertEquals(0, LocalCurrency.holds(key).count { it == key })
        }
        assertNull(LocalCurrency.symbol(listOf(Locale.US)))
        assertNull(LocalCurrency.symbol(listOf(Locale.ENGLISH)))
        assertNull(LocalCurrency.symbol(listOf(Locale.forLanguageTag("de-CH"))))
    }

    @Test fun thePageAndHoldListUseTheSameSymbol() {
        val key = LocalCurrency.key
        assertEquals(key, KeyboardLetters.numbers[1][2])
        assertEquals(10, KeyboardLetters.symbols[1].length)
        assertEquals(LocalCurrency.holds(key), LetterFeedback.symbolHolds(key).joinToString(""))
    }
}
