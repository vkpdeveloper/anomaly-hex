package ly.anoma.hex.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyGestureTest {
    @Test fun stripAndSameKeyRolloverCommitOnlyOnceInOrder() {
        val roll = Rollover()
        val key = Any()
        val events = mutableListOf<Int>()
        roll.down(key) { events.add(1) }
        roll.flush()
        roll.down(key) { events.add(2) }
        roll.flush()
        events.add(3)
        roll.flush()
        assertFalse(roll.up(key))
        assertEquals(listOf(1, 2, 3), events)
        roll.down(key) { events.add(4) }
        roll.clear()
        roll.flush()
        assertEquals(3, events.size)
    }

    @Test fun slidesClampStaleOffsetsAndTickOnlyAtNewPositions() {
        val editor = object : KeyboardTextTarget by Field("ab cd") {
            var selection = 5 to 5
            override fun setSelection(start: Int, end: Int): Boolean {
                selection = start to end
                return true
            }
        }
        val delete = DeleteSlide(editor, 1, "ab cd")
        assertTrue(delete.select(1))
        assertEquals(3 to 5, editor.selection)
        assertFalse(delete.select(1))
        assertTrue(delete.select(2))
        assertEquals(0 to 5, editor.selection)
        assertFalse(delete.select(3))
        assertTrue(delete.select(0))
        val cursor = CursorSlide(editor, 1, 7, readable = true)
        assertTrue(cursor.moveTo(-1))
        assertEquals(4 to 4, editor.selection)
        assertFalse(cursor.moveTo(-1))
        assertTrue(cursor.moveTo(-5))
        assertFalse(cursor.moveTo(-9))
        assertTrue(cursor.moveTo(0))
        assertEquals(5 to 7, editor.selection)
        assertFalse(cursor.moveTo(1))
        val closed = object : KeyboardTextTarget by editor { override fun setSelection(start: Int, end: Int) = false }
        assertFalse(CursorSlide(closed, 1, 7, readable = true).moveTo(-1))
    }
}
