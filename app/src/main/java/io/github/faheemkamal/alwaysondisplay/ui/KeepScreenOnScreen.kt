package io.github.faheemkamal.alwaysondisplay.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.faheemkamal.alwaysondisplay.R

/** Test tag of the big on/off button. */
const val TOGGLE_TEST_TAG = "keep_screen_on_toggle"

/**
 * @param onAllowTimeoutChange opens the "Modify system settings" page, or null once the app may
 *     change the screen timeout.
 * @param onAddTile shows Android's prompt to add the Quick Settings tile, or null where Android
 *     can't do that (before Android 13); a tip is shown instead.
 */
@Composable
fun KeepScreenOnScreen(
    isOn: Boolean,
    onToggle: () -> Unit,
    onAllowTimeoutChange: (() -> Unit)?,
    onAddTile: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (isOn) colors.primaryContainer else colors.surface, label = "background",
    )
    val content by animateColorAsState(
        if (isOn) colors.onPrimaryContainer else colors.onSurface, label = "content",
    )

    Surface(modifier = modifier.fillMaxSize(), color = background, contentColor = content) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val buttonSize = (min(maxWidth, maxHeight) * 0.5f).coerceIn(120.dp, 220.dp)
            // Centred when it fits, scrollable when it doesn't (small screens in landscape).
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(40.dp))
                KeepScreenOnButton(isOn = isOn, onToggle = onToggle, size = buttonSize)
                Spacer(Modifier.height(40.dp))
                Text(
                    text = stringResource(if (isOn) R.string.status_on else R.string.status_off),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(if (isOn) R.string.hint_on else R.string.hint_off),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (onAllowTimeoutChange != null) {
                    Spacer(Modifier.height(24.dp))
                    TimeoutPermissionCard(onAllow = onAllowTimeoutChange)
                }
                Spacer(Modifier.height(32.dp))
                if (onAddTile != null) {
                    TextButton(onClick = onAddTile) { Text(stringResource(R.string.add_tile)) }
                } else {
                    Text(
                        text = stringResource(R.string.add_tile_tip),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Asks for "Modify system settings", which some phones need before they keep the screen on. */
@Composable
private fun TimeoutPermissionCard(onAllow: () -> Unit) {
    Card(modifier = Modifier.widthIn(max = 480.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.timeout_permission_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.timeout_permission_text),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAllow, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.timeout_permission_allow))
            }
        }
    }
}

@Composable
private fun KeepScreenOnButton(isOn: Boolean, onToggle: () -> Unit, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val buttonColor by animateColorAsState(
        if (isOn) colors.primary else colors.surfaceContainerHighest, label = "button",
    )
    val iconColor by animateColorAsState(
        if (isOn) colors.onPrimary else colors.onSurfaceVariant, label = "icon",
    )
    val label = stringResource(R.string.toggle_label)

    Box(contentAlignment = Alignment.Center) {
        if (isOn) PulsingGlow(color = colors.primary, size = size)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .shadow(elevation = if (isOn) 12.dp else 3.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(buttonColor)
                .toggleable(value = isOn, role = Role.Switch, onValueChange = { onToggle() })
                .semantics { contentDescription = label }
                .testTag(TOGGLE_TEST_TAG),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sun),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(size * 0.45f),
            )
        }
    }
}

/** A soft ring that keeps pulsing out from the button while the screen is being kept on. */
@Composable
private fun PulsingGlow(color: Color, size: Dp) {
    val transition = rememberInfiniteTransition(label = "glow")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearOutSlowInEasing)),
        label = "pulse",
    )
    Canvas(Modifier.size(size)) {
        val p = progress.value
        drawCircle(
            color = color.copy(alpha = 0.35f * (1f - p)),
            radius = this.size.minDimension / 2f * (1f + 0.4f * p),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OffPreview() {
    AlwaysOnDisplayTheme {
        KeepScreenOnScreen(isOn = false, onToggle = {}, onAllowTimeoutChange = {}, onAddTile = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun OnPreview() {
    AlwaysOnDisplayTheme {
        KeepScreenOnScreen(isOn = true, onToggle = {}, onAllowTimeoutChange = null, onAddTile = {})
    }
}
