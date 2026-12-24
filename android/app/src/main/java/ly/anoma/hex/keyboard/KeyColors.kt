package ly.anoma.hex.keyboard

import android.content.Context
import android.util.SparseIntArray
import ly.anoma.hex.R

internal enum class KeyColor(val label: String, val key: Int, val function: Int, val pressed: Int, val action: Int, val held: Int) {
    Default("Default", 0x37393B, 0x444746, 0x4E5052, 0xA8C7FA, 0xC2D7FB),
    Black("Black", 0x000000, 0x1C1C1E, 0x2C2C2E, 0x006BDA, 0x0062CC),
    White("White", 0xFFFFFF, 0xE3E3E6, 0xD8DCE4, 0x006BDA, 0x0062CC),
    Navy("Navy", 0x294875, 0x345381, 0x416190, 0x2563EB, 0x1D4ED8),
    Forest("Forest", 0x215339, 0x2D5E44, 0x3B6D51, 0x1F7A4C, 0x186B41),
    Ember("Ember", 0x6E3524, 0x7A402E, 0x894E3C, 0xC2410C, 0x9A3412),
    Burgundy("Burgundy", 0x6F303C, 0x7C3B47, 0x8B4955, 0xBC4059, 0x9E354A);

    companion object {
        const val SETTING = "keyColors"
        fun read(context: Context): KeyColor {
            val saved = context.getSharedPreferences("typing", Context.MODE_PRIVATE).getString(SETTING, null)
            return entries.firstOrNull { it.name == saved } ?: Default
        }
    }
}

/** One palette per input view. The strip, sheets and keys share the same foreground colours. */
internal class KeyColors(context: Context, val theme: KeyColor) {
    private val colors = SparseIntArray()
    operator fun get(id: Int) = colors.get(id)

    init {
        fun put(id: Int, rgb: Int) {
            colors.put(id, if (theme == KeyColor.Default) context.getColor(id) else rgb or 0xFF000000.toInt())
        }
        val white = theme == KeyColor.White
        val ink = if (white) 0 else 0xFFFFFF
        val background = when (theme) {
            KeyColor.White -> 0xC5C9D0
            KeyColor.Black -> 0x27272A
            else -> (theme.key and 0xFEFEFE) shr 1
        }
        put(R.color.kb_background, background)
        put(R.color.kb_emoji_background, background)
        put(R.color.kb_emoji_pill, theme.function)
        put(R.color.kb_key, theme.key)
        put(R.color.kb_function, theme.function)
        put(R.color.kb_key_pressed, theme.pressed)
        put(R.color.kb_function_pressed, theme.pressed)
        put(R.color.kb_enter, theme.action)
        put(R.color.kb_enter_pressed, theme.held)
        put(R.color.kb_enter_ink, 0xFFFFFF)
        put(R.color.kb_selected_ink, 0xFFFFFF)
        put(R.color.kb_ink, ink)
        put(R.color.kb_hint, ink)
        put(R.color.kb_quiet, if (white) 0x393D44 else 0xEBEFF5)
        put(R.color.kb_off, if (white) 0x525763 else 0xCDD1DA)
    }
}

internal fun Context.keyColor(id: Int) = if (this is HexKeyboard) keyColors[id] else getColor(id)
