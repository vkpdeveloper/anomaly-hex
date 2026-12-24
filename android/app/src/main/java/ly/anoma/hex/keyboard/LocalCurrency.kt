package ly.anoma.hex.keyboard

import android.os.LocaleList
import java.util.Currency
import java.util.Locale

/** The ?123 page's ₹ becomes the phone's own from its region, when its
 * currency has one of a fixed set of single-character symbols. The currency code decides, so a symbol
 * never changes with the phone's language. No country, an unknown currency and USD keep ₹: many phones
 * in India are left on US English, and $ is one page away. */
internal object LocalCurrency {
    private val symbols = mapOf("GBP" to '£', "EUR" to '€', "JPY" to '¥', "CNY" to '¥', "INR" to '₹',
        "PHP" to '₱', "KRW" to '₩', "RUB" to '₽', "UAH" to '₴',
        "TRY" to '₺')

    /** [currencyCode]'s symbol, or null when Hex has none for it. */
    fun symbol(currencyCode: String): Char? = symbols[currencyCode]

    /** The symbol of the first locale in [locales] with a country, read by its currency code, or null. */
    fun symbol(locales: List<Locale>): Char? {
        val locale = locales.firstOrNull { it.country.isNotEmpty() } ?: return null
        return try { Currency.getInstance(locale)?.currencyCode?.let(::symbol) } catch (_: IllegalArgumentException) { null }
    }

    // Prefer the first locale with a region, even when the keyboard language differs.
    val key: Char by lazy {
        val locales: LocaleList? = LocaleList.getDefault()
        val regions = if (locales == null) listOf(Locale.getDefault()) else (0 until locales.size()).map { locales[it] }
        symbol(regions) ?: '₹'
    }

    val otherKeys get() = "€¥$¢".replace(key, '£')

    private const val ALTERNATIVES = "¢€£₹¥₱₺"
    fun holds(key: Char) = if (key == '$') ALTERNATIVES else "$" + ALTERNATIVES.replace(key.toString(), "")
}
