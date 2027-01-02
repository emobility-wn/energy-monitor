package de.emobilitywn.energymonitor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkEnergyColors = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF052E22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF38BDF8),
    background = Color(0xFF020617),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0F172A),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val LightEnergyColors = lightColorScheme(
    primary = Color(0xFF047857),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0369A1),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFB91C1C),
    onError = Color.White
)

@Composable
fun EnergyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalEnergyDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkEnergyColors else LightEnergyColors,
            content = content
        )
    }
}

val LocalEnergyDarkTheme = compositionLocalOf { true }

object EnergySourceColors {
    val wind = Color(0xFF38BDF8)
    val solar = Color(0xFFFBBF24)
    val biomass = Color(0xFF4ADE80)
    val water = Color(0xFF60A5FA)
    val storage = Color(0xFFA78BFA)
    val gas = Color(0xFFFB923C)
    val lignite = Color(0xFF94A3B8)
    val coal = Color(0xFF64748B)
    val nuclear = Color(0xFFF472B6)
    val other = Color(0xFF94A3B8)
    val load = Color(0xFFF472B6)
    val negativePrice = Color(0xFF34D399)

    @Composable
    fun forSource(key: String): Color {
        val darkTheme = LocalEnergyDarkTheme.current
        return when (key) {
            "wind" -> if (darkTheme) Color(0xFF58C4DD) else Color(0xFF0B6E8F)
            "solar" -> if (darkTheme) Color(0xFFF5D547) else Color(0xFFC98A06)
            "biomasse" -> if (darkTheme) Color(0xFF699C52) else Color(0xFF4B7A2E)
            "wasser" -> if (darkTheme) Color(0xFF3C96D2) else Color(0xFF29ABCA)
            "pumpspeicher" -> if (darkTheme) Color(0xFF5C93C2) else Color(0xFF1C758A)
            "gas" -> if (darkTheme) Color(0xFFFF862F) else Color(0xFFD96B18)
            "braunkohle" -> if (darkTheme) Color(0xFF9A7250) else Color(0xFF7C5338)
            "steinkohle" -> if (darkTheme) Color(0xFF78828D) else Color(0xFF4A5563)
            "atom_de" -> if (darkTheme) Color(0xFFA683B8) else Color(0xFF6B4C9A)
            else -> if (darkTheme) Color(0xFFD6D6D0) else Color(0xFF97A2AC)
        }
    }
}
