package ly.anoma.hex

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ly.anoma.hex.keyboard.KeyColor

@Composable
internal fun KeyColorRow() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(KeyColor.read(context)) }
    val ink = colorResource(R.color.ink)
    Column(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
        Label("Key colors", weight = FontWeight.Medium, mod = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 8.dp)) {
            for (theme in KeyColor.entries) {
                val active = theme == selected
                Box(Modifier.size(48.dp).semantics { contentDescription = theme.label }
                    .selectable(active, role = Role.RadioButton) {
                        selected = theme
                        context.getSharedPreferences("typing", Context.MODE_PRIVATE).edit()
                            .putString(KeyColor.SETTING, theme.name).apply()
                    }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(38.dp).border(2.dp, if (active) ink else Color.Transparent, CircleShape)
                        .padding(5.dp).background(Color(theme.key or 0xFF000000.toInt()), CircleShape)) {
                        Box(Modifier.align(Alignment.BottomEnd).size(12.dp)
                            .background(Color(theme.action or 0xFF000000.toInt()), CircleShape))
                    }
                }
            }
        }
    }
}
