package ly.anoma.hex.keyboard

/** Where spaces go, as Gboard puts them (black box, Pixel 8 emulator, API 36), and iPhone Hex where
 * Gboard differs for the worse. */
internal object SpaceRules {
    /** Two spaces this close together after a word become ". " (Gboard: 0.87 s did, 1.07 s didn't). */
    const val DOUBLE_SPACE_MS = 950L

    /** Marks that take the space a picked suggestion typed ("Hello" picked, then "," gives "Hello,"). */
    const val CLAUSE_MARKS = ",.!?;:)"

    /** What goes against the word before rather than after a space a pick held (iPhone Hex's joiners). */
    const val JOINERS = ",.!?;:)]}'-/\"»…’”"

    // Code and addresses can occur inside an otherwise ordinary text field.
    fun prose(before: String): Boolean {
        for (i in before.indices.reversed()) {
            val c = before[i]
            if (c.isWhitespace()) break
            if (c in "@/_=<>\\`" || c == '.' && i < before.lastIndex) return false
        }
        return true
    }

    // Only move an automatic space after prose. A number, path or address stays literal.
    fun moveSpace(before: String, mark: String): Boolean {
        if (mark.length != 1 || mark[0] !in CLAUSE_MARKS) return false
        val word = before.trimEnd().takeLastWhile { !it.isWhitespace() }
        return word.isNotEmpty() && word.all { it.isLetter() || it in "'’" }
    }

    fun closingQuoteTakesSpace(before: String): Boolean {
        if (before.length < 2 || before.last() != ' ') return false
        val last = before[before.length - 2]
        if (last.isWhitespace() || last == '"' || last == '“') return false
        val paragraph = before.substringAfterLast('\n')
        return paragraph.count { it == '"' } % 2 == 1 || paragraph.count { it == '“' } > paragraph.count { it == '”' }
    }

    /** Whether a glided word after [before] takes a space first: it follows a word, a number or a closing
     * mark. A quote closes when something other than a space comes before it. */
    fun followsWord(before: String): Boolean {
        val last = before.lastOrNull() ?: return false
        return when {
            last.isLetterOrDigit() -> true
            last in "\"'\u2019\u201D" -> before.length >= 2 && !before[before.length - 2].isWhitespace()
            else -> last in ".,!?;:)]}»…%"
        }
    }

    /** Whether ". " may replace the space that ends [before]: it follows a letter or a digit. */
    fun periodFits(before: String) = before.length >= 2 && before.last() == ' ' &&
        before[before.length - 2].let { it.isLetterOrDigit() }

    /** Whether the text after the cursor already separates the word before it from what follows: a
     * space (not a line break) or a closing mark. A picked word then holds its space (iPhone Hex
     * #2214): Gboard steps over the space instead, and a word typed next joins the one after it. */
    fun separates(after: String?): Boolean {
        val first = after?.firstOrNull() ?: return false
        if (first.isWhitespace()) return first != '\n'
        return first in ".,!?;:)]}\"'»…’”"
    }
}
