# Android keyboard checks

`android/` is this fork's own keyboard. What it does, setting by setting, is in
[`android/README.md`](../android/README.md), and how it reaches the computer is
in [`phone-dictation.md`](phone-dictation.md). This page has the test behind
each behaviour, how far it was seen working, and the few behaviours the README
leaves out or still describes as they were.

## Behaviour to read here first

```ts
Tap the mic -> records until the mic is tapped again (a held mic, until it is let go)
├── A pause never ends it
├── The 16 MiB upload limit (about 8.7 minutes) -> stops and sends by itself
└── No voice above the room's noise -> not sent, "No speech"
Your Hindi spellings -> used only once English's word list has loaded
Icon of a copied link's site -> also kept in the app's cache for 30 days
Floating button
├── An empty field's placeholder -> not read as text
├── A field that reports no cursor -> the transcript is pasted where the app's own cursor is
└── No focused field, or a paste the app refuses -> copied, "Copied"
```

## Checks

The tests are JVM unit tests in `android/app/src/test/`. "Emulator" is what was
seen by hand on a Pixel emulator, and "No" means no run was recorded. Nothing
here records a run on a physical phone. The README has the checks for the
clipboard panel, texted codes, and link clean-up.

### Typing

| Behaviour | Tests | Emulator |
| --- | --- | --- |
| Hinglish layout, tapped or glided | `HinglishTest` | No |
| Marks on a held period, number row | `PeriodAndNumberRowTest` | No |
| The fix shows as you type; space or return applies exactly that fix | `StripTimingTest`, `StripRankingTest` | A few words |
| Words cut short, stretched words, known Hinglish words | `SlippedPrefixTest`, `AutocorrectRestraintTest` | A few words |
| Next-word model settles a slipped last letter | `NextWordsTest` | A few words |
| A correction you undo or retype stays off | `AutocorrectRejectionTest`, `UndoneWordTest` | A few words |
| Your own spellings | `SpellingsTest`, `SpellingPreferenceTest` | No |
| Two-finger undo and redo | `UndoTest` | Yes |
| Undo takes back a word's count, redo counts it again | `LearningUndoReturnTest` | No |
| Cut and Copy on a selection, shift and slide on space | `SelectionTest` | Cut only |
| Sums and conversions | `QuickMathTest` | Yes |
| Text shortcuts with blanks | `SnippetsTest` | Yes |
| Free times | `FreeTimesTest` | Yes, with a local test calendar |
| Emoji for a word | `EmojiSuggestionsTest` | Yes: shown, picked, learned |
| Strip in fields that turn off suggestions | None | Yes, in Contacts search |
| Email addresses, personal-dictionary shortcuts | `AddressesAndShortcutsTest` | No |
| The computer's one-word replacements | `ReplacementsTest` | No |
| Spell checker | `SpellCheckTest` (its sentence case needs `HEX_TINYFIX_DIR`) | Yes, in a platform text field |
| Fix button | `TinyfixTest` (needs `HEX_TINYFIX_DIR`) | Yes: fix, undo, download |
| Typing log | `TypingLogEventsTest` | No |

### Clipboard and autofill

| Behaviour | Tests | Emulator |
| --- | --- | --- |
| Phone numbers, links, and dates in a copy as their own chips | `ClipPiecesTest` | Yes, strip and panel |
| Tracking removed from links | `LinksTest` | Yes |
| Recent screenshots | `ClipHistoryTest`, `RecentImagesTest` | No |
| Autofill chips | `InlineChipsTest` | From a test autofill service; no real password manager |

### Dictation

| Behaviour | Tests | Emulator |
| --- | --- | --- |
| A recording with no voice isn't sent | `VoiceHeardTest` | No |
| The app and language sent with a recording | `OriginTest`, and `src/local_api/phone/origin.rs` | No |
| "Send it" and "scratch that" | `SpokenSendTest` | No |
