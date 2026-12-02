package app.danskly.feature.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.danskly.AppGraph
import app.danskly.core.ai.AiException
import app.danskly.core.ai.AiTasks
import app.danskly.core.ai.ChatMessage
import app.danskly.core.ai.Role
import app.danskly.core.model.AccentColor
import app.danskly.core.model.LearningGoal
import app.danskly.core.model.Level
import app.danskly.core.model.ThemeMode
import app.danskly.core.model.VoiceGender
import app.danskly.core.reminder.Reminders
import app.danskly.core.speech.Voice
import app.danskly.core.speech.VoiceSelector
import app.danskly.ui.ScreenColumn
import app.danskly.ui.components.Chip
import app.danskly.ui.components.Glass
import app.danskly.ui.components.GroupedList
import app.danskly.ui.components.LargeTitle
import app.danskly.ui.components.ListRow
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.Note
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.RowDivider
import app.danskly.ui.components.SecondaryButton
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Segmented
import app.danskly.ui.components.Thinking
import app.danskly.ui.theme.LocalPalette
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.launch

const val VOICE_HELP =
    "Щоб додати голос: налаштування телефону → Мова → Синтез мовлення → Google → встанови данську мову. " +
        "Потім повернись сюди."

private val RATE_PRESETS = listOf("Повільно" to 0.6f, "Нормально" to 0.95f, "Швидко" to 1.25f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    val voices by graph.speaker.voices.collectAsState()
    val speaker = LocalSpeaker.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val s = progress.settings
    val chosen = VoiceSelector.choose(voices, s)
    var aiStatus by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var reminderNote by remember { mutableStateOf<String?>(null) }
    fun setReminder(minutes: Int?) {
        repo.updateSettings { it.copy(reminderMinutes = minutes) }
        graph.reminders.schedule(minutes)
    }
    var backupNote by remember { mutableStateOf<String?>(null) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            backupNote = try {
                val out = context.contentResolver.openOutputStream(uri) ?: throw IOException("No file")
                out.use { it.write(repo.backup().toByteArray()) }
                BACKUP_SAVED
            } catch (e: IOException) {
                BACKUP_FAILED
            }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            backupNote = try {
                val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }.orEmpty()
                if (repo.restore(text)) {
                    graph.reminders.schedule(repo.progress.value.settings.reminderMinutes)
                    BACKUP_RESTORED
                } else {
                    NOT_A_BACKUP
                }
            } catch (e: IOException) {
                BACKUP_FAILED
            }
        }
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        setReminder(Reminders.DEFAULT_TIME)
        reminderNote = if (granted) null else NO_NOTIFICATIONS
    }

    ScreenColumn {
        LargeTitle("Налаштування", danish = "Indstillinger")

        SectionTitle("Мій рівень", "Mit niveau")
        Segmented(Level.entries.map { it to "${it.number} · ${it.cefr}" }, s.level) { repo.setLevel(it) }
        Text(s.level.description, color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))

        SectionTitle("Для чого вчу данську", "Hvorfor lærer jeg dansk")
        GroupedList(LearningGoal.entries) { g ->
            ListRow(g.emoji, g.title, null, trailing = if (s.goal == g) "✓" else "") { repo.setGoal(g) }
        }

        SectionTitle("Вигляд", "Udseende")
        Segmented(ThemeMode.entries.map { it to it.title }, s.theme) { mode -> repo.updateSettings { it.copy(theme = mode) } }
        Text("Колір акценту: ${s.accent.title.lowercase()}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        AccentPicker(s.accent) { color -> repo.updateSettings { it.copy(accent = color) } }
        GroupedList(listOf(0)) {
            ListRow("📳", "Вібрація при натисканні", if (s.haptics) "Увімкнено" else "Вимкнено", trailing = if (s.haptics) "✓" else "") {
                repo.updateSettings { it.copy(haptics = !it.haptics) }
            }
        }

        SectionTitle("Голос", "Stemme")
        if (voices.isEmpty()) {
            Note("Данських голосів на телефоні не знайдено. $VOICE_HELP")
        } else {
            VoicePicker(voices, chosen, automatic = s.voiceName == null) { name ->
                repo.updateSettings { it.copy(voiceName = name) }
                speaker.speak(VoiceSelector.SAMPLE)
            }
        }
        Glass(Modifier.padding(top = 12.dp), padding = 16.dp) {
            LabeledValue("Швидкість", String.format(Locale.ROOT, "%.2f×", s.speechRate))
            Slider(
                value = s.speechRate,
                onValueChange = { v -> repo.updateSettings { it.copy(speechRate = Math.round(v * 20) / 20f) } },
                onValueChangeFinished = { speaker.speak(VoiceSelector.PREVIEW) },
                valueRange = VoiceSelector.MIN_RATE..VoiceSelector.MAX_RATE,
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                modifier = Modifier.testTag("rate-slider"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RATE_PRESETS.forEach { (label, rate) ->
                    Chip(label, selected = Math.abs(s.speechRate - rate) < RATE_EPSILON) {
                        repo.updateSettings { it.copy(speechRate = rate) }
                        speaker.speak(VoiceSelector.PREVIEW)
                    }
                }
            }
            LabeledValue("Гучність", "${Math.round(s.volume * 100)}%", Modifier.padding(top = 12.dp))
            Slider(
                value = s.volume,
                onValueChange = { v -> repo.updateSettings { it.copy(volume = Math.round(v * 20) / 20f) } },
                onValueChangeFinished = { speaker.speak(VoiceSelector.PREVIEW) },
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent),
                modifier = Modifier.testTag("volume-slider"),
            )
        }
        PrimaryButton("Перевірити голос", Modifier.fillMaxWidth().padding(top = 12.dp)) { speaker.speak(VoiceSelector.SAMPLE) }

        SectionTitle("Навчання", "Læring")
        GroupedList(listOf(0, 3, 4, 1, 2)) { row ->
            when (row) {
                3 -> ListRow("💾", "Зберегти прогрес у файл", "Щоб перенести на інший телефон чи зберегти про запас", trailing = "") {
                    saveBackup.launch("danskly-${repo.todayLog().date}.json")
                }
                4 -> ListRow("📂", "Відновити прогрес з файлу", "Замінить поточний прогрес збереженим", trailing = "") {
                    openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
                0 -> ListRow("🔁", "Автоозвучення в картках", if (s.autoSpeak) "Увімкнено" else "Вимкнено", trailing = if (s.autoSpeak) "✓" else "") {
                    repo.updateSettings { it.copy(autoSpeak = !it.autoSpeak) }
                }
                1 -> ListRow("🧹", "Очистити збережені приклади", "Збережено для ${progress.wordDetails.size} слів", trailing = "") { repo.clearAiCache() }
                else -> ListRow("⚠️", "Скинути прогрес", "Рівні слів, серія днів, результати тестів", color = p.bad, trailing = "") { confirmReset = true }
            }
        }

        SectionTitle("Нагадування", "Påmindelser")
        val reminder = s.reminderMinutes
        GroupedList(listOf(0)) {
            ListRow(
                "🔔",
                "Щоденне нагадування",
                if (reminder != null) "Щодня о ${Reminders.label(reminder)}" else "Вимкнено",
                trailing = if (reminder != null) "✓" else "",
            ) {
                if (reminder != null) {
                    setReminder(null)
                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)) {
                    setReminder(Reminders.DEFAULT_TIME)
                } else {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        if (reminder != null) {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Reminders.TIMES.forEach { t ->
                    Chip(Reminders.label(t), selected = t == reminder, modifier = Modifier.testTag("reminder:${Reminders.label(t)}")) { setReminder(t) }
                }
            }
        }
        Note(reminderNote ?: REMINDER_HELP, Modifier.padding(top = 10.dp))
        backupNote?.let { Note(it, Modifier.padding(top = 10.dp).testTag("backup-note")) }

        SectionTitle("Сервер (для адміністратора)", "Server")
        if (graph.builtInServerUrl.isNotBlank()) Note("Тут нічого не треба змінювати: застосунок уже підключений до сервера Danskly.", Modifier.padding(bottom = 10.dp))
        Glass(padding = 16.dp) {
            OutlinedTextField(
                value = s.serverUrl,
                onValueChange = { v -> repo.updateSettings { it.copy(serverUrl = v.trim()) } },
                label = { Text("Адреса сервера ШІ") },
                placeholder = { Text(graph.builtInServerUrl.ifBlank { "https://danskly.….workers.dev" }) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("server-url"),
            )
            OutlinedTextField(
                value = s.accessCode,
                onValueChange = { v -> repo.updateSettings { it.copy(accessCode = v.trim()) } },
                label = { Text("Код доступу") },
                placeholder = { Text("Якщо адміністратор задав код") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("access-code"),
            )
            SecondaryButton("Перевірити з’єднання", Modifier.fillMaxWidth().padding(top = 10.dp), enabled = !checking) {
                aiStatus = null
                checking = true
                scope.launch {
                    aiStatus = try {
                        val health = graph.ai.health()
                        if (health.keys == 0) {
                            "Сервер працює, але ключі ще не додані (секрет OPENCODE_KEYS)."
                        } else {
                            val reply = graph.ai.complete(listOf(ChatMessage(Role.USER, AiTasks.PING_PROMPT)))
                            "✓ Працює. Ключів: ${health.keys}. Модель ${graph.ai.lastModel ?: "?"} відповіла: «${reply.text.trim().take(PING_PREVIEW)}»."
                        }
                    } catch (e: AiException) {
                        "✗ ${e.message}"
                    }
                    checking = false
                }
            }
            if (checking) Thinking("Перевіряю", Modifier.padding(top = 8.dp))
            aiStatus?.let { Text(it, color = p.ink, modifier = Modifier.padding(top = 8.dp).testTag("ai-status")) }
        }

        SectionTitle("Про застосунок", "Om appen")
        Glass(padding = 16.dp) {
            LabeledValue("Версія", graph.updates.appVersion)
            LabeledValue("Матеріали", graph.updates.contentVersion?.let { "оновлено · $it" } ?: "вбудовані", Modifier.padding(top = 8.dp))
            Text(
                "Нові слова, правила й тексти завантажуються автоматично й з’являються після перезапуску.",
                color = p.muted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Скинути прогрес?") },
            text = { Text("Рівні слів, серія днів і результати тестів буде видалено. Свої слова й налаштування залишаться.") },
            confirmButton = {
                TextButton(onClick = {
                    repo.resetProgress()
                    confirmReset = false
                }) { Text("Скинути", color = p.bad) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Скасувати") } },
        )
    }
}

/** The current voice; tapping it opens the list of all Danish voices on the phone. */
@Composable
private fun VoicePicker(voices: List<Voice>, chosen: Voice?, automatic: Boolean, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Glass {
        ListRow("🔊", chosen?.name.orEmpty(), (if (automatic) "Автоматично · " else "") + describe(chosen), trailing = if (open) "▴" else "▾") {
            open = !open
        }
        if (open) {
            RowDivider()
            ListRow("✨", "Автоматично", "Найкращий голос на телефоні", trailing = if (automatic) "✓" else "") {
                open = false
                onPick(null)
            }
            voices.forEach { v ->
                RowDivider()
                ListRow("🔈", v.name, describe(v), trailing = if (!automatic && v == chosen) "✓" else "") {
                    open = false
                    onPick(v.name)
                }
            }
        }
    }
}

private fun describe(v: Voice?): String {
    if (v == null) return ""
    val gender = when (VoiceSelector.genderOf(v)) {
        VoiceGender.FEMALE -> "жіночий"
        VoiceGender.MALE -> "чоловічий"
        null -> "голос"
    }
    return gender + if (VoiceSelector.score(v) >= HIGH_QUALITY) " · якісний" else ""
}

@Composable
private fun LabeledValue(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        // The label takes the rest of the row; a long value wraps within at most half of it.
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = p.ink)
        Text(value, Modifier.padding(start = 12.dp).widthIn(max = 160.dp), fontWeight = FontWeight.Bold, color = p.ink, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

private const val HIGH_QUALITY = 10
private const val RATE_EPSILON = 0.01f
private const val PING_PREVIEW = 40

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

const val REMINDER_HELP = "Нагадування не приходить, якщо мету дня вже виконано."
const val NO_NOTIFICATIONS = "Сповіщення вимкнені. Дозволь їх для Danskly в налаштуваннях телефону, інакше нагадування не з’являться."
const val BACKUP_SAVED = "✓ Прогрес збережено у файл. Відкрий його на новому телефоні через «Відновити прогрес з файлу»."
const val BACKUP_RESTORED = "✓ Прогрес відновлено з файлу."
const val NOT_A_BACKUP = "Це не файл прогресу Danskly. Нічого не змінено."
const val BACKUP_FAILED = "Не вдалося прочитати або записати файл. Спробуй ще раз."

/** The accent colours as round swatches; the chosen one has a ring and a tick. */
@Composable
private fun AccentPicker(chosen: AccentColor, onPick: (AccentColor) -> Unit) {
    val p = LocalPalette.current
    val dark = p.background.luminance() < HALF
    Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AccentColor.entries.forEach { accent ->
            val color = Color(if (dark) accent.dark else accent.light)
            val selected = accent == chosen
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(if (selected) 3.dp else 0.dp, if (selected) p.ink else Color.Transparent, CircleShape)
                    .clickable(onClickLabel = accent.title, role = SemanticsRole.RadioButton) { onPick(accent) }
                    .semantics { this.selected = selected }
                    .testTag("accent:${accent.name}"),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private const val HALF = 0.5f
