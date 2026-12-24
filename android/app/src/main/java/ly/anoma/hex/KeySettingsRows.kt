package ly.anoma.hex

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ly.anoma.hex.keyboard.KeySettings
import kotlin.math.roundToInt

@Composable internal fun KeySettingsRows(revision: Int) {
    val context = LocalContext.current
    val settings = remember(revision) { KeySettings(context) }
    val prefs = remember(context) { context.getSharedPreferences("typing", Context.MODE_PRIVATE) }
    @Composable fun slider(key: String, title: String, value: Int, range: IntProgression, label: String) {
        Rule()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                Label(title, weight = FontWeight.Medium)
                Label(label, muted = true)
            }
            val ink = colorResource(R.color.ink)
            Slider(value.toFloat(), { next -> prefs.edit().putInt(key, next.roundToInt()).apply() },
                modifier = Modifier.semantics { contentDescription = title; stateDescription = label },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                steps = (range.last - range.first) / range.step - 1,
                colors = SliderDefaults.colors(thumbColor = ink, activeTrackColor = ink,
                    activeTickColor = ink, inactiveTrackColor = colorResource(R.color.modifier),
                    inactiveTickColor = colorResource(R.color.modifier)))
        }
    }
    if (settings.haptics) slider(KeySettings.STRENGTH, "Vibration strength", settings.strength, 0..100 step 5,
        if (settings.strength == 0) "Phone default" else "${settings.strength}%")
    slider(KeySettings.DELAY, "Hold delay", settings.delay, 100..700 step 10, "${settings.delay} ms")
    Rule()
    Toggle("Symbols on letter keys", "Hold a letter to type its symbol", settings.symbols) {
        prefs.edit().putBoolean(KeySettings.SYMBOLS, it).apply()
    }
    slider(KeySettings.HEIGHT, "Keyboard height", settings.height, 75..125, "${settings.height}%")
}
