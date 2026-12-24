package ly.anoma.hex.keyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo

/** URL and search fields still offer words and swipes. Only the user chooses a replacement. */
internal data class FieldTyping(val secure: Boolean, val words: Boolean, val corrects: Boolean, val learns: Boolean,
                                 val keyEvents: Boolean, val exact: Boolean = false) {
    companion object {
        fun of(inputType: Int, imeOptions: Int): FieldTyping {
            val kind = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            val secure = when (kind) {
                InputType.TYPE_CLASS_TEXT -> variation in setOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> false
            }
            val words = kind == InputType.TYPE_CLASS_TEXT && !secure && FieldKind.of(inputType) != FieldKind.Email
            // A URL or web search field (Chrome's address bar) reads words, as Gboard's swipes and strip do there.
            val exact = words && variation == InputType.TYPE_TEXT_VARIATION_URI
            // A field asking for no suggestions, completions or filtering still reads words; only an automatic
            // correction is off there.
            val corrects = words && !exact && variation != InputType.TYPE_TEXT_VARIATION_FILTER &&
                inputType and (InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE) == 0
            return FieldTyping(secure, words, corrects, imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0,
                keyEvents = kind == InputType.TYPE_NULL, exact = exact)
        }
    }
}
