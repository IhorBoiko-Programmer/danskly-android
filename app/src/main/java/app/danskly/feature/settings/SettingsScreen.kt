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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.danskly.AppGraph
import app.danskly.core.learning.LearningRepository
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
import app.danskly.ui.components.SectionTitle
import app.danskly.ui.components.Segmented
import app.danskly.ui.theme.LocalPalette
import java.io.IOException
import java.util.Locale

const val VOICE_HELP =
    "Щоб додати голос: налаштування телефону → Мова → Синтез мовлення → Google → встанови данську мову. " +
        "Потім повернись сюди."

private const val HOURS_IN_DAY = 24
private const val MINUTES_IN_HOUR = 60
private const val TIME_STEP_BUTTON = 44

/**
 * One column of the reminder's time: the value big in the middle, the one before and after it small above and
 * below. ▲ ▼ and the small values move it by one [step]; [onMove] gets −1 or +1.
 */
@Composable
private fun TimeColumn(name: String, value: Int, size: Int, step: Int = 1, onMove: (Int) -> Unit) {
    val p = LocalPalette.current
    fun two(n: Int) = "%02d".format(Math.floorMod(n, size))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { onMove(-1) }, Modifier.size(TIME_STEP_BUTTON.dp).testTag("reminder-$name-up")) { Text("▲", color = p.accent) }
        Text(two(value - step), color = p.muted, fontSize = 18.sp, modifier = Modifier.clickable { onMove(-1) }.padding(4.dp))
        Text(two(value), color = p.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("reminder-$name"))
        Text(two(value + step), color = p.muted, fontSize = 18.sp, modifier = Modifier.clickable { onMove(1) }.padding(4.dp))
        TextButton(onClick = { onMove(1) }, Modifier.size(TIME_STEP_BUTTON.dp).testTag("reminder-$name-down")) { Text("▼", color = p.accent) }
    }
}

private val RATE_PRESETS = listOf("Повільно" to 0.6f, "Нормально" to 1f, "Швидко" to 1.25f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(graph: AppGraph) {
    val repo = graph.repository
    val progress by repo.progress.collectAsState()
    val voices by graph.speaker.voices.collectAsState()
    val speaker = LocalSpeaker.current
    val p = LocalPalette.current
    val s = progress.settings
    val chosen = VoiceSelector.choose(voices, s)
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

        SectionTitle("Мій рівень")
        Text(
            "Слова в темах — усі одразу. Рівень визначає, які нові слова дня приходять першими, і складність текстів, листів, іспиту та ШІ.",
            color = p.muted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(bottom = 10.dp).testTag("level-note"),
        )
        Level.entries.forEach { level -> LevelCard(level, level == s.level) { repo.setLevel(level) } }

        SectionTitle("Для чого вчу данську")
        Picker("goal", LearningGoal.entries.map { Option(it, it.emoji, it.title) }, s.goal, "Слова й теми підбираються під мету") { repo.setGoal(it) }

        SectionTitle("Вигляд")
        Segmented(ThemeMode.entries.map { it to it.title }, s.theme) { mode -> repo.updateSettings { it.copy(theme = mode) } }
        Text("Колір акценту: ${s.accent.title.lowercase()}", color = p.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        AccentPicker(s.accent) { color -> repo.updateSettings { it.copy(accent = color) } }
        GroupedList(listOf(0)) {
            ListRow("📳", "Вібрація при натисканні", if (s.haptics) "Увімкнено" else "Вимкнено", trailing = if (s.haptics) "✓" else "") {
                repo.updateSettings { it.copy(haptics = !it.haptics) }
            }
        }

        SectionTitle("Голос")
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

        SectionTitle("Навчання")
        // Android's own backup already carries the progress (see backup_rules.xml); saying so saves worry.
        Note("☁️ Прогрес сам зберігається в Google-акаунті телефона й повертається на новому телефоні, якщо в Android увімкнено резервне копіювання.", Modifier.padding(bottom = 8.dp).testTag("auto-backup"))
        // How many new words each day's plan brings; the rest wait, so reviews never pile up.
        Glass(Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("new-words-per-day"), padding = 16.dp) {
            Text("Нових слів на день", Modifier.fillMaxWidth(), color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, textAlign = TextAlign.Center)
            // Four equal parts of one track, the chosen one filled with the accent.
            Row(
                Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(p.glass)
                    .border(1.dp, p.line, RoundedCornerShape(50))
                    .padding(4.dp),
            ) {
                LearningRepository.NEW_WORDS_CHOICES.forEach { n ->
                    val on = s.newWordsPerDay == n
                    Text(
                        "$n",
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (on) p.accent else Color.Transparent)
                            .clickable(role = SemanticsRole.Tab) { repo.setNewWordsPerDay(n) }
                            .semantics { selected = on }
                            .padding(vertical = 10.dp)
                            .testTag("new-words:$n"),
                        color = if (on) Color.White else p.muted,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val removed = progress.removedWords.size
        GroupedList(listOfNotNull(0, 3, 4, 1, 5.takeIf { removed > 0 }, 2)) { row ->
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
                5 -> ListRow("↩️", "Повернути видалені слова", "Видалено слів: $removed", trailing = "") { repo.restoreWords() }
                1 -> ListRow("🧹", "Очистити збережені приклади", "Збережено для ${progress.wordDetails.size} слів", trailing = "") { repo.clearAiCache() }
                else -> ListRow("⚠️", "Скинути прогрес", "Рівні слів, серія днів, результати тестів", color = p.bad, trailing = "") { confirmReset = true }
            }
        }

        SectionTitle("Нагадування")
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
            // Any time of the day: an hours column and a minutes column, each turned with ▲ ▼ or by tapping
            // the time above or below.
            Glass(Modifier.fillMaxWidth().padding(top = 10.dp), padding = 12.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TimeColumn("hour", reminder / 60, HOURS_IN_DAY) { setReminder(Reminders.shiftHour(reminder, it)) }
                    Text(":", color = p.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp))
                    TimeColumn("minute", reminder % 60 / Reminders.MINUTE_STEP * Reminders.MINUTE_STEP, MINUTES_IN_HOUR, Reminders.MINUTE_STEP) {
                        setReminder(Reminders.shiftMinute(reminder, it))
                    }
                }
            }
        }
        reminderNote?.let { Note(it, Modifier.padding(top = 10.dp)) }
        backupNote?.let { Note(it, Modifier.padding(top = 10.dp).testTag("backup-note")) }

        SectionTitle("Про застосунок")
        Glass(padding = 16.dp) {
            LabeledValue("Версія", graph.updates.appVersion)
            LabeledValue("Матеріали", graph.updates.contentVersion?.let { "оновлено · $it" } ?: "вбудовані", Modifier.padding(top = 8.dp))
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

/** One choice in a [Picker]. */
private class Option<T>(val value: T, val icon: String, val title: String)

/** The chosen option in one row; a tap opens all options in a column below it, like the voice picker. */
@Composable
private fun <T> Picker(name: String, options: List<Option<T>>, chosen: T?, hint: String, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == chosen }
    Glass {
        Box(Modifier.testTag("picker:$name")) {
            ListRow(current?.icon ?: "🎯", current?.title ?: "Не вибрано", hint, trailing = if (open) "▴" else "▾") { open = !open }
        }
        if (open) {
            options.forEach { o ->
                RowDivider()
                Box(Modifier.testTag("option:$name:${o.title}")) {
                    ListRow(o.icon, o.title, null, trailing = if (o.value == chosen) "✓" else "") {
                        open = false
                        onPick(o.value)
                    }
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

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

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

/** One level to pick: its name and what it is for; the chosen one has an accent outline and a tick at the end. */
@Composable
private fun LevelCard(level: Level, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(shape)
            .background(p.glass)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = SemanticsRole.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("level:${level.number}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("${level.label} · ${level.title}", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(level.description, color = p.muted, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
        // The tick sits at the end of the row, in the middle of its height.
        if (selected) Text("✓", Modifier.padding(start = 12.dp), color = p.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
