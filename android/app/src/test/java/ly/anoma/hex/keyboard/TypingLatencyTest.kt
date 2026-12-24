package ly.anoma.hex.keyboard

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import java.io.File
import java.lang.reflect.Proxy
import ly.anoma.hex.speech.Spoken
import ly.anoma.hex.typing.Glides
import ly.anoma.hex.typing.SpatialDecoder
import ly.anoma.hex.typing.TypingModel
import ly.anoma.hex.typing.TypingPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class TypingLatencyTest {
    private val grid = Glides.grid()
    private val model = TypingModel.file(File("src/main/assets/typing/en.hextm"), "en")
    private val calls = mutableListOf<String>()
    private val keys = mutableListOf<Int>()
    private val editor = Field("")
    private var selection: IntRange? = null
    private val target = KeyboardTextTarget::class.java
    private val counted = Proxy.newProxyInstance(target.classLoader, arrayOf(target)) { _, method, args ->
        if (method.name != "getConnected") calls.add(method.name)
        if (method.name == "sendKey") keys.add(args!![0] as Int)
        val range = selection
        if (range != null) {
            when (method.name) {
                "all" -> return@newProxyInstance FieldState(editor.text, range.first, range.last)
                "selected" -> return@newProxyInstance editor.text.substring(range.first, range.last)
                "after" -> return@newProxyInstance editor.text.substring(range.last).take(args!![0] as Int)
                "commit" -> {
                    editor.text = editor.text.removeRange(range.first, range.last)
                    selection = null
                }
            }
        }
        method.invoke(editor, *args.orEmpty())
    } as KeyboardTextTarget
    private val text = CachedText(counted, { 0L }) { _, _ -> 0 }
    private val prefs = TypingPreferences(Prefs.context())
    private val engine = KeyboardEngine(text, prefs, { Spoken.English }, { SpatialDecoder(model) }, clock = { 0L })

    private fun start(type: Int = InputType.TYPE_CLASS_TEXT, options: Int = 0) {
        editor.text = ""
        editor.setSelection(0, 0)
        text.started(0, 0, "", "")
        engine.startInput(EditorInfo().apply { inputType = type; imeOptions = options; initialSelStart = 0; initialSelEnd = 0 })
        engine.opened()
        engine.configureTyping()
        calls.clear()
    }

    private fun tap(letters: String) {
        for (c in letters) grid.centres.getValue(c).let { engine.letter(c.toString(), it.x, it.y, grid) }
    }

    @Test fun fastTypingWithoutSelectionEchoes() {
        start()
        fun measure(vararg expected: String, run: () -> Unit) {
            calls.clear()
            run()
            assertEquals(expected.toList(), calls)
        }
        measure("commit") { tap("h") }
        tap("ello")
        measure("commit") { engine.space() }
        measure("deleteCodePointsBefore") { engine.delete() }
        measure("deleteBefore") { engine.deleteWord() }
        tap("hel")
        measure("beginBatch", "deleteBefore", "commit", "endBatch") { engine.pickSuggestion("hello") }
        assertEquals("hello", editor.text)
    }

    @Test fun aVerifiedReadAfterAnAppRewriteReplacesTheOldCopy() {
        start()
        tap("hello")
        editor.text = "other text"
        editor.setSelection(10, 10)
        text.allFromEditor()
        assertEquals("other text", text.before(20))
    }

    @Test fun replacingASelectionThenDeletingBeforeTheEcho() {
        start()
        tap("abc")
        selection = 1..3
        editor.setSelection(1, 1)
        text.selectionChanged(1, 3)
        engine.updateSelection(3, 3, 1, 3)
        tap("x")
        engine.delete()
        assertEquals("a", editor.text)
    }

    @Test fun theTerminalUsesOnlyKeyEventsForNavigationAndEditing() {
        start(InputType.TYPE_NULL or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        engine.delete()
        engine.deleteWord()
        engine.enter()
        val slide = engine.cursorSlide()
        slide.moveTo(-1)
        slide.moveTo(0)
        assertEquals(listOf(KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT), keys)
        assertEquals(List(5) { "sendKey" }, calls)
    }

    @Test fun urlAndSearchFieldsAcceptSwipesAndKeepTypedSpelling() {
        for (flag in listOf(InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE, InputType.TYPE_TEXT_VARIATION_FILTER)) {
            start(InputType.TYPE_CLASS_TEXT or flag)
            assertEquals(true, engine.glides)
            tap("tomorow"); engine.space()
            assertEquals("tomorow ", editor.text)
        }
    }

    @Test fun incognitoStillCorrectsWithoutCountingOrRemembering() {
        start(options = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        assertEquals(true, engine.glides)
        tap("tomorow"); engine.space()
        assertEquals("tomorrow ", editor.text)
        engine.delete()
        assertEquals(0L, engine.stats.keys)
        assertEquals(0L, engine.stats.words)
        assertEquals(0L, engine.stats.corrected)
        assertEquals(false, prefs.blocked("en", "tomorow", "tomorrow"))
    }

    @Test fun onlyPlainTextGetsSmartQuotes() {
        prefs.smartQuotes = true
        for (flag in listOf(InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, InputType.TYPE_TEXT_VARIATION_FILTER)) {
            start(InputType.TYPE_CLASS_TEXT or flag)
            engine.type("\"")
            assertEquals("\"", editor.text)
        }
        start()
        engine.type("\""); tap("hello"); engine.space(); engine.type("\"")
        assertEquals("“hello”", editor.text)
        engine.space(); engine.type("'"); engine.type("8"); engine.type("0")
        assertEquals("“hello” ’80", editor.text)
        start()
        engine.type("\""); tap("tomorow"); engine.type("\"")
        assertEquals("“tomorrow”", editor.text)
    }

    @Test fun aNewViewStillOffersToUndoADictation() {
        val offers = mutableListOf<UndoOffer?>()
        val surface = KeyboardSurface::class.java
        fun view() = Proxy.newProxyInstance(surface.classLoader, arrayOf(surface)) { _, method, args ->
            if (method.name == "undo") offers.add(args!![0] as UndoOffer?)
            null
        } as KeyboardSurface
        start()
        engine.surface = view()
        engine.insertDictation("See you at six.", "en")
        offers.clear()
        engine.surface = view(); engine.showUndo()
        assertEquals(listOf<UndoOffer?>(UndoOffer.Dictation), offers)
    }

    @Test fun punctuationUsesTheCorrectionsSpaceEvenAfterSwitchingPages() {
        for (on in listOf(false, true)) for (mark in listOf(".", ",", ")", "]", "}", "”", "\"")) {
            prefs.spaceAfterPunctuation = on
            start()
            tap("tomorow"); engine.space()
            assertEquals("tomorrow ", editor.text)
            engine.mode()
            engine.type(mark)
            // Off, the space you typed stays: "tomorrow :)".
            assertEquals(if (!on) "tomorrow $mark" else if (mark in ".,)") "tomorrow$mark " else "tomorrow$mark", editor.text)
        }
    }

    @Test fun punctuationCanMoveThePicksSpaceAndSwallowsOneExplicitSpace() {
        for (on in listOf(false, true)) {
            prefs.spaceAfterPunctuation = on
            start()
            tap("hel"); engine.pickSuggestion("hello"); engine.type(",")
            assertEquals(if (on) "hello, " else "hello,", editor.text)
            engine.space(); tap("a")
            assertEquals("hello, a", editor.text)
        }
    }

    @Test fun spacingLeavesLiteralTokensAndEllipsesAlone() {
        prefs.spaceAfterPunctuation = true
        for (token in listOf("9.99", "10:30", "one@example.org", "file.txt", "example.org", "...")) {
            start()
            token.forEach { engine.type(it.toString()) }
            assertEquals(token, editor.text)
        }
        start()
        tap("hel"); engine.pickSuggestion("hello"); repeat(3) { engine.type(".") }
        assertEquals("hello...", editor.text)
    }

    @Test fun aPickedWordCanStillStartAFileNameOrAddress() {
        prefs.spaceAfterPunctuation = true
        for (suffix in listOf("txt", "org")) {
            start()
            tap("fil"); engine.pickSuggestion("file"); engine.type("."); tap(suffix)
            assertEquals("file.$suffix", editor.text)
        }
    }

    @Test fun aSecondDeleteBeforeTheEchoDeletesTheCharacterBeforeTheSelection() {
        start()
        tap("hello")
        selection = 2..5
        editor.setSelection(2, 2)
        text.selectionChanged(2, 5)
        engine.updateSelection(5, 5, 2, 5)
        engine.delete()
        assertEquals("he", editor.text)
        engine.delete()
        assertEquals("h", editor.text)
    }

    @Test fun punctuationCorrectionCanBeUndone() {
        start()
        tap("tomorow"); engine.type("!")
        assertEquals("tomorrow!", editor.text)
        engine.delete()
        assertEquals("tomorow", editor.text)
    }

    @Test fun aHostPrefixEditKeepsTheActiveWord() {
        start()
        engine.paste("wait -- ")
        tap("tomorow")
        editor.text = "wait - tomorow"
        editor.setSelection(editor.text.length, editor.text.length)
        text.selectionChanged(15, 15)
        text.selectionChanged(14, 14)
        engine.updateSelection(8, 8, 14, 14)
        engine.space()
        assertEquals("wait - tomorrow ", editor.text)
    }

    @Test fun theNextFieldNeverInheritsAPickOrAPendingSelection() {
        start()
        tap("hel"); engine.pickSuggestion("hello")
        start()
        tap("a"); engine.delete()
        assertEquals("", editor.text)
    }

    @Test fun anIntermediateEchoCannotMoveTheCursorBehindTyping() {
        start()
        tap("hello")
        assertEquals(false, text.selectionChanged(2, 2))
        engine.cursorSlide().moveTo(-1)
        assertEquals("hell", editor.before(10))
        assertEquals("o", text.after(1))
    }
}
