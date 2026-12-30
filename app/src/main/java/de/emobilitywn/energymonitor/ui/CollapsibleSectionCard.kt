package de.emobilitywn.energymonitor.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun CollapsibleSectionCard(
    title: String,
    preferenceKey: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    var expanded by remember(preferenceKey) {
        mutableStateOf(preferences.getBoolean(preferenceKey, true))
    }
    SectionCard(
        title = title,
        modifier = modifier,
        subtitle = if (expanded) subtitle else null,
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (expanded) {
                    action?.invoke()
                }
                CollapseToggle(
                    expanded = expanded,
                    onToggle = {
                        expanded = !expanded
                        preferences.edit()
                            .putBoolean(preferenceKey, expanded)
                            .apply()
                    }
                )
            }
        }
    ) {
        if (expanded) {
            content()
        }
    }
}

@Composable
private fun CollapseToggle(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val label = if (expanded) "Bereich einklappen" else "Bereich ausklappen"
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(40.dp)
            .semantics { contentDescription = label }
            .clickable(onClick = onToggle, onClickLabel = label),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val path = Path().apply {
                if (expanded) {
                    moveTo(size.width * 0.2f, size.height * 0.3f)
                    lineTo(size.width * 0.8f, size.height * 0.3f)
                    lineTo(size.width * 0.5f, size.height * 0.7f)
                } else {
                    moveTo(size.width * 0.2f, size.height * 0.7f)
                    lineTo(size.width * 0.8f, size.height * 0.7f)
                    lineTo(size.width * 0.5f, size.height * 0.3f)
                }
                close()
            }
            drawPath(
                path = path,
                color = iconColor
            )
        }
    }
}

private const val PREFERENCES_NAME = "ui_collapsible_states"
