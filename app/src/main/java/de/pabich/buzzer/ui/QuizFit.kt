package de.pabich.buzzer.ui

import java.util.concurrent.ConcurrentHashMap

/**
 * Intensivtest (Wunsch vom 07.11.2026): merkt sich, ob die zuletzt gezeigten Quizfragen auf diesen Bildschirm
 * passten – die Frage in ihrem Bereich und alle vier Antworten ohne Scrollen. Die App meldet das im Testmodus an
 * den Spielleiter. Schlüssel sind Fragetext bzw. die Antworten in der angezeigten Reihenfolge.
 * Neben der Vorausberechnung zählt, ob ein gezeichneter Antworttext wirklich über sein Feld hinausragt – etwa mit
 * einer Herstellerschrift, die breiter läuft als gemessen (28.12.2026).
 */
object QuizFitMonitor {
    data class Fit(val fits: Boolean, val fontSp: Float)

    private val questions = ConcurrentHashMap<String, Fit>()
    private val answers = ConcurrentHashMap<String, Fit>()
    private val overflowing: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun reportQuestion(text: String, fit: Fit) {
        if (questions.size > 50) questions.clear()
        questions[text] = fit
    }

    fun reportAnswers(list: List<String>, fit: Fit) {
        if (answers.size > 50) {
            answers.clear()
            overflowing.clear()
        }
        answers[key(list)] = fit
    }

    /** Ein gezeichnetes Antwortfeld meldet, ob sein Text über die verfügbare Höhe hinausragt. */
    fun reportAnswerOverflow(list: List<String>, position: Int, overflow: Boolean) {
        val k = "${key(list)}#$position"
        if (overflow) overflowing += k else overflowing -= k
    }

    fun question(text: String): Fit? = questions[text]

    fun answers(list: List<String>): Fit? {
        val fit = answers[key(list)] ?: return null
        val k = key(list)
        return if (list.indices.any { "$k#$it" in overflowing }) fit.copy(fits = false) else fit
    }

    private fun key(list: List<String>) = list.joinToString("\u0001")
}
