package hu.sleepy.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SegmentedButton as M3SegmentedButton

/**
 * Jól látható fókuszkeret (Android TV távirányítóhoz, billentyűzethez).
 * A Material alap fókusz-jelzése túl halvány a tévén, ezért az interaktív elemek ezt a keretet kapják.
 * Fontos: a clickable/focusable elem ELŐTT kell állnia a modifier-láncban.
 */
@Composable
internal fun Modifier.tvFocus(shape: Shape = RoundedCornerShape(12.dp)): Modifier {
    var focused by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme.primary
    return this
        .onFocusChanged { focused = it.hasFocus }
        .then(if (focused) Modifier.border(3.dp, c, shape).background(c.copy(alpha = 0.14f), shape) else Modifier)
}

// ---- A Material elemek fókuszkeretes változatai. Ugyanazt a nevet viselik, a Ui.kt ezeket használja. ----

@Composable
internal fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.IconButton(onClick = onClick, modifier = modifier.tvFocus(CircleShape), enabled = enabled, content = content)

@Composable
internal fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    androidx.compose.material3.FilledIconButton(onClick = onClick, modifier = modifier.tvFocus(CircleShape), enabled = enabled, content = content)

@Composable
internal fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    androidx.compose.material3.Button(onClick = onClick, modifier = modifier.tvFocus(CircleShape), enabled = enabled, content = content)

@Composable
internal fun OutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = modifier.tvFocus(CircleShape), enabled = enabled, content = content)

@Composable
internal fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    androidx.compose.material3.TextButton(onClick = onClick, modifier = modifier.tvFocus(CircleShape), enabled = enabled, content = content)

@Composable
internal fun Switch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) =
    androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier.tvFocus(RoundedCornerShape(16.dp)), enabled = enabled)

@Composable
internal fun Tab(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, text: @Composable () -> Unit) =
    androidx.compose.material3.Tab(selected = selected, onClick = onClick, modifier = modifier.tvFocus(RoundedCornerShape(8.dp)), text = text)

@Composable
internal fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) =
    androidx.compose.material3.FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier.tvFocus(RoundedCornerShape(10.dp)))

@Composable
internal fun SingleChoiceSegmentedButtonRowScope.SegmentedButton(
    selected: Boolean, onClick: () -> Unit, shape: Shape, modifier: Modifier = Modifier, label: @Composable () -> Unit,
) = M3SegmentedButton(selected = selected, onClick = onClick, shape = shape, modifier = modifier.tvFocus(shape), label = label)
