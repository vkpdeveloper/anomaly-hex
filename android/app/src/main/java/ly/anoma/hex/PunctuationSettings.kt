package ly.anoma.hex

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ly.anoma.hex.typing.TypingPreferences

@Composable
internal fun PunctuationSettings(typing: TypingPreferences, revision: Int) {
    Rule()
    Toggle("Space after punctuation", "Add one when . or , follows a suggestion",
        remember(revision) { typing.spaceAfterPunctuation }) { typing.spaceAfterPunctuation = it }
    Rule()
    Toggle("Smart quotes", "Use “quotes” and apostrophes like don’t",
        remember(revision) { typing.smartQuotes }) { typing.smartQuotes = it }
}
