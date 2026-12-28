package de.pabich.buzzer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import de.pabich.buzzer.core.Display
import de.pabich.buzzer.core.Message
import de.pabich.buzzer.core.PlayerEngine
import de.pabich.buzzer.core.Question
import de.pabich.buzzer.core.QuestionPacks
import de.pabich.buzzer.core.QuizLevels
import de.pabich.buzzer.core.QuizOutcome
import de.pabich.buzzer.core.PlayerEngine.QuizStage
import org.junit.AfterClass
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.io.File

/**
 * Bildschirmfotos der Quiz-Ansicht der Spieler für viele Gerätegrößen und Schriftgrößen (Wunsch vom 28.12.2026).
 * Gezeigt werden die schwierigsten Fälle aus der Fragendatenbank – längste Frage, längste Antworten, längste
 * Einzelantwort, eine Auflösung – immer mit der längsten Kategorie und der längsten Stufe in der Kopfzeile.
 * Der Test schlägt fehl, wenn Frage oder Antworten nicht ohne Scrollen passen; die Bilder und eine Übersicht
 * liegen danach unter `app/build/reports/paparazzi` bzw. `app/build/reports/darstellung`.
 */
@RunWith(Parameterized::class)
class QuizScreenshotTest(private val device: TestDevice) {

    data class TestDevice(val key: String, val label: String, val config: DeviceConfig) {
        override fun toString() = key
    }

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = device.config, theme = "android:Theme.Material.NoActionBar", showSystemUi = false)

    @Test
    fun hardestQuestions() {
        val failures = mutableListOf<String>()
        for (scene in scenes) {
            paparazzi.snapshot(name = scene.key) {
                BuzzerThemeProvider(Themes.QUIZSHOW) {
                    Box(Modifier.fillMaxSize().background(Themes.QUIZSHOW.ground)) {
                        GameScaled {
                            QuizPlayerContent(
                                view = scene.view,
                                name = "Spieler A",
                                emotes = emptyList(),
                                onEmoteDone = {},
                                chat = emptyList(),
                                soundOn = false,
                                confettiSeq = 0,
                                onTap = { _, _ -> },
                                onChallenge = {},
                            )
                        }
                    }
                }
            }
            val quiz = scene.view.quiz!!
            val question = QuizFitMonitor.question(quiz.text)
            val answers = QuizFitMonitor.answers(quiz.answers)
            val ok = question?.fits == true && answers?.fits == true
            rows += "| ${device.label} | ${scene.label} | ${if (ok) "✓" else "✗"} | " +
                "${question?.let { "%.0f sp".format(it.fontSp) } ?: "–"} | ${answers?.let { "%.0f sp".format(it.fontSp) } ?: "–"} |"
            if (!ok) failures += "${device.label}, ${scene.label}: Frage ${question?.fits}, Antworten ${answers?.fits}"
        }
        assertTrue("Passt nicht ohne Scrollen:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    private class Scene(val key: String, val label: String, val view: PlayerEngine.View)

    companion object {
        private val rows = mutableListOf<String>()

        /** Gerätegrößen in dp (Breite × Höhe) und System-Schriftgrößen, wie sie bei den Mitspielern vorkommen. */
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun devices(): List<TestDevice> = listOf(
            phone("handy_360x740", "Handy 360 × 740 dp", 1080, 2220, Density.XXHIGH, 1.0f),
            phone("handy_360x740_schrift130", "Handy 360 × 740 dp, Schrift 130 %", 1080, 2220, Density.XXHIGH, 1.3f),
            phone("handy_393x851", "Handy 393 × 851 dp", 1080, 2340, Density.create(440), 1.0f),
            phone("handy_412x915_schrift115", "Handy 412 × 915 dp, Schrift 115 %", 1080, 2400, Density.create(420), 1.15f),
            phone("tablet_800x1280", "Tablet 800 × 1280 dp (hoch)", 1600, 2560, Density.XHIGH, 1.0f),
            phone("tablet_1280x800", "Tablet 1280 × 800 dp (quer)", 2560, 1600, Density.XHIGH, 1.0f, ScreenOrientation.LANDSCAPE),
        )

        private fun phone(
            key: String, label: String, widthPx: Int, heightPx: Int, density: Density, fontScale: Float,
            orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
        ) = TestDevice(
            key, label,
            DeviceConfig.PIXEL_5.copy(
                screenWidth = widthPx, screenHeight = heightPx, xdpi = density.dpiValue, ydpi = density.dpiValue,
                density = density, fontScale = fontScale, orientation = orientation,
            ),
        )

        private val questions: List<Question> by lazy {
            val dir = listOf(File("../quiz"), File("quiz")).first { it.isDirectory }
            QuizLevels.update(QuestionPacks.parseLevels(File(dir, "index.json").readText()))
            dir.listFiles { f -> f.name.endsWith(".json") && f.name != "index.json" }!!
                .flatMap { QuestionPacks.parse(it.readText()).questions }
        }

        private val scenes: List<Scene> by lazy {
            val longQ = questions.maxBy { it.text.length }
            val longA = questions.filter { it != longQ }.maxBy { q -> q.answers.sumOf { it.length } }
            val longOne = questions.filter { it != longQ && it != longA }.maxBy { q -> q.answers.maxOf { it.length } }
            // Kopfzeile im ungünstigsten Fall: längste Kategorie mit der längsten Stufe.
            val category = questions.maxBy { it.category.length }.category
            val level = QuizLevels.all.maxBy { it.label.length }
            fun view(q: Question, number: Int, revealed: Boolean): PlayerEngine.View {
                val result = if (!revealed) null else Message.QuizResult(
                    number = number, correctPosition = 0, chosenPosition = 2, outcome = QuizOutcome.WRONG,
                    gained = "", score = "3", explanation = q.explanation, source = q.source, corrected = false,
                    chooserNames = listOf("Spieler B|Spieler C", "", "Spieler A", "Spieler D"),
                )
                val quiz = PlayerEngine.QuizView(
                    number = number, total = 20, category = category, level = level, text = q.text, answers = q.answers,
                    questionAt = 0, answersAt = 0, durationMs = 20_000, deadlineMs = 20_000,
                    stage = if (revealed) QuizStage.REVEALED else QuizStage.ANSWERS,
                    chosen = if (revealed) 2 else -1, chosenElapsedMs = if (revealed) 4_200 else null, result = result,
                )
                return PlayerEngine.View(display = Display.BLACK, place = 0, score = "3", hint = "", quiz = quiz)
            }
            listOf(
                Scene("1_laengste_frage", "längste Frage (${longQ.id})", view(longQ, 12, false)),
                Scene("2_laengste_antworten", "längste Antworten (${longA.id})", view(longA, 13, false)),
                Scene("3_laengste_einzelantwort", "längste Einzelantwort (${longOne.id})", view(longOne, 14, false)),
                Scene("4_aufloesung", "Auflösung mit Erklärung (${longA.id})", view(longA, 13, true)),
            )
        }

        @JvmStatic
        @AfterClass
        fun writeSummary() {
            val out = File("build/reports/darstellung/ergebnis.md")
            out.parentFile.mkdirs()
            out.writeText(
                "## Darstellung der Quizfragen\n\n| Gerät | Fall | passt | Frage | Antworten |\n|---|---|---|---|---|\n" +
                    rows.joinToString("\n") + "\n",
            )
        }
    }
}
