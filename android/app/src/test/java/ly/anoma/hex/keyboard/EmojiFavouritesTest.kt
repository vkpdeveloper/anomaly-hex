package ly.anoma.hex.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiFavouritesTest {
    @Test fun pinningAtCapacityDropsTheOldestAndHoldingAgainUnpins() {
        val full = List(EmojiFavourites.CAPACITY) { it.toString() }
        val pinned = EmojiFavourites.toggle(full, "👩‍🚀")
        assertEquals(full.drop(1) + "👩‍🚀", pinned)
        assertEquals(full.drop(1), EmojiFavourites.toggle(pinned, "👩‍🚀"))
    }
}
