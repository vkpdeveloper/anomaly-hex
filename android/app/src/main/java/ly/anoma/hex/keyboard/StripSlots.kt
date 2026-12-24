package ly.anoma.hex.keyboard

import ly.anoma.hex.typing.Suggestion

/** Where the strip's suggestions show: three word slots, left to right, then two emoji slots. */
internal object StripSlots {
    const val COUNT = 5
    private val WORDS = 0..2
    private val EMOJI = 3..4

    /** The typing model's slots in its order. With what was typed among them they show as given: typed
     * on the left, then the fix or the likeliest word in the middle. Without it, the likeliest word takes
     * the middle and the next the left, as Gboard places them. With emoji, two words come first, in
     * the order given, and up to two emoji after them in the third word's place. A phrase takes the
     * middle slot, at twice its width, and one word the left. */
    fun place(list: List<Suggestion>): Array<Suggestion?> {
        val shown = arrayOfNulls<Suggestion>(COUNT)
        var words = 0
        var emoji = EMOJI.first
        var phrase: Suggestion? = null
        var ordered = false
        for (i in list.indices) {
            val s = list[i]
            when (s.kind) {
                Suggestion.Kind.Emoji -> {
                    if (emoji <= EMOJI.last) shown[emoji++] = s
                    ordered = true
                }
                Suggestion.Kind.Phrase -> if (phrase == null) phrase = s
                else -> {
                    if (s.kind == Suggestion.Kind.Typed) ordered = true
                    if (words <= WORDS.last) shown[words++] = s
                }
            }
        }
        if (phrase != null) {
            shown[1] = phrase
            shown[2] = null
        } else if (emoji > EMOJI.first) {
            shown[2] = null
        } else if (!ordered) {
            val best = shown[0]
            shown[0] = shown[1]
            shown[1] = best
        }
        return shown
    }

    private fun inOrder(list: List<Suggestion>) =
        list.any { it.kind == Suggestion.Kind.Emoji || it.kind == Suggestion.Kind.Typed }

    // Equal tap targets until shrinking alone would cut a word. Borrow only unused room
    // from the other slots, keeping at least three quarters of each. Both arrays are reused.
    fun fit(widths: FloatArray, rooms: FloatArray, count: Int, available: Int, padding: Int, scale: Float, phrase: Boolean) {
        if (phrase) {
            rooms[0] = available / 3f
            rooms[1] = available - rooms[0]
            return
        }
        val equal = available.toFloat() / count
        var spare = 0f
        var need = 0f
        for (i in 0 until count) {
            val delta = kotlin.math.ceil(widths[i] * scale) + padding - equal
            rooms[i] = maxOf(delta, -equal / 4)
            if (delta > 0) need += delta else spare -= rooms[i]
        }
        val move = minOf(need, spare)
        for (i in 0 until count) {
            val delta = rooms[i]
            rooms[i] = when {
                move <= 0 -> equal
                delta > 0 -> equal + delta * move / need
                else -> equal + delta * move / spare
            }
        }
    }

    // As letters change, keep surviving completions in place without displacing the literal,
    // the correction, or a phrase. Copy only when two visible words actually need to swap.
    fun continuing(before: Array<Suggestion?>, next: List<Suggestion>): List<Suggestion> {
        if (next.size < 2 || next.any { it.kind == Suggestion.Kind.Phrase }) return next
        val ordered = inOrder(next)
        val count = minOf(next.size, if (next.any { it.kind == Suggestion.Kind.Emoji }) 2 else 3)
        var moved: MutableList<Suggestion>? = null
        for (i in 0 until count) {
            val slot = if (ordered || i == 2) i else 1 - i
            val old = before[slot] ?: continue
            val words = moved ?: next
            if (words[i].kind != Suggestion.Kind.Word || words[i].text == old.text) continue
            for (j in 0 until count) {
                if (words[j].kind != Suggestion.Kind.Word || words[j].text != old.text) continue
                if (moved == null) moved = next.toMutableList()
                java.util.Collections.swap(moved, i, j)
                break
            }
        }
        return moved ?: next
    }

    /**
     * [next] in the order that keeps what [before] (as [place] put it) already showed where it was: the
     * same suggestions show as [next] alone would show, but one that was shown stays in its slot (a word
     * that became the fix turns bold where it is) and only the slots whose suggestion went take the new
     * ones. For a strip worked out again for the same text, so nothing moves while you read it.
     *
     * [late]: [next] has words that came after [before] showed (the next-word model's). Then no word shown
     * goes, not even one [next] dropped: the new words only fill slots left empty, and with [swap] the best
     * of them takes the place of the shown word [next] ranks lowest when it ranks above it. What was typed,
     * the fix and the likeliest word shown never go, so a word isn't swapped as it's tapped.
     */
    fun steady(before: Array<Suggestion?>, next: List<Suggestion>, late: Boolean = false, swap: Boolean = false): List<Suggestion> {
        if (next.any { it.kind == Suggestion.Kind.Phrase } || before.any { it?.kind == Suggestion.Kind.Phrase }) return next
        val wanted = if (late) kept(before, next, swap) else next
        val placed = place(wanted)
        val slots = placed.copyOf()
        settle(before, placed, slots, WORDS)
        settle(before, placed, slots, EMOJI)
        // Back to the order [place] reads, with what doesn't fit after what shows, as in [next].
        val words = (if (inOrder(wanted)) WORDS.map { slots[it] } else listOf(slots[1], slots[0], slots[2])).filterNotNull()
        val emoji = EMOJI.mapNotNull { slots[it] }
        val rest = wanted.filter { s -> slots.none { it === s } }
        return words + rest.filter { it.kind != Suggestion.Kind.Emoji } + emoji + rest.filter { it.kind == Suggestion.Kind.Emoji }
    }

    // [next]'s words for a late strip: the words [before] shows (as [next] marks them, when it has them) in
    // [next]'s order, the swapped one's place taken by the best new word, then the other new words for empty slots.
    private fun kept(before: Array<Suggestion?>, next: List<Suggestion>, swap: Boolean): List<Suggestion> {
        val words = next.filter { it.kind != Suggestion.Kind.Emoji }
        fun rank(s: Suggestion) = words.indexOfFirst { it.text == s.text }.let { if (it < 0) words.size else it }
        // The order [place] read them in, so the likeliest is the one it put in the middle.
        val order = if (before.any { it?.kind == Suggestion.Kind.Typed || it?.kind == Suggestion.Kind.Emoji }) WORDS.toList() else listOf(1, 0, 2)
        val was = order.mapNotNull { before[it] }
        val likeliest = was.firstOrNull { it.kind != Suggestion.Kind.Typed }?.text
        val shown = was.map { s -> words.firstOrNull { it.text == s.text } ?: s }.sortedBy(::rank).toMutableList()
        val fresh = words.filter { n -> shown.none { it.text == n.text } }.toMutableList()
        val weakest = shown.lastOrNull { it.text != likeliest && (it.kind == Suggestion.Kind.Word || it.kind == Suggestion.Kind.Next) }
        val best = fresh.firstOrNull()
        if (swap && weakest != null && best != null && rank(best) < rank(weakest)) {
            shown[shown.indexOf(weakest)] = best; fresh.remove(best)
        }
        return shown + fresh + next.filter { it.kind == Suggestion.Kind.Emoji }
    }

    // [placed]'s suggestions in [range] go back to the slot [before] showed them in, the others to the
    // slots left, their own first. Only the slots [placed] fills are used, so [place] can show the result.
    private fun settle(before: Array<Suggestion?>, placed: Array<Suggestion?>, slots: Array<Suggestion?>, range: IntRange) {
        val free = range.filter { placed[it] != null }.toMutableList()
        val left = ArrayList<Suggestion>()
        range.forEach { slots[it] = null }
        for (s in range.mapNotNull { placed[it] }) {
            val was = free.firstOrNull { before[it]?.text == s.text }
            if (was != null) { slots[was] = s; free.remove(was) } else left += s
        }
        for (s in left) {
            val own = range.first { placed[it] === s }
            val i = if (own in free) own else free.first()
            slots[i] = s; free.remove(i)
        }
    }
}
