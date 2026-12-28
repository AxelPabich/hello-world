package de.pabich.buzzer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.pabich.buzzer.ChatLine
import de.pabich.buzzer.Diagnostics
import de.pabich.buzzer.FlyingEmote
import de.pabich.buzzer.core.MAX_CHAT_LENGTH
import de.pabich.buzzer.core.PlayerEngine
import de.pabich.buzzer.core.PlayerEngine.QuizStage
import de.pabich.buzzer.core.QuizOutcome
import kotlin.math.ceil

/** Farben der Auflösung (Kontrast für weiße Schrift). */
val QuizGreen = Color(0xFF127A39)
val QuizGreenEdge = Color(0xFF50E682)
val QuizRed = Color(0xFFC62828)
val QuizRedEdge = Color(0xFFFF8A8A)

private enum class FieldState { OPEN, CHOSEN, DIMMED, CORRECT, WRONG }

/**
 * Das gemeinsame Feld: Zeitbalken, Frage und darunter die vier Antworten (2×2) – die Frage steht
 * direkt über den Antworten. [onTap] erhält die Position und die Touch-Zeit (uptime).
 */
@Composable
fun QuizCard(
    quiz: PlayerEngine.QuizView,
    onTap: (Int, Long) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    title: String? = null,
) {
    val theme = LocalBuzzerTheme.current
    val now = frameTime(quiz.number)
    val beforeAnswers = quiz.stage == QuizStage.WAITING || quiz.stage == QuizStage.QUESTION
    val glow = beforeAnswers
    val cardPad = if (compact) 10.dp else 14.dp
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(theme.panel)
            .border(2.dp, if (glow) theme.accent else theme.line, RoundedCornerShape(20.dp))
            .padding(cardPad),
    ) {
        // Die Frage darf den Antwortfeldern nicht den Platz nehmen: bei wenig Höhe wird sie kleiner gesetzt.
        val questionSize = questionFontSize(quiz.text, maxWidth, maxHeight, beforeAnswers, compact)
        val questionFont = questionSize.first
        // Intensivtest: passt die Frage (bei sichtbaren Antworten) in ihren Bereich?
        if (!compact && !beforeAnswers && quiz.text.isNotEmpty()) {
            SideEffect { QuizFitMonitor.reportQuestion(quiz.text, QuizFitMonitor.Fit(questionSize.second, questionFont.value)) }
        }
        Column(
            if (compact || maxHeight == Dp.Infinity) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            // Zeitbalken (nicht nach der Auflösung)
            if (quiz.stage != QuizStage.REVEALED) {
                val end = quiz.answersAt + quiz.deadlineMs
                val remaining = if (now < quiz.answersAt) quiz.durationMs else (end - now).coerceIn(0, quiz.durationMs)
                val running = !beforeAnswers && quiz.stage != QuizStage.CLOSED
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (title != null) Text(title, color = theme.accent2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(if (compact) 8.dp else 10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(theme.line),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((remaining.toFloat() / quiz.durationMs).coerceIn(0f, 1f))
                                .background(if (running) theme.accent2 else theme.line),
                        )
                    }
                    Text(
                        seconds(remaining),
                        color = if (running) theme.accent2 else theme.muted,
                        fontFamily = theme.display,
                        fontSize = if (compact) 15.sp else 18.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(58.dp),
                    )
                }
            }
            Text(
                // Vor dem gemeinsamen Zeitpunkt bleibt die Frage verdeckt – sie erscheint überall gleichzeitig.
                if (quiz.stage == QuizStage.WAITING) "" else quiz.text,
                color = theme.text,
                fontSize = questionFont,
                fontWeight = FontWeight.Bold,
                lineHeight = (questionFont.value * 1.25f).sp,
            )
            Box(if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f)) {
                AnswerGrid(quiz, onTap, compact, (if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).alpha(if (beforeAnswers) 0f else 1f))
                if (beforeAnswers) {
                    val left = ceil((quiz.answersAt - now).coerceAtLeast(0) / 1000.0).toInt().coerceAtLeast(1)
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = if (compact) 120.dp else 200.dp).align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.size(if (compact) 72.dp else 116.dp).border(8.dp, theme.accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("$left", color = theme.accent, fontFamily = theme.display, fontSize = if (compact) 36.sp else 60.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Antworten kommen gleich", color = theme.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Schriftgröße der Frage: wie gewohnt, aber höchstens etwa ein Drittel der Kartenhöhe (vor dem Einblenden der
 * Antworten gut die Hälfte) – der Rest gehört den vier Antwortfeldern.
 */
@Composable
private fun questionFontSize(text: String, width: Dp, height: Dp, beforeAnswers: Boolean, compact: Boolean): Pair<TextUnit, Boolean> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = LocalTextStyle.current
    return remember(text, width, height, beforeAnswers, compact, density, baseStyle) {
        val normal = if (compact) 18.sp else if (beforeAnswers) 26.sp else 23.sp
        if (compact || height == Dp.Infinity || width == Dp.Infinity || text.isEmpty()) return@remember normal to true
        val limit = height * (if (beforeAnswers) 0.55f else 0.3f)
        val smaller = listOf(21, 19, 18, 17, 16, 15, 14).map { it.sp }.filter { it.value < normal.value }
        val fixed = with(density) { listOf(14, 13, 12).map { it.dp.toSp() } }
        val sizes = listOf(normal) + smaller + fixed
        sizes.firstOrNull { size ->
            with(density) {
                measurer.measure(
                    text,
                    style = baseStyle.merge(TextStyle(fontSize = size, lineHeight = (size.value * 1.25f).sp, fontWeight = FontWeight.Bold)),
                    constraints = Constraints(maxWidth = width.roundToPx()),
                ).size.height.toDp() <= limit
            }
        }?.let { it to true } ?: (sizes.last() to false)
    }
}

@Composable
private fun AnswerGrid(quiz: PlayerEngine.QuizView, onTap: (Int, Long) -> Unit, compact: Boolean, modifier: Modifier) {
    val result = quiz.result
    fun state(pos: Int): FieldState = when {
        result != null && result.outcome != QuizOutcome.ANNULLED && pos == result.correctPosition -> FieldState.CORRECT
        result != null && result.outcome != QuizOutcome.ANNULLED && pos == result.chosenPosition -> FieldState.WRONG
        result != null -> if (pos == result.chosenPosition) FieldState.CHOSEN else FieldState.DIMMED
        quiz.chosen == pos -> FieldState.CHOSEN
        quiz.chosen >= 0 || quiz.stage == QuizStage.CLOSED -> FieldState.DIMMED
        else -> FieldState.OPEN
    }
    val enabled = quiz.stage == QuizStage.ANSWERS && quiz.chosen < 0
    val gap = if (compact) 8.dp else 10.dp
    BoxWithConstraints(modifier) {
        // Alle vier Antworten müssen immer vollständig sichtbar sein (höchste Priorität, Punkt 111): Die Felder
        // teilen sich die verfügbare Höhe; passt eine Antwort nicht, wird die Schrift kleiner und das Feld
        // schlanker – gescrollt wird nur im äußersten Notfall.
        val fit = answerFit(quiz.answers, maxWidth, maxHeight, compact, gap)
        // Intensivtest: sind alle vier Antworten ohne Scrollen sichtbar?
        if (!compact && quiz.answers.isNotEmpty() && quiz.stage != QuizStage.WAITING && quiz.stage != QuizStage.QUESTION) {
            SideEffect { QuizFitMonitor.reportAnswers(quiz.answers, QuizFitMonitor.Fit(!fit.overflows, fit.fontSize.value)) }
        }
        val scroll = rememberScrollState()
        Column(
            Modifier.fillMaxWidth().then(if (fit.overflows) Modifier.verticalScroll(scroll) else Modifier),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            // Vier Felder untereinander über die ganze Breite – so lassen sich lange Antworten gut lesen.
            for (pos in 0 until 4) {
                val text = quiz.answers.getOrNull(pos) ?: continue
                val st = state(pos)
                AnswerField(
                    letter = 'A' + pos,
                    text = text,
                    state = st,
                    thumb = st == FieldState.CORRECT && result?.chosenPosition == pos,
                    chosenInfo = when {
                        fit.tight -> null
                        // Nach der Auflösung mit „Antworten zeigen“: wer diese Antwort gewählt hat.
                        result != null -> result.chooserNames.getOrNull(pos)?.takeIf { it.isNotEmpty() }?.replace("|", ", ")
                        st == FieldState.CHOSEN -> quiz.chosenElapsedMs?.let { "DEINE WAHL · ${seconds(it)}" }
                        else -> null
                    },
                    enabled = enabled,
                    compact = compact,
                    tight = fit.tight,
                    fontSize = fit.fontSize,
                    onTap = { time -> onTap(pos, time) },
                    onOverflow = { QuizFitMonitor.reportAnswerOverflow(quiz.answers, pos, it) },
                    modifier = Modifier.fillMaxWidth().height(fit.rowHeight),
                )
            }
        }
    }
}

private class AnswerFit(val fontSize: TextUnit, val rowHeight: Dp, val overflows: Boolean, val tight: Boolean)

/** Innenabstand eines Antwortfelds (schlank: wenn es eng wird). */
private fun fieldPadding(compact: Boolean, tight: Boolean = false) = when {
    tight -> 7.dp
    compact -> 8.dp
    else -> 12.dp
}

/** Buchstabenkreis A–D. */
private fun letterSize(compact: Boolean, tight: Boolean) = if (compact || tight) 22.dp else 30.dp

/** Rechts frei für den Daumen nach der Auflösung. */
private fun thumbReserve(compact: Boolean, tight: Boolean) = when {
    compact -> 0.dp
    tight -> 26.dp
    else -> 36.dp
}

private fun answerLineHeight(fontSize: TextUnit) = (fontSize.value * 1.25f).sp

/**
 * Wählt Schrift und Feldhöhe so, dass alle vier Antworten vollständig in die verfügbare Höhe passen:
 * erst die normale Darstellung mit Schriftgrößen von 20 bis 12 sp (folgt der System-Schriftgröße), dann
 * schlanke Felder, zuletzt feste Größen bis 8 dp, die auch eine große System-Schrift nicht mehr vergrößert.
 * Nur wenn selbst das nicht reicht, werden die Felder höher und der Bereich scrollt.
 */
@Composable
private fun answerFit(answers: List<String>, width: Dp, height: Dp, compact: Boolean, gap: Dp): AnswerFit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Gemessen wird mit genau dem Stil, mit dem die Felder zeichnen (Schrift und Zeichenabstand des Themes).
    val baseStyle = LocalTextStyle.current
    // Die Karte wird jedes Bild neu gezeichnet – gemessen wird nur, wenn sich Antworten oder Platz ändern.
    return remember(answers, width, height, compact, density, baseStyle) {
        fun textWidth(tight: Boolean): Dp {
            val pad = fieldPadding(compact, tight)
            // Rahmen (bis 3 dp je Seite), Buchstabenkreis mit 10 dp Abstand, rechts der Daumen.
            return (width - pad * 2 - 6.dp - letterSize(compact, tight) - 10.dp - thumbReserve(compact, tight)).coerceAtLeast(40.dp)
        }
        // Zeile „DEINE WAHL · 12,3 s“ unter der gewählten Antwort (nur in der normalen Darstellung).
        val infoHeight = with(density) {
            measurer.measure("DEINE WAHL · 88,8 s", style = baseStyle.merge(TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp))).size.height.toDp()
        }
        fun need(size: TextUnit, tight: Boolean): Dp = with(density) {
            val widthPx = textWidth(tight).roundToPx()
            val tallest = answers.maxOfOrNull { text ->
                measurer.measure(
                    text,
                    style = baseStyle.merge(TextStyle(fontSize = size, lineHeight = answerLineHeight(size), fontWeight = FontWeight.Bold)),
                    constraints = Constraints(maxWidth = widthPx),
                ).size.height
            } ?: 0
            val extra = if (compact || tight) 0.dp else infoHeight
            tallest.toDp() + fieldPadding(compact, tight) * 2 + 6.dp + extra
        }
        val scaled = (if (compact) listOf(15, 14, 13, 12) else listOf(20, 18, 16, 15, 14, 13, 12)).map { it.sp }
        // Feste Größen (dp) – unabhängig von der Schriftgröße in den Android-Einstellungen.
        val fixed = with(density) { listOf(12, 11, 10, 9, 8).map { it.dp.toSp() } }
        if (height == Dp.Infinity) {
            val base = if (compact) 46.dp else 72.dp
            val font = scaled.firstOrNull { need(it, false) <= base } ?: scaled.last()
            return@remember AnswerFit(font, maxOf(base, need(font, false)), overflows = false, tight = false)
        }
        val row = ((height - gap * 3) / 4).coerceAtLeast(1.dp)
        scaled.firstOrNull { need(it, false) <= row }?.let { return@remember AnswerFit(it, row, overflows = false, tight = false) }
        (scaled + fixed).firstOrNull { need(it, true) <= row }?.let { return@remember AnswerFit(it, row, overflows = false, tight = true) }
        // Äußerster Notfall (winziges Fenster): kleinste Schrift, Felder so hoch wie nötig, Bereich scrollt.
        val font = fixed.last()
        val needed = need(font, true)
        AnswerFit(font, needed, overflows = needed * 4 + gap * 3 > height, tight = true)
    }
}

@Composable
private fun AnswerField(
    letter: Char,
    text: String,
    state: FieldState,
    thumb: Boolean,
    chosenInfo: String?,
    enabled: Boolean,
    compact: Boolean,
    tight: Boolean,
    fontSize: TextUnit,
    onTap: (Long) -> Unit,
    onOverflow: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val theme = LocalBuzzerTheme.current
    val shape = RoundedCornerShape(if (compact || tight) 12.dp else 16.dp)
    val (bg, edge, fg) = when (state) {
        FieldState.OPEN -> Triple(theme.ground, theme.accent2, theme.text)
        FieldState.CHOSEN -> Triple(theme.accent, Color(0xFFFFE08A), Color(0xFF1A1300))
        FieldState.DIMMED -> Triple(theme.ground, theme.line, theme.muted)
        FieldState.CORRECT -> Triple(QuizGreen, QuizGreenEdge, Color.White)
        FieldState.WRONG -> Triple(QuizRed, QuizRedEdge, Color.White)
    }
    val currentOnTap by rememberUpdatedState(onTap)
    Box(
        modifier
            .clip(shape)
            .background(bg)
            .border(if (state == FieldState.CORRECT || state == FieldState.WRONG) 3.dp else 2.dp, edge, shape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                // Eine Antwort zählt erst beim Loslassen und nur als echter Tipp: Wer den Finger zieht, das Feld
                // verlässt oder einen zweiten Finger dazunimmt, wählt nichts – die App wartet, bis losgelassen wird.
                // Gemessen wird trotzdem der Zeitpunkt der Berührung, nicht der Verarbeitung.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var valid = true
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1) valid = false
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val p = change.position
                        if ((p - down.position).getDistance() > viewConfiguration.touchSlop ||
                            p.x < 0f || p.y < 0f || p.x > size.width || p.y > size.height
                        ) valid = false
                        if (!change.pressed) {
                            if (valid) currentOnTap(down.uptimeMillis)
                            break
                        }
                    }
                }
            }
            .drawWithContent {
                drawContent()
                if (state == FieldState.WRONG) {
                    val inset = size.minDimension * 0.14f
                    val stroke = size.minDimension * 0.07f
                    val c = Color.White.copy(alpha = 0.92f)
                    drawLine(c, Offset(inset, inset), Offset(size.width - inset, size.height - inset), stroke, StrokeCap.Round)
                    drawLine(c, Offset(size.width - inset, inset), Offset(inset, size.height - inset), stroke, StrokeCap.Round)
                }
            }
            .padding(fieldPadding(compact, tight)),
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(letterSize(compact, tight))
                    .background(
                        when (state) {
                            FieldState.OPEN -> theme.accent
                            FieldState.CHOSEN -> Color(0xFF1A1300)
                            FieldState.DIMMED -> theme.line
                            else -> Color.White
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter.toString(),
                    color = when (state) {
                        FieldState.OPEN -> theme.ground
                        FieldState.CHOSEN -> theme.accent
                        FieldState.DIMMED -> theme.muted
                        FieldState.CORRECT -> QuizGreen
                        FieldState.WRONG -> QuizRed
                    },
                    fontFamily = theme.display,
                    fontSize = with(LocalDensity.current) { (if (compact || tight) 12.dp else 16.dp).toSp() },
                )
            }
            Column(Modifier.weight(1f).padding(end = thumbReserve(compact, tight))) {
            Text(
                text,
                color = fg,
                fontSize = fontSize,
                fontWeight = if (state == FieldState.OPEN || state == FieldState.DIMMED) FontWeight.SemiBold else FontWeight.Bold,
                lineHeight = answerLineHeight(fontSize),
                textDecoration = if (state == FieldState.WRONG) TextDecoration.LineThrough else null,
                onTextLayout = { onOverflow(it.didOverflowHeight) },
            )
            if (chosenInfo != null && !compact) {
                Text(
                    chosenInfo, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            }
        }
        if (thumb) {
            Text("👍", fontSize = with(LocalDensity.current) { (if (compact || tight) 20.dp else 28.dp).toSp() }, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** Ergebnis-Banner über dem Feld nach der Auflösung. */
@Composable
fun QuizResultBanner(result: de.pabich.buzzer.core.Message.QuizResult, soundOn: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    val (bg, text, sound) = when (result.outcome) {
        QuizOutcome.RIGHT -> Triple(QuizGreen, "Richtig!" + if (result.gained.isNotEmpty()) " ${result.gained}" else "", "Tusch")
        QuizOutcome.WRONG -> Triple(Color(0xFF8E1B1B), "Leider falsch", "Wah-wah-waaah")
        QuizOutcome.NONE -> Triple(Color(0xFF2C3150), "Zeit abgelaufen", "Wah-wah-waaah")
        QuizOutcome.ANNULLED -> Triple(theme.line, "Frage annulliert", "")
    }
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.uppercase(), color = Color.White, fontFamily = theme.display, fontSize = 22.sp, modifier = Modifier.weight(1f))
        if (soundOn && sound.isNotEmpty() && !result.corrected) Text("♪ $sound", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        if (result.corrected) Text("korrigiert", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** Erklärung, Quelle und Challenge unter der Auflösung. */
@Composable
fun QuizExplanation(
    explanation: String,
    source: String,
    challenged: Boolean,
    onChallenge: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val theme = LocalBuzzerTheme.current
    val uri = LocalUriHandler.current
    var asking by remember { mutableStateOf(false) }
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(theme.panel).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (explanation.isNotEmpty()) Text(explanation, color = theme.text, fontSize = 14.sp, lineHeight = 19.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (source.isNotEmpty()) {
                TextButton(onClick = {
                    runCatching { uri.openUri(source) }.onFailure { Diagnostics.log("Quelle nicht zu öffnen: ${it.message}") }
                }) { Text("Quelle ansehen", color = theme.accent2, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.weight(1f))
            if (onChallenge != null) {
                if (challenged) {
                    Text("Challenge gesendet", color = theme.muted, fontSize = 13.sp)
                } else {
                    Box(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(2.dp, theme.accent, RoundedCornerShape(22.dp))
                            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); asking = true } }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("CHALLENGE", color = theme.accent, fontFamily = theme.display, fontSize = 16.sp) }
                }
            }
        }
    }
    if (asking && onChallenge != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Frage anfechten") },
            text = {
                Column {
                    Text("Der Spielleiter sieht deine Challenge und entscheidet. Begründung (optional):", fontSize = 14.sp)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(MAX_CHAT_LENGTH) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { onChallenge(reason); asking = false }) { Text("Anfechten") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Abbrechen") } },
        )
    }
}

/**
 * Eigene Bahn für Emoticons, solange die Antwortzeit läuft: Sie fliegen von rechts nach links
 * oberhalb des Fragenfelds und verdecken nie die Antworten.
 */
@Composable
fun EmoteLane(emotes: List<FlyingEmote>, onDone: (Long) -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    BoxWithConstraints(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF10163A)),
    ) {
        val width = constraints.maxWidth.toFloat()
        if (emotes.isEmpty()) {
            Text(
                "Emoticons fliegen hier, solange die Zeit läuft",
                color = theme.line,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
            )
        }
        for (emote in emotes) {
            key(emote.id) {
                val progress = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    progress.animateTo(1f, tween(durationMillis = 2_800, easing = LinearEasing))
                    onDone(emote.id)
                }
                Row(
                    Modifier
                        .align(Alignment.CenterStart)
                        .graphicsLayer {
                            val p = progress.value
                            translationX = (width - 110.dp.toPx()) * (1f - p) + ((emote.id % 3).toInt() * 10).dp.toPx() * (1f - p)
                            alpha = if (p < 0.8f) 1f else 1f - (p - 0.8f) / 0.2f
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(emote.emoji, fontSize = 30.sp)
                    Text(
                        emote.from,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .widthIn(max = 70.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/** Drei pulsierende Punkte: ein Teilnehmer tippt gerade eine Nachricht. */
@Composable
fun TypingDots(modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    val transition = rememberInfiniteTransition(label = "tippt")
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(theme.accent2).padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (i in 0 until 3) {
            val a by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(600, delayMillis = i * 200, easing = LinearEasing), RepeatMode.Reverse),
                label = "punkt$i",
            )
            Box(Modifier.size(5.dp).alpha(a).background(theme.ground, CircleShape))
        }
    }
}

/** Kopfzeile über dem Fragenfeld: „FRAGE 4 / 12“ und Kategorie · Stufe. */
@Composable
fun QuizHeader(number: Int, total: Int, category: String, level: String, modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    // „FRAGE n / m“ zuerst und ohne Umbruch: Bekam das Kategorie-Kästchen zuerst die Breite, blieb bei langen
    // Kategorien („Nepper, Schlepper, Bauernfänger · Ingomania“) kaum Platz und der Text stand senkrecht (24.12.2026).
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("FRAGE $number / $total", color = theme.accent, fontFamily = theme.display, fontSize = 20.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(
                "${category.uppercase()} · ${level.uppercase()}",
                color = theme.accent2,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .border(1.dp, theme.accent2, RoundedCornerShape(if (category.length > 20) 10.dp else 50.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

/** Fußzeile mit Name, Punkten und Platz. */
@Composable
fun ScoreStrip(name: String, view: PlayerEngine.View, modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    val rank = view.board.firstOrNull { it.isSelf }?.rank
    Row(
        modifier.fillMaxWidth().background(theme.panel).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = theme.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val places = rank?.let { " · Platz $it" } ?: ""
        val score = if (view.score.endsWith(" s")) view.score else "${view.score} " + if (view.score == "1") "Punkt" else "Punkte"
        Text("$score$places", color = theme.muted, fontSize = 15.sp)
    }
}

/** Spieler-Ansicht im Quiz (auch ohne laufende Frage). */
@Composable
fun QuizPlayerContent(
    view: PlayerEngine.View,
    name: String,
    emotes: List<FlyingEmote>,
    onEmoteDone: (Long) -> Unit,
    chat: List<ChatLine>,
    soundOn: Boolean,
    confettiSeq: Int,
    onTap: (Int, Long) -> Unit,
    onChallenge: (String) -> Unit,
    onDismissFinal: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val theme = LocalBuzzerTheme.current
    val quiz = view.quiz
    // Während der Runde bleibt der Chat stumm: neue Nachrichten erscheinen erst nach der eigenen Antwort.
    val holdChat = quiz != null && quiz.result == null && quiz.chosen < 0 && quiz.stage != QuizStage.CLOSED
    var heldAt by remember { mutableStateOf(chat.size) }
    LaunchedEffect(holdChat, quiz?.number) { if (holdChat) heldAt = chat.size }
    val shownChat = if (holdChat) chat.take(heldAt.coerceAtMost(chat.size)) else chat
    BoxWithConstraints(modifier.background(theme.ground)) {
        // Die Antworten haben Vorrang: Während der Frage zeigt nur ein großer Bildschirm (Tablet) den Chat,
        // auf Handys bleibt er dem Menü vorbehalten.
        val roomForChat = maxHeight >= 900.dp
        // Erklärung und Chat nach der Auflösung bekommen höchstens ein knappes Drittel der Höhe und scrollen
        // selbst – die vier Antwortfelder bleiben vollständig sichtbar.
        val belowCardMax = maxHeight * 0.28f
        Column(Modifier.fillMaxSize()) {
            if (quiz == null) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                ) {
                    BigTitle("Quiz", size = 56.sp)
                    Text(view.hint, color = theme.text, fontSize = 18.sp, textAlign = TextAlign.Center)
                    if (view.showBoard && view.board.isNotEmpty() && view.board.any { it.score > 0 }) {
                        Scoreboard(
                            entries = view.board,
                            maxScore = view.boardMaxScore,
                            color = theme.text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(theme.panel)
                                .padding(14.dp),
                        )
                    }
                    if (view.showBoard && chat.isNotEmpty()) ChatPanel(chat, theme.text, Modifier.fillMaxWidth())
                }
            } else {
                QuizHeader(quiz.number, quiz.total, quiz.category, quiz.level.label, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp))
                if (quiz.timerRunning) {
                    EmoteLane(emotes, onEmoteDone, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp))
                }
                val result = quiz.result
                if (result != null) {
                    QuizResultBanner(result, soundOn, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp))
                }
                QuizCard(
                    quiz = quiz,
                    onTap = onTap,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(start = 16.dp, end = 16.dp, top = 10.dp),
                )
                if (quiz.stage == QuizStage.ANSWERS && quiz.chosen >= 0 || quiz.stage == QuizStage.CLOSED) {
                    Text(
                        if (quiz.chosen >= 0) "Antwort gesperrt – warte auf die anderen" else "Zeit abgelaufen – gleich kommt die Auflösung",
                        color = theme.muted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                if (result == null && roomForChat && shownChat.isNotEmpty()) {
                    ChatPanel(shownChat, theme.muted, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), maxLines = 2)
                }
                if (result != null) {
                    Column(Modifier.fillMaxWidth().heightIn(max = belowCardMax).verticalScroll(rememberScrollState())) {
                        QuizExplanation(
                            explanation = result.explanation,
                            source = result.source,
                            challenged = quiz.challenged,
                            onChallenge = onChallenge,
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
                        )
                        if (shownChat.isNotEmpty()) ChatPanel(shownChat, theme.text, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), maxLines = 3)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            ScoreStrip(name, view)
        }
        Confetti(confettiSeq)
        if (view.finalResult) FinalResult(view, onDismissFinal)
    }
}

/** Endergebnis nach Spielende oder Abbruch; ein Klick führt zurück zur Wartesicht „Quiz einrichten“. */
@Composable
private fun FinalResult(view: PlayerEngine.View, onBack: () -> Unit) {
    val theme = LocalBuzzerTheme.current
    Column(
        Modifier.fillMaxSize().background(theme.ground).padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BigTitle(if (view.finalAborted) "Quiz abgebrochen" else "Quiz beendet", size = 38.sp)
        Text(
            if (view.finalAborted) "Der Spielleiter hat das Quiz abgebrochen. So stand es zuletzt:" else "Das Endergebnis:",
            color = theme.muted, fontSize = 16.sp, textAlign = TextAlign.Center,
        )
        if (view.board.isNotEmpty()) {
            Scoreboard(
                entries = view.board,
                maxScore = view.boardMaxScore,
                color = theme.text,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).clip(RoundedCornerShape(16.dp)).background(theme.panel).padding(14.dp),
            )
        }
        Text("Dein Ergebnis: ${view.score}", color = theme.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        androidx.compose.material3.Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("Weiter zum nächsten Quiz", fontSize = 18.sp)
        }
    }
}

/** Laufband am unteren Rand, solange der Spielleiter die Auflösung prüft. */
@Composable
fun ReviewTicker(modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    val transition = rememberInfiniteTransition(label = "laufband")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart),
        label = "laufband-position",
    )
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(theme.accent)
            .clip(RoundedCornerShape(0.dp)),
    ) {
        val width = constraints.maxWidth.toFloat()
        Text(
            "BITTE WARTE KURZ – DIE ANTWORTEN WERDEN ÜBERPRÜFT   ✦   BITTE WARTE KURZ – DIE ANTWORTEN WERDEN ÜBERPRÜFT",
            color = theme.ground,
            fontFamily = theme.display,
            fontSize = 20.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .wrapContentWidth(unbounded = true, align = Alignment.Start)
                .graphicsLayer { translationX = width - p * (width + size.width) },
        )
    }
}

/** „Bereit?“-Abfrage des Spielleiters beim Spieler. */
@Composable
fun ReadyDialog(
    text: String = "Der Spielleiter möchte gleich starten.",
    onCancel: (() -> Unit)? = null,
    /** Spieler: Die letzte Frage lässt sich noch anfechten (`null` = nicht möglich). */
    onChallenge: ((String) -> Unit)? = null,
    onReady: () -> Unit,
) {
    val theme = LocalBuzzerTheme.current
    var asking by remember { mutableStateOf(false) }
    if (asking && onChallenge != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Letzte Frage anfechten") },
            text = {
                Column {
                    Text("Der Spielleiter sieht deine Challenge und entscheidet, bevor es weitergeht. Begründung (optional):", fontSize = 14.sp)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(MAX_CHAT_LENGTH) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { onChallenge(reason); asking = false }) { Text("Anfechten") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Abbrechen") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("BEREIT?", fontFamily = theme.display, fontSize = 32.sp) },
        text = { Text(text, fontSize = 16.sp) },
        dismissButton = when {
            onCancel != null -> { { androidx.compose.material3.TextButton(onClick = onCancel) { Text("Abfrage abbrechen") } } }
            onChallenge != null -> { { TextButton(onClick = { asking = true }) { Text("Letzte Frage anfechten") } } }
            else -> null
        },
        confirmButton = {
            Box(
                Modifier
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.accent)
                    .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); onReady() } }
                    .padding(horizontal = 28.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("BEREIT!", color = theme.ground, fontFamily = theme.display, fontSize = 22.sp) }
        },
    )
}

/** Stand der „Bereit?“-Abfrage beim Spielleiter; sind alle bereit: „GO!“. */
@Composable
fun ReadyPanel(state: de.pabich.buzzer.core.MasterEngine.ReadyState, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalBuzzerTheme.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (state.allReady) QuizGreen else theme.panel)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.allReady) {
            Text("GO!", color = Color.White, fontFamily = theme.display, fontSize = 30.sp, modifier = Modifier.weight(1f))
            Text("Alle bereit", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        } else {
            Column(Modifier.weight(1f)) {
                Text("BEREIT: ${state.readyNames.size} / ${state.readyNames.size + state.waitingNames.size}", color = theme.accent, fontFamily = theme.display, fontSize = 18.sp)
                Text("Warte auf: ${state.waitingNames.joinToString()}", color = theme.muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onCancel) { Text("Abbrechen", color = theme.muted) }
        }
    }
}

/** „Get Ready“: fragt bei allen Spielern „Bereit?“ ab. Starten geht trotzdem jederzeit. */
@Composable
fun GetReadyButton(vm: de.pabich.buzzer.BuzzerViewModel, snapshot: de.pabich.buzzer.core.MasterEngine.Snapshot, modifier: Modifier = Modifier) {
    // Läuft die Abfrage schon, zeigt der Knopf nur den Stand – abbrechen geht über das Bereit-Feld oben.
    val ready = snapshot.ready
    GhostButton(
        when {
            ready == null -> "Get Ready"
            ready.allReady -> "GO!"
            else -> "Bereit: ${ready.readyNames.size} / ${ready.readyNames.size + ready.waitingNames.size} …"
        },
        { vm.askReady() },
        modifier,
        enabled = ready == null && !snapshot.paused && snapshot.players.any { it.connected && it.id != de.pabich.buzzer.BuzzerViewModel.LOCAL_PLAYER_ID },
    )
}
