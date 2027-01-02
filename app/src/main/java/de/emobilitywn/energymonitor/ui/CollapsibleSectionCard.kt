package de.emobilitywn.energymonitor.ui

import android.content.Context
import android.content.SharedPreferences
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

internal class CollapsibleState(
    private val preferences: SharedPreferences,
    private val preferenceKey: String,
    initialExpanded: Boolean
) {
    var expanded by mutableStateOf(initialExpanded)
        private set

    fun toggle() {
        expanded = !expanded
        preferences.edit()
            .putBoolean(preferenceKey, expanded)
            .apply()
    }
}

@Composable
internal fun rememberCollapsibleState(preferenceKey: String): CollapsibleState {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    return remember(preferenceKey) {
        CollapsibleState(
            preferences = preferences,
            preferenceKey = preferenceKey,
            initialExpanded = preferences.getBoolean(preferenceKey, true)
        )
    }
}

@Composable
internal fun CollapsibleSectionCard(
    title: String,
    preferenceKey: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val state = rememberCollapsibleState(preferenceKey)
    SectionCard(
        title = title,
        modifier = modifier,
        subtitle = if (state.expanded) subtitle else null,
        action = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.expanded) {
                    action?.invoke()
                }
                CollapseToggle(
                    expanded = state.expanded,
                    onToggle = state::toggle
                )
            }
        }
    ) {
        if (state.expanded) {
            content()
        }
    }
}

@Composable
internal fun CollapseToggle(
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
