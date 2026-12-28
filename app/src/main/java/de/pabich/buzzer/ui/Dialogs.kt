package de.pabich.buzzer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.pabich.buzzer.ChatLine
import de.pabich.buzzer.ConfigStore
import de.pabich.buzzer.ReceivedProfile
import de.pabich.buzzer.core.ALL_ADDRESS
import de.pabich.buzzer.core.ConfigFormat
import de.pabich.buzzer.core.MAX_CHAT_LENGTH
import de.pabich.buzzer.core.StoredProfile
import de.pabich.buzzer.describeProfile

@Composable
fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

/** „Gruppe verlassen/schließen“ mit der Möglichkeit, alle Diagnosedaten zu löschen. */
@Composable
fun LeaveDialog(title: String, text: String?, confirm: String, onConfirm: (deleteDiagnostics: Boolean) -> Unit, onDismiss: () -> Unit) {
    var delete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                text?.let { Text(it) }
                Spacer(Modifier.padding(4.dp))
                CheckRow("Diagnosedaten löschen", delete) { delete = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(delete) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Kurznachricht an einen Teilnehmer oder an alle. [recipients]: Adresse zu Name. */
@Composable
fun ChatDialog(
    recipients: List<Pair<String, String>>,
    onSend: (to: String, toName: String, text: String) -> Unit,
    onDismiss: () -> Unit,
    onTyping: () -> Unit = {},
    /** Bisheriger Verlauf (der Spielleiter liest ihn jederzeit); leer = nur Eingabe. */
    history: List<ChatLine> = emptyList(),
    /** Senden ist nur in den Pausen möglich; Lesen immer. */
    canSend: Boolean = true,
) {
    var to by remember { mutableStateOf(ALL_ADDRESS) }
    var text by remember { mutableStateOf("") }
    val all = listOf(ALL_ADDRESS to "Alle") + recipients
    fun send() {
        if (!canSend || text.isBlank()) return
        onSend(to, all.firstOrNull { it.first == to }?.second ?: "Alle", text.trim())
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kurznachricht") },
        text = {
            Column {
                if (history.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState(), reverseScrolling = true)) {
                        for (line in history) {
                            Text(
                                line.label,
                                fontSize = 14.sp,
                                color = if (line.outgoing || line.system) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurface,
                                fontStyle = if (line.system) androidx.compose.ui.text.font.FontStyle.Italic else null,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (!canSend) {
                    Text("Senden ist nur in den Pausen möglich.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                }
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    for ((address, name) in all) {
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = to == address, onClick = { to = address }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = to == address, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(name)
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        // Manche Tastaturen fügen bei Enter einen Zeilenumbruch ein statt der Senden-Aktion.
                        if ('\n' in it) {
                            text = it.replace("\n", " ").take(MAX_CHAT_LENGTH)
                            send()
                        } else {
                            text = it.take(MAX_CHAT_LENGTH)
                            if (text.isNotEmpty()) onTyping()
                        }
                    },
                    label = { Text("Nachricht (${text.length}/$MAX_CHAT_LENGTH)") },
                    // Enter (Bildschirm- oder Hardware-Tastatur) schickt die Nachricht direkt ab.
                    maxLines = 4,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .onPreviewKeyEvent { e ->
                            val enter = e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter
                            if (enter && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                                send()
                                true
                            } else {
                                enter
                            }
                        },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSend && text.isNotBlank(),
                onClick = { send() },
            ) { Text("Senden") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (history.isNotEmpty() || !canSend) "Schließen" else "Abbrechen") } },
    )
}

/** Vom Spielleiter gesendetes Profil ansehen und unter wählbarem Namen speichern. */
@Composable
fun ReceivedProfileDialog(profile: ReceivedProfile, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(profile.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil „${profile.name}“ erhalten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((label, value) in describeProfile(profile.values)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Speichern als") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Verwerfen") } },
    )
}

/** Auswahl, was in die .buzzconf-Datei soll. */
@Composable
fun ExportDialog(profiles: List<StoredProfile>, onExport: (ConfigFormat.Parts) -> Unit, onDismiss: () -> Unit) {
    var nameAndSettings by remember { mutableStateOf(true) }
    var withProfiles by remember { mutableStateOf(true) }
    val selected = remember { mutableStateMapOf<String, Boolean>().apply { profiles.forEach { put(it.name, true) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einstellungen exportieren") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CheckRow("Name und lokale Einstellungen", nameAndSettings) { nameAndSettings = it }
                CheckRow("Profile", withProfiles, enabled = profiles.isNotEmpty()) { withProfiles = it }
                if (withProfiles) {
                    for (p in profiles) {
                        Row(Modifier.padding(start = 24.dp)) {
                            CheckRow(p.name, selected[p.name] == true) { selected[p.name] = it }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val names = if (withProfiles) selected.filterValues { it }.keys.toSet() else emptySet()
                onExport(ConfigFormat.Parts(name = nameAndSettings, settings = nameAndSettings, profileNames = names))
            }) { Text("Datei wählen …") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Zeigt den Inhalt einer .buzzconf-Datei; übernommen wird nur, was angekreuzt ist. */
@Composable
fun ImportDialog(
    content: ConfigFormat.Content,
    profileExists: (String) -> Boolean,
    onImport: (name: Boolean, settings: Boolean, choices: List<ConfigStore.ProfileChoice>) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(content.playerName != null) }
    var settings by remember { mutableStateOf(content.settings != null) }
    val importFlags = remember { mutableStateMapOf<String, Boolean>().apply { content.profiles.forEach { put(it.name, true) } } }
    val replaceFlags = remember { mutableStateMapOf<String, Boolean>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Einstellungen importieren") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Dateiformat Version ${content.version}", style = MaterialTheme.typography.bodySmall)
                content.playerName?.let { CheckRow("Name: $it", name) { v -> name = v } }
                if (content.settings != null) CheckRow("Lokale Einstellungen", settings) { settings = it }
                if (content.profiles.isNotEmpty()) {
                    Text("Profile", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                }
                for (p in content.profiles) {
                    CheckRow(p.name, importFlags[p.name] == true) { importFlags[p.name] = it }
                    if (profileExists(p.name) && importFlags[p.name] == true) {
                        Row(Modifier.padding(start = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (replaceFlags[p.name] == true) "Vorhandenes ersetzen" else "Als Kopie ablegen",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Switch(checked = replaceFlags[p.name] == true, onCheckedChange = { replaceFlags[p.name] = it })
                        }
                    }
                }
                if (content.playerName == null && content.settings == null && content.profiles.isEmpty()) {
                    Text("Die Datei enthält nichts, was importiert werden kann.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onImport(
                    name,
                    settings,
                    content.profiles.map {
                        ConfigStore.ProfileChoice(it, importFlags[it.name] == true, replaceFlags[it.name] == true)
                    },
                )
            }) { Text("Importieren") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Eine neuere Version liegt bereit: jetzt installieren oder später. */
@Composable
fun UpdateDialog(vm: de.pabich.buzzer.BuzzerViewModel) {
    val update = vm.receivedUpdate ?: return
    if (!vm.showUpdateDialog) return
    // Beim Spielleiter erst in der Pause anbieten, nicht mitten in der Runde.
    if (vm.isMaster && !vm.masterIdle) return
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Neue Version: Build ${update.build}") },
        text = {
            Text(
                "Erhalten von ${update.from}. Die Installation ersetzt deine App (Build ${de.pabich.buzzer.AppUpdate.ownBuild}); " +
                    "Name, Profile und Statistik bleiben erhalten. Ein laufendes Spiel wird dabei verlassen – danach einfach neu beitreten.",
            )
        },
        confirmButton = { TextButton(onClick = { vm.installUpdate(context) }) { Text("Installieren") } },
        dismissButton = { TextButton(onClick = { vm.postponeUpdate() }) { Text("Später (bleibt bereit)") } },
    )
}

/**
 * Spielregeln der Runde. Mit Kennung ([Message.Rules.confirmId] ≠ 0) beginnt das Spiel erst, wenn alle
 * mit OK bestätigt haben: groß und gut lesbar, nicht wegtippbar. Sonst reine Information.
 */
@Composable
fun RulesDialog(rules: de.pabich.buzzer.core.Message.Rules, onConfirm: (() -> Unit)?, onDismiss: () -> Unit) {
    val confirming = rules.confirmId != 0
    AlertDialog(
        onDismissRequest = { if (!confirming) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = !confirming, dismissOnClickOutside = !confirming),
        title = { Text(rules.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                for ((label, value) in rules.lines) {
                    Text(label.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(value, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.padding(5.dp))
                }
            }
        },
        confirmButton = {
            if (confirming) {
                Button(onClick = { onConfirm?.invoke() }) { Text("OK – ich bin bereit", style = MaterialTheme.typography.titleMedium) }
            } else {
                TextButton(onClick = onDismiss) { Text("Alles klar!") }
            }
        },
    )
}

/** Spielleiter: Stand der Regel-Bestätigung – wer hat, wer fehlt; er bestätigt selbst oder beginnt trotzdem. */
@Composable
fun MasterRulesDialog(
    state: de.pabich.buzzer.core.MasterEngine.RulesState,
    rules: List<Pair<String, String>>,
    title: String,
    onConfirm: () -> Unit,
    onStartAnyway: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                for ((label, value) in rules) {
                    Text(label.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(value, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.padding(5.dp))
                }
                Spacer(Modifier.padding(4.dp))
                Text("Die Runde beginnt, sobald alle bestätigt haben.", style = MaterialTheme.typography.labelLarge)
                if (state.confirmedNames.isNotEmpty()) Text("✅ " + state.confirmedNames.joinToString(), style = MaterialTheme.typography.bodyMedium)
                if (state.waitingNames.isNotEmpty()) Text("⏳ " + state.waitingNames.joinToString(), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            if (!state.masterConfirmed) Button(onClick = onConfirm) { Text("OK – ich bin bereit") }
            else TextButton(onClick = onStartAnyway) { Text("Trotzdem beginnen") }
        },
        dismissButton = {
            Row {
                if (!state.masterConfirmed) TextButton(onClick = onStartAnyway) { Text("Sofort beginnen") }
                TextButton(onClick = onCancel) { Text("Abbrechen") }
            }
        },
    )
}

/** Selbsttest starten: Prüfungen auf diesem Gerät, auf Wunsch live mit den verbundenen Spielern. */
@Composable
fun SelfTestDialog(
    hasToken: Boolean,
    playersConnected: Boolean,
    playerCount: Int,
    intensiveMinutes: Int,
    onStart: (live: Boolean, intensive: Boolean) -> Unit,
    onDisplayTest: () -> Unit,
    onDismiss: () -> Unit,
) {
    var live by remember { mutableStateOf(playersConnected) }
    var intensive by remember { mutableStateOf(false) }
    // Sicherheitsabfrage vor dem Intensivtest: Er dauert mehrere Minuten und trennt absichtlich Verbindungen.
    var confirmIntensive by remember { mutableStateOf(false) }
    if (confirmIntensive) {
        AlertDialog(
            onDismissRequest = { confirmIntensive = false },
            title = { Text("Intensivtest starten?") },
            text = {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        "Der Intensivtest dauert mit $playerCount ${if (playerCount == 1) "Spieler" else "Spielern"} etwa $intensiveMinutes Minuten.",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        "Währenddessen spielen die Apps der Spieler von selbst. Jeder Spieler geht absichtlich kurz offline und " +
                            "verstummt einmal, die Spielleitung wird an einen Spieler übergeben und kommt wieder zurück. " +
                            "Bitte die Geräte in der Nähe lassen und nichts antippen.",
                    )
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        "Die Punkte werden zurückgesetzt, die Quiz-Statistik bleibt unberührt (Testspiel). „Test abbrechen“ stoppt nach dem laufenden " +
                            "Schritt. Spieler mit einer älteren App testen mit, was sie kennen.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { confirmIntensive = false; onStart(true, true) }) { Text("Jetzt starten") } },
            dismissButton = { TextButton(onClick = { confirmIntensive = false }) { Text("Zurück") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selbsttest") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text("Prüft automatisch: Spiellogik mit simulierten Spielern (Buzzer, Quiz, Challenge, Bereit, Übernahme, Wiederbeitritt), Funk-Nachrichten, Klänge, Fragenpakete und die Release-Seite.")
                Spacer(Modifier.padding(4.dp))
                CheckRow("Live-Test mit den verbundenen Spielern", live, enabled = playersConnected) { live = it; if (!it) intensive = false }
                Text(
                    "Die Spieler-Apps spielen dabei von selbst: Bereit-Abfrage, eine Buzzer-Runde, eine Quiz-Frage, danach schicken sie ihre Diagnose. " +
                        "Die Punkte werden zurückgesetzt; die Quiz-Statistik bleibt unberührt (Testspiel). Dauert etwa eine Minute.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.padding(4.dp))
                CheckRow("Intensivtest (ca. $intensiveMinutes Min.)", intensive, enabled = playersConnected) { intensive = it; if (it) live = true }
                Text(
                    "Jede Funktion mit jedem Spieler: Buzzer (Tippen, Halten, Frühstart, Antwortzeit), Spielregeln, Quiz (Pause, neu " +
                        "stellen, überspringen, abbrechen, Challenge, Ersatzfrage, Endergebnis, Countdown, längste Frage, längste Antworten und längste Einzelantwort " +
                        "– passen sie auf jeden Bildschirm?), Kurznachrichten, Emoticons, " +
                        "Lesetempo, Profil kopieren, offline gehen und zurückkommen, verstummen, offline mitten in der Frage, Übergabe " +
                        "der Spielleitung hin und zurück.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.padding(4.dp))
                TextButton(onClick = onDisplayTest, enabled = playersConnected) { Text("Nur Darstellung prüfen (ca. 1–2 Min.)") }
                Text(
                    "Kurz für neue Geräte: Verbindung, Gerät und Bildschirm jedes Spielers sowie die längste Frage und die längsten Antworten – passen sie ohne Scrollen?",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.padding(4.dp))
                Text("Am Ende landet ein Bericht „Selbsttest-…“ mit allen Ergebnissen (beim Intensivtest als Übersicht Funktion × Spieler) im Diagnose-Repository.", style = MaterialTheme.typography.bodySmall)
                if (!hasToken) {
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        "Dieses Gerät hat keinen GitHub-Zugang: Vor einem Test mit Spielern müssen alle Mitspieler zustimmen. " +
                            "Die Berichte gehen am Ende an einen Mitspieler mit Zugang, sonst bleiben sie unter „Gespeicherte Diagnosen“.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (intensive && playersConnected) confirmIntensive = true else onStart(live && playersConnected, false)
            }) { Text("Starten") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Ergebnis des Selbsttests. */
@Composable
fun SelfTestResultsDialog(results: List<de.pabich.buzzer.core.SelfTest.Result>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selbsttest: ${de.pabich.buzzer.core.SelfTest.summary(results)}") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                for (r in results) {
                    Text((if (r.ok) "✅ " else "❌ ") + r.name, style = MaterialTheme.typography.bodyMedium)
                    if (r.detail.isNotEmpty()) Text(r.detail, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.padding(2.dp))
                }
                Spacer(Modifier.padding(4.dp))
                Text("Der Bericht wird im Diagnose-Repository abgelegt.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}


/**
 * Beispielzeilen für den Lesetest (Wunsch vom 07.11.2026): 20 Zeilen, kurze und lange gemischt; je Durchgang werden
 * zufällig 5 gezogen – 2 kurze und 3 lange, damit das Ergebnis vergleichbar bleibt.
 */
private val READ_SHORT = listOf(
    "Die Katze schläft auf dem Sofa.",
    "Im Jahr 1989 fiel die Berliner Mauer.",
    "Wie viele Beine hat eine Spinne?",
    "Der Zug nach Hamburg hat Verspätung.",
    "Welche Farbe hat ein Feuerwehrauto?",
    "Morgen wird es sonnig und warm.",
    "Wer erfand die Glühbirne?",
    "Das Brot ist frisch aus dem Ofen.",
    "In welchem Land liegt Rom?",
    "Am Wochenende gehen wir wandern.",
)
private val READ_LONG = listOf(
    "Welcher Fluss ist der längste Europas und mündet nach mehr als dreitausend Kilometern ins Kaspische Meer?",
    "Wer schrieb den Roman „Die Verwandlung“, in dem ein Handlungsreisender eines Morgens als ungeheures Ungeziefer erwacht?",
    "Welches Gebäude in Paris wurde zur Weltausstellung 1889 errichtet und sollte ursprünglich nach zwanzig Jahren wieder abgerissen werden?",
    "Wie heißt das Verfahren, bei dem Pflanzen mithilfe von Sonnenlicht aus Wasser und Kohlendioxid Zucker und Sauerstoff herstellen?",
    "Welcher Komponist schrieb die Neunte Sinfonie mit der „Ode an die Freude“, obwohl er zu dieser Zeit schon fast völlig taub war?",
    "In welcher Stadt steht die berühmte Kathedrale Sagrada Família, an der seit 1882 gebaut wird und die noch immer nicht fertig ist?",
    "Welches Tier kann als einziges Säugetier wirklich fliegen und orientiert sich in der Dunkelheit mit Ultraschall und Echos?",
    "Wie nennt man die Grenze zwischen zwei Erdplatten, an der sich die Platten voneinander wegbewegen und neuer Meeresboden entsteht?",
    "Welche Sängerin gewann 2010 in Oslo mit dem Lied „Satellite“ den Eurovision Song Contest für Deutschland?",
    "Wie viele Spieler einer Fußballmannschaft dürfen gleichzeitig auf dem Platz stehen, wenn niemand vom Platz gestellt wurde?",
)

/** Zufällige Auswahl für einen Lesetest: 2 kurze und 3 lange Zeilen in gemischter Reihenfolge. */
private fun readSamples(): List<String> = (READ_SHORT.shuffled().take(2) + READ_LONG.shuffled().take(3)).shuffled()

/**
 * Lesetest: fünf zufällig gewählte Beispielzeilen unterschiedlicher Länge, jede mit „Fertig“ bestätigen. Daraus entsteht das
 * Lesetempo (ms je Zeichen), das der Spielleiter für die Wartezeit zwischen Frage und Antworten nutzt.
 */
@Composable
fun ReadTestDialog(current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val samples = remember { readSamples() }
    var index by remember { mutableStateOf(-1) }
    var startedAt by remember { mutableStateOf(0L) }
    var totalMs by remember { mutableStateOf(0L) }
    var totalChars by remember { mutableStateOf(0) }
    val done = index >= samples.size
    val measured = if (totalChars > 0) (totalMs.toDouble() / totalChars).toInt().coerceIn(20, 400) else 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lesetest") },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                when {
                    index < 0 -> {
                        Text("Du liest nacheinander ${samples.size} Beispielzeilen in deinem normalen Tempo und tippst jeweils „Fertig“. Daraus berechnet die App dein Lesetempo; der Spielleiter wartet dann nach jeder Frage lange genug.")
                        if (current > 0) Text("Bisher gemessen: $current ms je Zeichen", style = MaterialTheme.typography.bodySmall)
                    }
                    !done -> {
                        Text("Zeile ${index + 1} von ${samples.size}", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.padding(4.dp))
                        Text(samples[index], style = MaterialTheme.typography.titleLarge)
                    }
                    else -> {
                        Text("Dein Lesetempo: $measured ms je Zeichen", style = MaterialTheme.typography.titleMedium)
                        Text("Etwa ${"%.1f".format(java.util.Locale.GERMANY, 1000.0 / measured)} Zeichen pro Sekunde. Mit „Übernehmen“ erfährt es der Spielleiter.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            when {
                index < 0 -> TextButton(onClick = { index = 0; startedAt = android.os.SystemClock.uptimeMillis() }) { Text("Start") }
                !done -> TextButton(onClick = {
                    totalMs += android.os.SystemClock.uptimeMillis() - startedAt
                    totalChars += samples[index].length
                    index++
                    startedAt = android.os.SystemClock.uptimeMillis()
                }) { Text("Fertig") }
                else -> TextButton(onClick = { onSave(measured); onDismiss() }) { Text("Übernehmen") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** „Was ist neu?“ – nach einem Update automatisch, sonst über „Über & Diagnose“. */
@Composable
fun WhatsNewDialog(entries: List<de.pabich.buzzer.Changelog.Entry>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Was ist neu?") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                for (e in entries) {
                    Text("Build ${e.build}" + if (e.date.isNotEmpty()) " · ${e.date}" else "", style = MaterialTheme.typography.titleSmall)
                    for (p in e.points) Text("• $p", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
                    Spacer(Modifier.height(10.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}


/** WLAN ist aus: für Update-Suche und Download einschalten? (Punkt 116) */
@Composable
fun WifiPromptDialog(vm: de.pabich.buzzer.BuzzerViewModel) {
    val action = vm.wifiPrompt ?: return
    val what = if (action == de.pabich.buzzer.BuzzerViewModel.NetAction.DOWNLOAD) "den Download" else "die Suche nach einer neuen Version"
    AlertDialog(
        onDismissRequest = { vm.cancelWifiPrompt() },
        title = { Text("WLAN einschalten?") },
        text = {
            Text(
                "Das WLAN ist ausgeschaltet. Soll es für $what eingeschaltet werden?" +
                    if (vm.wifiPromptMobile) " Ohne WLAN geht es auch über mobile Daten (die App ist rund 11 MB groß)." else
                        " Ohne WLAN gibt es gerade keine Internetverbindung.",
            )
        },
        confirmButton = { TextButton(onClick = { vm.answerWifiPrompt(true) }) { Text("WLAN einschalten") } },
        dismissButton = {
            Row {
                if (vm.wifiPromptMobile) TextButton(onClick = { vm.answerWifiPrompt(false) }) { Text("Mobile Daten") }
                TextButton(onClick = { vm.cancelWifiPrompt() }) { Text("Abbrechen") }
            }
        },
    )
}

/** Neuer Spielleiter: Der bisherige ist zurück – Leitung zurückgeben? (Punkt 118) */
@Composable
fun ReturnLeadDialog(vm: de.pabich.buzzer.BuzzerViewModel) {
    val name = vm.returnOffer ?: return
    AlertDialog(
        onDismissRequest = { vm.answerReturnOffer(false) },
        title = { Text("$name ist zurück") },
        text = {
            Text(
                "Du hast die Spielleitung übernommen, als $name weg war. Soll $name wieder leiten? " +
                    "Übergeben geht zwischen den Runden; alle Punkte bleiben. Du spielst dann normal weiter.",
            )
        },
        confirmButton = { TextButton(onClick = { vm.answerReturnOffer(true) }) { Text("Zurückgeben") } },
        dismissButton = { TextButton(onClick = { vm.answerReturnOffer(false) }) { Text("Selbst weiterleiten") } },
    )
}
