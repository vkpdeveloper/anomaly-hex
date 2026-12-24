package ly.anoma.hex.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeySettingsTest {
    @Test fun digitsTakePriorityAndTheNumberRowRevealsTopSymbols() {
        fun hints(numbers: Boolean, symbols: Boolean) =
            KeyboardLetters.rows("en").mapIndexed { row, line ->
                line.map { LetterFeedback.hint(it, "en", row, numbers, symbols) ?: ' ' }.joinToString("")
            }
        assertEquals(listOf("1234567890", "         ", "       "), hints(false, false))
        assertEquals(listOf("1234567890", "@#\$_&-+()", "*\"':;!?"), hints(false, true))
        assertEquals("%\\|=[]<>{}", hints(true, true).first())
        assertNull(LetterFeedback.hint('q', "fr", 1, true, true))
        assertEquals('@', LetterFeedback.hint('a', "fr", 0, true, true))
        assertEquals('/', LetterFeedback.hint('ñ', "es", 1, false, true))
    }

    @Test fun hintsKeepEveryLayoutAndCaseAccentList() {
        for (language in listOf("en", "hien", "fr", "de", "es", "nb", "it")) {
            for ((row, line) in KeyboardLetters.rows(language).withIndex()) for (key in line) {
                val hint = LetterFeedback.hint(key, language, row, true, true)
                for (letter in listOf(key, key.uppercaseChar())) {
                    val expected = listOfNotNull(hint?.toString()) + LetterFeedback.options(letter, language)
                    assertEquals(expected, LetterFeedback.holds(letter, language, hint))
                }
            }
        }
    }

    @Test fun heightKeepsTheDefaultAndScalesEachRowEqually() {
        for (pitch in listOf(40, 51, 133)) for (numbers in listOf(false, true)) {
            val normal = PlaneRows(pitch, pitch + 5, numbers)
            assertEquals(0, KeySettings.rowDelta(pitch, 100))
            for (percent in listOf(75, 101, 125)) {
                val delta = KeySettings.rowDelta(pitch, percent)
                val resized = PlaneRows(pitch + delta, pitch + 5 + delta, numbers)
                assertEquals(normal.height + (if (numbers) 5 else 4) * delta, resized.height)
            }
        }
    }
}
