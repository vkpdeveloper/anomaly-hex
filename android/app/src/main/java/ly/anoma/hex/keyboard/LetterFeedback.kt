package ly.anoma.hex.keyboard

import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import ly.anoma.hex.R
import ly.anoma.hex.useSans
import android.graphics.Color
import kotlin.math.roundToInt

/** Both callouts live inside the input window. No popup takes focus away from the editor. */
internal class LetterFeedback(private val host: ViewGroup) {
    private val context = host.context
    private fun dp(n: Int) = (context.resources.displayMetrics.density * n).roundToInt()
    private val pad = dp(3)
    private val rowHeight = dp(42)
    private fun face(id: Int, radius: Int, border: Boolean = false) = GradientDrawable().apply {
        setColor(context.keyColor(id)); cornerRadius = dp(radius).toFloat()
        if (border) setStroke(dp(1), context.keyColor(R.color.kb_function))
    }
    // One bar, its rows and their labels are made once and refilled for each pop-up: building a dozen
    // views and drawables as the finger lands is what a press had to wait for.
    private val bar = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = face(R.color.kb_key, 12, true); elevation = dp(4).toFloat(); setPadding(pad, pad, pad, pad)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
    private var shown = false
    // The option under the finger. It takes the one shared [selection] drawable, so moving along the
    // options recolours two labels instead of making a drawable for each.
    private val selection = face(R.color.kb_enter, 9)
    private val ink = context.keyColor(R.color.kb_ink)
    private val litInk = context.keyColor(R.color.kb_enter_ink)
    private var lit: TextView? = null
    // While a held key's list is open the keys behind it fade, as Gboard's do, so the list's edges never
    // sit against half a key. The fade is in the colour, not the view's alpha, which would draw the whole
    // view into an offscreen layer.
    private val scrim = View(context).apply {
        val keyboard = context.keyColor(R.color.kb_background)
        setBackgroundColor((keyboard and 0xFFFFFF) or ((Color.alpha(keyboard) * 0.67f).roundToInt() shl 24))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var dimmed = false
    // The options shown, nearest the key first; a held key's options are chosen by sliding.
    private var rows: List<List<String>> = emptyList()
    private var row = 0
    private var index = 0
    private var left = 0
    private var cell = 0
    private var holding = false
    // Where the finger was when the list opened, and the option under it then. The choice follows the
    // finger's travel from there, so a finger resting off the key's centre, or drifting a little, keeps
    // the option it opened on; only a slide of half an option or more picks another.
    private var start = 0
    private var originX = Float.NaN
    private var originY = Float.NaN
    // A pick list's held key (its keycap, widened by [pad] each side) and the list's bottom edge, in the
    // host's coordinates; null for every other list.
    private var picking: Rect? = null
    private var listBottom = 0
    val choosing get() = holding
    fun selected() = rows.getOrNull(row)?.getOrNull(index)
    fun clear() {
        if (shown) { host.overlay.remove(bar); shown = false }
        rows = emptyList(); holding = false; picking = null
        if (dimmed) { host.overlay.remove(scrim); dimmed = false }
    }
    /** A key the keys were drawn again without, while its finger was down, has nothing to show a pop-up over. */
    private fun inHost(key: View): Boolean {
        var parent = key.parent
        while (parent != null) { if (parent === host) return true; parent = parent.parent }
        return false
    }
    /** The key's pop-up: one option shows the letter above the finger; more are a held key's list in one
     * row, the first under the finger and the rest reading away from the nearer edge. */
    fun present(key: View, options: List<String>, hold: Boolean = false) = show(key, listOf(options), 0, hold)
    /** A held key's options in rows above it, the first row nearest the key, with [above] of that row over
     * the key. Nothing is chosen while the finger stays on the key, so lifting there types the key itself;
     * sliding up or across onto an option chooses the one under the finger ([pickAt]). */
    fun pick(key: View, options: List<List<String>>, above: Int) = show(key, options, above, true, pick = true)
    private fun show(key: View, options: List<List<String>>, default: Int, hold: Boolean, pick: Boolean = false) {
        clear()
        if (host.width <= 0 || options.firstOrNull().isNullOrEmpty() || !inHost(key)) return
        val r = Rect(0, 0, key.width, key.height); host.offsetDescendantRectToMyCoords(key, r)
        val reverse = !pick && hold && options.size == 1 && options[0].size > 1 && r.centerX() > host.width * .52
        rows = if (reverse) listOf(options[0].reversed()) else options
        holding = hold; row = 0
        index = (if (reverse) rows[0].lastIndex - default else default).coerceIn(0, rows[0].lastIndex)
        start = index; originX = Float.NaN; originY = Float.NaN
        val columns = rows.maxOf { it.size }
        val edge = dp(4)
        cell = if (hold) minOf(key.width.coerceIn(dp(28), dp(38)), (host.width - 2 * (edge + pad)) / columns) else key.width + dp(6)
        val w = cell * columns + 2 * pad; val h = rowHeight * rows.size + 2 * pad
        left = (r.centerX() - pad - cell * index - cell / 2).coerceIn(edge, host.width - w - edge)
        val y = (r.top - h - dp(2)).coerceAtLeast(0)
        fill(hold)
        highlight()
        bar.requestLayout()
        bar.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        bar.layout(left, y, left + w, y + h)
        if (pick) { picking = Rect(r.left - pad, r.top, r.right + pad, r.bottom); listBottom = y + h; index = -1; highlight() }
        if (hold) { scrim.layout(0, 0, host.width, host.height); host.overlay.add(scrim); dimmed = true }
        host.overlay.add(bar); shown = true
    }
    /** The finger moved to ([x], [y]) in the host's coordinates: the option its travel since the list
     * opened reaches, one per option's width across and one row per row's height up. */
    fun move(x: Float, y: Float) {
        if (!holding) return
        picking?.let { key ->
            val at = pickAt(x, y, key.left, key.right, key.top, left + pad, listBottom - pad, cell, rowHeight, rows.map { it.size })
            val (nextRow, next) = at ?: (0 to -1)
            if (row != nextRow || index != next) { row = nextRow; index = next; highlight() }
            return
        }
        if (originX.isNaN()) { originX = x; originY = y; return }
        val nextRow = ((originY - y) / rowHeight).roundToInt().coerceIn(0, rows.lastIndex)
        val next = (start + ((x - originX) / cell).roundToInt()).coerceIn(0, rows[nextRow].lastIndex)
        if (row != nextRow || index != next) { row = nextRow; index = next; highlight() }
    }
    /** Puts [rows] in the bar's rows and labels, making more only when a list is longer than any before. */
    private fun fill(hold: Boolean) {
        val textSize = if (hold) 22f else 27f
        for (r in 0 until maxOf(rows.size, bar.childCount)) {
            val line = if (r < bar.childCount) bar.getChildAt(r) as LinearLayout
                else LinearLayout(context).also { bar.addView(it, LinearLayout.LayoutParams(-1, rowHeight)) }
            val options = if (r < rows.size) rows[rows.lastIndex - r] else emptyList()
            line.visibility = if (options.isEmpty()) View.GONE else View.VISIBLE
            for (i in 0 until maxOf(options.size, line.childCount)) {
                val label = if (i < line.childCount) line.getChildAt(i) as TextView else TextView(context).apply {
                    gravity = Gravity.CENTER; useSans(); includeFontPadding = false; setTextColor(ink)
                    line.addView(this, LinearLayout.LayoutParams(cell, -1))
                }
                if (i >= options.size) { label.visibility = View.GONE; continue }
                label.visibility = View.VISIBLE
                label.text = options[i]
                label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, textSize)
                (label.layoutParams as LinearLayout.LayoutParams).width = cell
            }
        }
        // Every label starts plain; [highlight] lights the one under the finger.
        lit?.let { it.background = null; it.setTextColor(ink) }
        lit = null
    }
    private fun highlight() {
        val on = if (holding) rows.getOrNull(row)?.getOrNull(index)?.let { (bar.getChildAt(rows.lastIndex - row) as LinearLayout).getChildAt(index) as TextView } else null
        if (on === lit) return
        lit?.let { it.background = null; it.setTextColor(ink) }
        on?.let { it.background = selection; it.setTextColor(litInk) }
        lit = on
    }
    companion object {
        /** The (row, column) of a pick list's option a finger at ([x], [y]) is on: none while it is over the
         * held key (from [keyLeft] to [keyRight], below [keyTop]), else the row it is level with, counted up
         * from the options' [bottom] (anything lower is the first row), and the option under it in that row,
         * the end one past either end. [sizes] is each row's count, the first row first. */
        fun pickAt(x: Float, y: Float, keyLeft: Int, keyRight: Int, keyTop: Int, left: Int, bottom: Int, cell: Int,
                   rowHeight: Int, sizes: List<Int>): Pair<Int, Int>? {
            if (y >= keyTop && x >= keyLeft && x <= keyRight) return null
            val r = if (y >= bottom) 0 else ((bottom - y) / rowHeight).toInt().coerceIn(0, sizes.lastIndex)
            val i = if (x < left) 0 else ((x - left) / cell).toInt().coerceIn(0, sizes[r] - 1)
            return r to i
        }

        private val accents = mapOf('e' to "eèéêëēėę", 'a' to "aàáâäæãåā", 'i' to "iìíîïīį",
            'o' to "oôöòóœøōõ", 'u' to "uûüùúū", 'y' to "yÿ", 'n' to "nñń", 'c' to "cçćč",
            's' to "sßśš", 'z' to "zžźż", 'l' to "lł", 'ñ' to "ñn")
        fun options(c: Char, language: String): List<String> {
            val lower = c.lowercaseChar()
            val raw = when (language) {
                "es" -> when (lower) {
                    'a' -> "aáàäâãåąæāª"; 'e' -> "eéèëêęėē"; 'i' -> "iíïìîįī"; 'o' -> "oóòöôõøœōº"; 'u' -> "uúüùûū"; else -> accents[lower]
                }
                "nb" -> when (lower) {
                    'a' -> "aàáâäãā"; 'o' -> "oôöòóœōõ"; 'æ' -> "æä"; 'ø' -> "øö"; else -> accents[lower]
                }
                // Gboard's French and Italian long-press lists (Pixel 8 emulator, black box), most used first;
                // the apostrophe key holds the typographic quotes Gboard offers there.
                "fr" -> when (lower) {
                    'a' -> "aàâæáäãåāª"; 'e' -> "eéèêëēęė"; 'i' -> "iîïìíīįĩ"; 'o' -> "oôœöòóõøōº"; 'u' -> "uùûüúūũ"
                    'y' -> "yÿ"; 'c' -> "cçćč"; 'n' -> "nñ"; 's' -> "sß"; '\'' -> "'’‘‚‹›"; else -> null
                }
                "it" -> when (lower) {
                    'a' -> "aàáâäæãåāª"; 'e' -> "eèéêëęėē"; 'i' -> "iìíîïĩīį"; 'o' -> "oòóôöõøœōº"; 'u' -> "uùúûüũū"
                    'c' -> "cçčć"; 'n' -> "nñ"; 's' -> "sß"; else -> null
                }
                "de" -> when (lower) {
                    'a' -> "aàáâæãåā"; 'o' -> "oôòóœøōõ"; 'u' -> "uûùúū"; else -> accents[lower]
                }
                else -> accents[lower]
            }
            return raw.orEmpty().map { (if (c.isUpperCase()) (if (it == 'ß') 'ẞ' else it.uppercaseChar()) else it).toString() }
        }

        private val letterSymbols = "asdfghjklñzxcvbnm".toList().zip("@#\$_&-+()/*\"':;!?".toList()).toMap()
        private val topSymbols = "qwertyuiop".toList().zip("%\\|=[]<>{}".toList()).toMap()

        fun hint(c: Char, language: String, row: Int, numbers: Boolean, symbols: Boolean): Char? {
            if (row == 0 && !numbers) KeyboardLetters.digit(language, c)?.let { return it }
            if (!symbols) return null
            return letterSymbols[c] ?: if (row == 0) topSymbols[c] else null
        }

        /** What a held letter offers: on row 1 its digit first, under the finger (Gboard types the digit
         * when a held q to p lifts), then its accents with the letter itself. */
        fun holds(c: Char, language: String, digit: Char?): List<String> {
            val accents = options(c, language)
            return if (digit == null) accents else listOf(digit.toString()) + accents
        }

        // Gboard's held symbols (Pixel 8 emulator, API 36, black box) on the keys Hex's pages share with
        // its: the option Gboard selects first, then the rest left to right. Digits offer themselves first.
        private val symbols = mapOf('1' to "1½⅓¼⅕⅙⅐⅛⅑⅒", '2' to "2⅔⅖", '3' to "3⅗¾⅜", '4' to "4⅘", '5' to "5⅝⅚",
            '7' to "7⅞", '0' to "0∅ⁿ", '#' to "№", '$' to LocalCurrency.holds('$'), LocalCurrency.key to LocalCurrency.holds(LocalCurrency.key), '-' to "_—–·", '+' to "±", '(' to "<[{",
            ')' to ">]}", '*' to "†★‡", '"' to "”„“«»", '\'' to "’‚‘‹›", '!' to "¡", '?' to "¿‽", '.' to "…",
            '%' to "‰℅", '^' to "↑←↓→", '=' to "≠∞≈", '<' to "≤«‹⟨", '>' to "≥⟩»›", '•' to "♪♣♠♥♦")
        fun symbolHolds(c: Char): List<String> = symbols[c].orEmpty().map { it.toString() }

        /** The period key's held punctuation on the letters page, the row nearest the key first, as Gboard
         * shows it on a Pixel: AOSP LatinIME's `morekeys_punctuation` (`!autoColumnOrder!8,\\,,?,!,#,),(,/,;,',@,:,-,\",+,\\%,&`),
         * which Gboard kept, laid out the way LatinIME's auto column order places it beside the right edge:
         * the comma over the period, ? right of it, the rest reading left, then the second row the same way. */
        val periodHolds = listOf(listOf(";", "/", "(", ")", "#", "!", ",", "?"), listOf("&", "%", "+", "\"", "-", ":", "'", "@"))
        /** The option in the nearest row that sits over the period: the comma. */
        const val PERIOD_DEFAULT = 6
    }
}
