package de.pabich.buzzer.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Darstellung im Spiel, unabhängig vom Gerät (Wunsch vom 28.12.2026): Eine in Android groß eingestellte Schrift
 * wird auf die normale Größe begrenzt, und schmale oder niedrige Bildschirme (auch durch eine vergrößerte
 * Anzeige) werden gleichmäßig verkleinert, bis sie so viel Platz bieten wie das Referenzgerät
 * ([REFERENCE_WIDTH] × [REFERENCE_HEIGHT]). Größere Bildschirme bleiben unverändert.
 */
object GameScale {
    val REFERENCE_WIDTH: Dp = 400.dp
    val REFERENCE_HEIGHT: Dp = 740.dp
    const val MIN_FACTOR = 0.8f
    const val MAX_FONT_SCALE = 1.0f

    /** Verkleinerungsfaktor für einen Bereich von [width] × [height] (in dp der Systemeinstellung). */
    fun factor(width: Dp, height: Dp): Float =
        minOf(1f, width / REFERENCE_WIDTH, height / REFERENCE_HEIGHT).coerceAtLeast(MIN_FACTOR)

    /** Schriftfaktor im Spiel: höchstens normal groß, eine kleinere Systemschrift bleibt. */
    fun fontScale(system: Float): Float = minOf(system, MAX_FONT_SCALE)
}

@Composable
fun GameScaled(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val factor = GameScale.factor(maxWidth, maxHeight)
        val game = Density(base.density * factor, GameScale.fontScale(base.fontScale))
        CompositionLocalProvider(LocalDensity provides game) { content() }
    }
}
