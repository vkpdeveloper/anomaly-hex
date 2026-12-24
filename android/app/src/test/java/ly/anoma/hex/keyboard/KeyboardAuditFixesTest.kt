package ly.anoma.hex.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardAuditFixesTest {
    @Test fun aSynchronousEchoDoesNotApplyTheEditTwice() {
        val field = Field("one")
        lateinit var cache: CachedText
        val editor = object : KeyboardTextTarget by field {
            override fun commit(text: String): Boolean {
                val ok = field.commit(text)
                cache.selectionChanged(field.text.length, field.text.length)
                return ok
            }
            override fun deleteBefore(length: Int): Boolean {
                val ok = field.deleteBefore(length)
                cache.selectionChanged(field.text.length, field.text.length)
                return ok
            }
        }
        cache = CachedText(editor, { 0L })
        cache.started(3, 3, "one", "")
        cache.commit(" two")
        assertEquals(FieldState("one two", 7, 7), cache.all())
        cache.deleteBefore(4)
        assertEquals(FieldState("one", 3, 3), cache.all())
    }

    @Test fun aRewriteWithTheSameCaretInvalidatesBothSides() {
        val field = Field("abcd")
        field.setSelection(2, 2)
        val cache = CachedText(field, { 0L })
        cache.started(2, 2, "ab", "cd")
        field.text = "wxyz"
        cache.selectionChanged(2, 2)
        assertEquals("wx", cache.before(10))
        assertEquals("yz", cache.after(10))
    }

    @Test fun aPasteReportedAfterTheTimeoutMustBeReadBack() {
        val field = Field("")
        var now = 0L
        val cache = CachedText(field, { now })
        cache.started(0, 0, "", "")
        cache.commit("ab")
        field.text = "AB"
        now = 2_000
        cache.selectionChanged(2, 2)
        assertEquals("AB", cache.before(10))
    }

    @Test fun aWholeReadWithASelectionOrBadOffsetsCannotLeaveAStaleCopy() {
        val field = Field("hello")
        var state = FieldState("hello", 1, 4)
        val editor = object : KeyboardTextTarget by field {
            override fun all() = state
            override fun selected() = "ell"
        }
        val cache = CachedText(editor, { 0L })
        cache.started(5, 5, "hello", "")
        assertEquals(state, cache.allFromEditor())
        assertEquals("ell", cache.selected())
        state = FieldState("x", 4, 4)
        assertEquals(null, cache.allFromEditor())
    }
}
