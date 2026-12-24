package ly.anoma.hex.keyboard

import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import ly.anoma.hex.R
import ly.anoma.hex.typing.Suggestion

/** The keyboard's root view: the toolbar and the keys, or the emoji panel, the menu or the clipboard in their place. */
internal class KeyboardView(context: Context, private val ime: HexKeyboard) : LinearLayout(context), KeyboardSurface {
    var lastPage: KeyboardPage? = null
        private set
    private val feedback = LetterFeedback(this)
    private val toolbar = Toolbar(context, ime, ::openMenu, ::openClipboard, ::openEmoji)
    private val keys = KeyPlaneView(context, ime, this, feedback)
    private val emoji = EmojiPanel(context, ime, ::closeEmoji, ::openSearch)
    private val search = EmojiSearchBar(context, back = ::openEmoji, clear = { ime.engine.stopSearch(); ime.engine.startSearch() })
    private val results = EmojiResults(context, ime)
    private val clipboard = ClipboardPanel(context, ime, ::closeClipboard, ::openClipboardSearch)
    private val clipSearch = EmojiSearchBar(context, back = ::openClipboard,
        clear = { ime.engine.stopSearch(); ime.engine.startSearch(clips = true) }, hint = R.string.keyboard_clipboard_search)
    private val clipResults = ClipResults(context) { text ->
        ime.engine.stopSearch(); ime.engine.configureTyping(keepWord = true); ime.engine.paste(text)
    }
    private val menu = MenuPanel(context, ime, ::closeMenu, ::openClipboard)
    private var phase = DictationPhase.Idle

    init {
        orientation = VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        // On edge-to-edge IME windows the system draws its back and switcher buttons and the
        // gesture handle over the bottom of our window: 48 dp, which Android 14 and later report
        // as the caption bar inside systemBars (navigationBars alone is the 24 dp handle). Keys stay
        // above it. Where the window already ends above the navigation bar (Android 12) it is 0.
        setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            if (paddingLeft != bars.left || paddingRight != bars.right || paddingBottom != bars.bottom) {
                setPadding(bars.left, 0, bars.right, bars.bottom)
                // Rotation can deliver insets inside the first measure, before the IME window grows.
                post { requestLayout() }
            }
            insets
        }
        setBackgroundColor(context.keyColor(R.color.kb_background))
        search.visibility = GONE
        addView(search, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight))
        results.visibility = GONE
        addView(results, LayoutParams(LayoutParams.MATCH_PARENT, results.wanted))
        clipSearch.visibility = GONE
        addView(clipSearch, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight))
        clipResults.visibility = GONE
        addView(clipResults, LayoutParams(LayoutParams.MATCH_PARENT, clipResults.wanted))
        addView(toolbar, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight))
        addView(keys, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        emoji.visibility = GONE
        addView(emoji, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight + keys.keysHeight))
        clipboard.visibility = GONE
        addView(clipboard, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight + keys.keysHeight))
        menu.visibility = GONE
        addView(menu, LayoutParams(LayoutParams.MATCH_PARENT, toolbar.toolbarHeight + keys.keysHeight))
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Commit before Android dispatches the next finger, even when it lands on the strip.
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) keys.flushRollover()
        return super.dispatchTouchEvent(event)
    }

    override fun showPage(page: KeyboardPage) {
        lastPage = page
        keys.showPage(page)
        // What TalkBack names the keyboard as it appears, as Gboard's "English (US) (QWERTY)".
        val title = context.getString(R.string.keyboard_pane, page.language.label)
        if (accessibilityPaneTitle != title) accessibilityPaneTitle = title
    }
    override fun suggestions(slots: List<Suggestion>) = toolbar.suggestions(slots)
    override fun undo(offer: UndoOffer?) = toolbar.undo(offer)
    override fun actions(list: List<StripAction>) = toolbar.actions(list)
    override fun fixOffer(shown: Boolean) = toolbar.fixOffer(shown)
    override fun typed() = toolbar.typed()
    override fun emojiRow(emoji: List<String>) = toolbar.found(emoji)
    /** The emoji search takes the toolbar's place: its bar, then what it found, over the keys. */
    override fun emojiSearch(query: String?, found: List<String>) {
        if (query == null) {
            search.visibility = GONE; results.visibility = GONE
            if (keys.visibility == VISIBLE) toolbar.visibility = VISIBLE
            return
        }
        search.show(query); results.show(found)
        search.visibility = VISIBLE; results.visibility = VISIBLE; toolbar.visibility = GONE
    }

    /** The clipboard's search takes the toolbar's place as the emoji search does: its bar, then the clips it
     * found, over the keys. */
    override fun clipboardSearch(query: String?) {
        if (query == null) {
            clipSearch.visibility = GONE; clipResults.visibility = GONE
            if (keys.visibility == VISIBLE) toolbar.visibility = VISIBLE
            return
        }
        clipSearch.show(query); clipResults.show(ClipHistory.search(ime.clips.clips, query))
        clipSearch.visibility = VISIBLE; clipResults.visibility = VISIBLE; toolbar.visibility = GONE
    }

    fun openEmoji() {
        ime.engine.stopSearch()
        keys.cancelGestures(); ime.engine.pause()
        toolbar.visibility = GONE; keys.visibility = GONE; emoji.visibility = VISIBLE
        setBackgroundColor(context.keyColor(R.color.kb_emoji_background))
        emoji.open()
    }
    fun closeEmoji() {
        if (emoji.visibility != VISIBLE) return
        emoji.visibility = GONE; toolbar.visibility = VISIBLE; keys.visibility = VISIBLE
        setBackgroundColor(context.keyColor(R.color.kb_background))
        ime.engine.configureTyping(keepWord = true)
    }
    /** The emoji search, from the panel: its bar and results over the keys, which type into it. */
    private fun openSearch() {
        emoji.visibility = GONE; keys.visibility = VISIBLE
        setBackgroundColor(context.keyColor(R.color.kb_background))
        ime.engine.configureTyping(keepWord = true)
        ime.engine.startSearch()
    }
    /** The menu takes the toolbar's and the keys' place at their height, so the editor doesn't move. */
    private fun openMenu() {
        keys.cancelGestures(); toolbar.cancelGestures(); ime.engine.pause()
        toolbar.visibility = GONE; keys.visibility = GONE; menu.visibility = VISIBLE
        menu.open()
    }
    private fun closeMenu() {
        if (menu.visibility != VISIBLE) return
        menu.visibility = GONE; toolbar.visibility = VISIBLE; keys.visibility = VISIBLE
        ime.engine.configureTyping(keepWord = true)
    }
    /** The clipboard, from the menu or back from its search, at the toolbar's and the keys' height. */
    private fun openClipboard() {
        ime.engine.stopSearch()
        keys.cancelGestures(); ime.engine.pause()
        menu.visibility = GONE; toolbar.visibility = GONE; keys.visibility = GONE; clipboard.visibility = VISIBLE
        clipboard.open()
    }
    /** The clipboard's search, from its panel: its bar and the clips it found over the keys, which type into it. */
    private fun openClipboardSearch() {
        clipboard.visibility = GONE; keys.visibility = VISIBLE
        ime.engine.configureTyping(keepWord = true)
        ime.engine.startSearch(clips = true)
    }
    fun closeClipboard() {
        if (clipboard.visibility != VISIBLE) return
        clipboard.visibility = GONE; toolbar.visibility = VISIBLE; keys.visibility = VISIBLE
        ime.engine.configureTyping(keepWord = true)
    }
    /** The clips, the photos or the chip's offer changed ([ClipKeeper]). */
    fun clipsChanged() {
        toolbar.update()
        if (clipboard.visibility == VISIBLE) clipboard.show()
        if (clipSearch.visibility == VISIBLE) ime.engine.refreshSearch()
    }
    fun dictation(phase: DictationPhase) {
        cue(this.phase, phase); this.phase = phase
        keepScreenOn = phase != DictationPhase.Idle // Nobody touches the screen while talking, so it would time out.
        if (phase != DictationPhase.Idle) { ime.engine.stopSearch(); closeEmoji(); closeMenu(); closeClipboard() }
        toolbar.dictation(phase)
    }
    /** A light tap as the microphone opens and a lighter tick as it closes, so someone using TalkBack,
     * which is quiet while Hex records, feels both ends. Android's own pair for a gesture's start and end. */
    private fun cue(from: DictationPhase, to: DictationPhase) {
        fun recording(p: DictationPhase) = p == DictationPhase.Listening
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val effect = when {
            !recording(from) && recording(to) -> if (modern) HapticFeedbackConstants.GESTURE_START else HapticFeedbackConstants.CONFIRM
            recording(from) && !recording(to) -> if (modern) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.CONTEXT_CLICK
            else -> return
        }
        if (vibrates(context, ime.feedback.haptics)) performHapticFeedback(effect)
    }
    fun level(peak: Float) = toolbar.level(peak)
    fun autofill(unpinned: List<View>, pinned: List<View>) = toolbar.autofill(unpinned, pinned)
    fun note(text: String) = toolbar.note(text)
    /** The fix button was turned on or off in Settings. */
    fun fixChanged() = toolbar.update()
    fun keySettingsChanged() {
        keys.settingsChanged()
        val target = toolbar.toolbarHeight + keys.keysHeight
        if (emoji.layoutParams.height == target) return
        for (panel in listOf(emoji, menu, clipboard)) panel.layoutParams = panel.layoutParams.apply { height = target }
    }
    /** The keyboard came up in a field. */
    fun shown() { ime.engine.stopSearch(); closeEmoji(); closeMenu(); closeClipboard(); toolbar.update() }
    fun cancelGestures() { toolbar.cancelGestures(); keys.cancelGestures() }
}
