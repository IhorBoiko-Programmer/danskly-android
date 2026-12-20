package app.danskly.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.danskly.AppGraph
import app.danskly.core.learning.Milestones
import app.danskly.core.learning.Moment
import app.danskly.core.learning.Seasons
import app.danskly.core.model.ThemeMode
import app.danskly.core.navigation.Route
import app.danskly.core.navigation.TABS
import app.danskly.feature.exam.CitizenScreen
import app.danskly.feature.exam.CitizenTestScreen
import app.danskly.feature.exam.ExamScreen
import app.danskly.feature.exam.MockExamScreen
import app.danskly.feature.exam.OralExamScreen
import app.danskly.feature.exercises.ExerciseScreen
import app.danskly.feature.exercises.RulePracticeScreen
import app.danskly.feature.exercises.ExercisesScreen
import app.danskly.feature.grammar.GrammarScreen
import app.danskly.feature.grammar.GrammarSectionScreen
import app.danskly.feature.grammar.PronunciationScreen
import app.danskly.feature.home.HomeScreen
import app.danskly.feature.intro.IntroScreen
import app.danskly.feature.mistakes.MistakesScreen
import app.danskly.feature.listening.DialogueScreen
import app.danskly.feature.listening.DialoguesScreen
import app.danskly.feature.listening.HearScreen
import app.danskly.feature.listening.ShadowScreen
import app.danskly.feature.numbers.NumbersScreen
import app.danskly.feature.onboarding.OnboardingScreen
import app.danskly.feature.photo.PhotoWordsScreen
import app.danskly.feature.quiz.BlitzScreen
import app.danskly.feature.quiz.QuizScreen
import app.danskly.feature.reading.ReadingListScreen
import app.danskly.feature.reading.ReadingScreen
import app.danskly.feature.games.GameScreen
import app.danskly.feature.grammar.ComparisonTableScreen
import app.danskly.feature.grammar.VerbTableScreen
import app.danskly.feature.games.GamesScreen
import app.danskly.feature.reading.TopicPicturesScreen
import app.danskly.feature.reading.TopicSpeakScreen
import app.danskly.feature.reading.TopicTalkScreen
import app.danskly.feature.settings.SettingsScreen
import app.danskly.feature.speaking.SpeakingScreen
import app.danskly.feature.stats.StatsScreen
import app.danskly.feature.today.ReviewScreen
import app.danskly.feature.today.RuleScreen
import app.danskly.feature.today.TodayScreen
import app.danskly.feature.tutor.TutorScreen
import app.danskly.feature.words.AddWordScreen
import app.danskly.feature.words.CardsScreen
import app.danskly.feature.words.SearchScreen
import app.danskly.feature.words.TopicScreen
import app.danskly.feature.words.TopicsScreen
import app.danskly.feature.words.WordDetailsScreen
import app.danskly.feature.writing.WritingListScreen
import app.danskly.feature.writing.WritingScreen
import app.danskly.ui.components.AppBackground
import app.danskly.ui.components.BottomBar
import app.danskly.ui.components.LocalPage
import app.danskly.ui.components.LocalPageMemory
import app.danskly.ui.components.LocalSpeaker
import app.danskly.ui.components.LocalTitleState
import app.danskly.ui.components.PageMemory
import app.danskly.ui.components.PrimaryButton
import app.danskly.ui.components.QuietToast
import app.danskly.ui.components.Snowfall
import app.danskly.ui.components.TitleState
import app.danskly.ui.components.TopBar
import app.danskly.ui.components.TrackTitle
import app.danskly.ui.components.animationsOn
import app.danskly.ui.components.rememberKeptScroll
import app.danskly.ui.theme.DansklyTheme
import app.danskly.ui.theme.LocalPalette

/** The whole app: welcome screen, theme, top bar, back handling and the current screen. */
@Composable
fun DansklyApp(graph: AppGraph, dark: Boolean? = null, showIntro: Boolean = false) {
    // Once per start: fetch new learning content (used from the next start) and look for a newer app.
    LaunchedEffect(graph) { graph.updates.check() }
    var intro by rememberSaveable { mutableStateOf(showIntro) }
    val progress by graph.repository.progress.collectAsState()
    // Welcome screen first, then (only on the very first start) goal and level, then the app.
    val stage = when {
        intro -> Stage.INTRO
        !progress.settings.onboarded -> Stage.ONBOARDING
        else -> Stage.APP
    }
    val content: @Composable () -> Unit = {
        Crossfade(stage, animationSpec = tween(INTRO_FADE_MS), label = "stage") { s ->
            // if/else rather than `when`: no generated fallback branch that could never run.
            if (s == Stage.INTRO) {
                IntroScreen(Seasons.of(graph.repository.today()), onDone = { intro = false })
            } else if (s == Stage.ONBOARDING) {
                OnboardingScreen(graph.repository)
            } else {
                MainScreen(graph)
            }
        }
    }
    // The look chosen in Settings; [dark] fixes it for screenshots.
    val settings = progress.settings
    val isDark = dark ?: (settings.theme == ThemeMode.DARK)
    // The clock and battery icons follow the app's theme, not the phone's, so they stay visible.
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }
    DansklyTheme(dark = isDark, accent = settings.accent) {
        // With haptics off in Settings every buzz in the app goes quiet.
        val haptics = if (settings.haptics) LocalHapticFeedback.current else NoHaptics
        CompositionLocalProvider(LocalHapticFeedback provides haptics, content = content)
    }
}

/** Haptic feedback that does nothing, for when the learner turned haptics off. */
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

private enum class Stage { INTRO, ONBOARDING, APP }

private const val INTRO_FADE_MS = 450
private const val HALF = 0.5f
private val SNOW_ON_LIGHT = Color(0xFF8DB8EA)

@Composable
private fun MainScreen(graph: AppGraph) {
    CompositionLocalProvider(LocalSpeaker provides graph.speaker) {
        val stack by graph.navigator.backStack.collectAsState()
        val route = stack.last()
        BackHandler(enabled = stack.size > 1) { graph.navigator.back() }
        // Coming back to the home screen ends the daily session.
        LaunchedEffect(route) { if (route == Route.Home) graph.session.stop() }
        // Confetti the moment the daily goal is reached or a topic becomes learned, on whatever screen.
        val progress by graph.repository.progress.collectAsState()
        val achieved = remember(progress) { Milestones.of(graph.repository) }
        var seen by remember { mutableStateOf(achieved) }
        var party by remember { mutableStateOf<Moment?>(null) }
        LaunchedEffect(achieved) {
            Milestones.celebrate(seen, achieved)?.let { party = it }
            seen = achieved
        }
        AppBackground {
            // Snow drifts behind the home screen through the winter holidays.
            val season = remember(progress) { Seasons.of(graph.repository.today()) }
            if (route == Route.Home && season?.snow == true) Snowfall(color = if (LocalPalette.current.background.luminance() < HALF) Color.White else SNOW_ON_LIGHT)
            // One title state per screen: the top bar shows its small title once the large one has scrolled away.
            val titles = remember(route) { TitleState() }
            val tab = graph.navigator.isTab(route)
            CompositionLocalProvider(LocalTitleState provides titles) {
                Column(Modifier.fillMaxSize()) {
                    // The home screen and the other sections of the tab bar have no bar on top: like the home greeting,
                    // each page's large title carries the settings gear. Other pages keep «Назад» above their title.
                    if (!tab) {
                        TopBar(
                            title = titleOf(route, graph),
                            showBack = stack.size > 1,
                            onBack = { graph.navigator.back() },
                        )
                    }
                    val tabInsets = Modifier
                        .consumeWindowInsets(WindowInsets.navigationBars)
                        // Without a bar above, the page itself keeps clear of the camera cut-out (the home page does so in its greeting).
                        .then(if (route == Route.Home) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)))
                    Box(Modifier.weight(1f).fillMaxWidth().then(if (tab) tabInsets else Modifier)) {
                        ScreenTransition(stack, route) { RouteScreen(it, graph) }
                    }
                    if (!tab) SessionNextBar(graph, route)
                    if (tab) BottomBar(route) { graph.navigator.switchTab(it) }
                }
            }
            // Moments worth marking get a quiet note at the top, never confetti over the screen.
            party?.let { moment -> QuietToast(moment.text, moment.emoji) { party = null } }
        }
    }
}

/**
 * While the daily session runs, a bar under a finished step offers the next one («Далі: Правило дня»), or the
 * way home once everything is done; during an exercise it waits for the results. Coming back to the home
 * screen ends the session.
 */
@Composable
private fun SessionNextBar(graph: AppGraph, route: Route) {
    val running by graph.session.active.collectAsState()
    val busy by graph.session.busy.collectAsState()
    val progress by graph.repository.progress.collectAsState()
    if (!running || busy) return
    val next = remember(progress, route) { graph.session.next() }
    if (next?.route == route) return
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(p.background.copy(alpha = BAR_ALPHA))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        PrimaryButton(next?.let { "Далі: ${it.title}  ›" } ?: "🎉 Сесію завершено · На головну", Modifier.fillMaxWidth().testTag("session-next")) {
            graph.session.advance()
        }
    }
}

private const val BAR_ALPHA = 0.94f

/** A screen on the back stack: its depth tells whether the learner went in or came back. */
private data class Shown(val depth: Int, val route: Route)

/**
 * Going into a section, the new screen fades in while sliding a little up from below; going back, the
 * old one fades out sliding down. Only fades and small moves, so long screens stay smooth on the phone.
 * With animations turned off on the phone the screens just switch.
 */
@Composable
private fun ScreenTransition(stack: List<Route>, route: Route, content: @Composable (Route) -> Unit) {
    val depth = stack.size
    val moving = animationsOn()
    // Each page on the stack keeps its scroll position: back from a topic lands where that topic was in the list.
    // A page that leaves the stack forgets it, so opening it again starts at the top.
    val memory = remember { PageMemory() }
    val alive = stack.map { it.toString() }.toSet()
    SideEffect { memory.keepOnly(alive) }
    val shift = with(LocalDensity.current) { SCREEN_SHIFT.dp.roundToPx() }
    AnimatedContent(
        targetState = Shown(depth, route),
        transitionSpec = {
            // The pages are see-through over one background, so the old page is gone before the new one is clear:
            // it fades out quickly while the new one comes in a moment later. Going deeper it slides in from the
            // right, going back from the left; between the sections of the tab bar it only fades.
            val sideways = TABS.contains(initialState.route) && TABS.contains(targetState.route)
            val way = if (targetState.depth >= initialState.depth) 1 else -1
            when {
                !moving -> EnterTransition.None togetherWith ExitTransition.None
                sideways -> fadeIn(tween(SCREEN_MS, delayMillis = OUT_MS / 2)) togetherWith fadeOut(tween(OUT_MS))
                else -> (fadeIn(tween(SCREEN_MS, delayMillis = OUT_MS / 2)) + slideInHorizontally(tween(SLIDE_MS, easing = EaseOutCubic)) { way * shift }) togetherWith
                    (fadeOut(tween(OUT_MS)) + slideOutHorizontally(tween(SLIDE_MS, easing = EaseOutCubic)) { -way * shift / 2 })
            }.using(null)
        },
        label = "screen",
    ) { shown ->
        CompositionLocalProvider(LocalPageMemory provides memory, LocalPage provides shown.route.toString()) { content(shown.route) }
    }
}

private const val SCREEN_MS = 200
private const val OUT_MS = 100
private const val SLIDE_MS = 280
private const val SCREEN_SHIFT = 40
private const val TITLE_SCROLL = 56

@Composable
private fun RouteScreen(route: Route, graph: AppGraph) = when (route) {
    Route.Home -> HomeScreen(graph)
    Route.Today -> TodayScreen(graph)
    Route.Review -> ReviewScreen(graph)
    Route.Topics -> TopicsScreen(graph)
    is Route.Topic -> TopicScreen(graph, route.name)
    is Route.Cards -> CardsScreen(graph, route.topic)
    is Route.WordDetails -> WordDetailsScreen(graph, route.danish)
    is Route.AddWord -> AddWordScreen(graph, route.topic)
    Route.PhotoWords -> PhotoWordsScreen(graph)
    Route.Speaking -> SpeakingScreen(graph)
    Route.Numbers -> NumbersScreen(graph)
    Route.Hear -> HearScreen(graph)
    Route.Shadow -> ShadowScreen(graph)
    Route.Dialogues -> DialoguesScreen(graph)
    is Route.Dialogue -> DialogueScreen(graph, route.index)
    Route.Mistakes -> MistakesScreen(graph)
    is Route.Exam -> ExamScreen(graph, route.level)
    is Route.Oral -> OralExamScreen(graph, route.level)
    Route.Citizen -> CitizenScreen(graph)
    is Route.CitizenTest -> CitizenTestScreen(graph, route.topic)
    is Route.MockExam -> MockExamScreen(graph, route.level, route.part)
    Route.Search -> SearchScreen(graph)
    Route.Stats -> StatsScreen(graph)
    is Route.Quiz -> if (route.topic == null) BlitzScreen(graph) else QuizScreen(graph, route.topic)
    Route.Exercises -> ExercisesScreen(graph)
    is Route.Exercise -> ExerciseScreen(graph, route.type)
    is Route.RulePractice -> RulePracticeScreen(graph, route.section, route.rule)
    Route.ReadingList -> ReadingListScreen(graph)
    is Route.Reading -> ReadingScreen(graph, route.index)
    is Route.TopicTalk -> TopicTalkScreen(graph, route.index)
    is Route.TopicPictures -> TopicPicturesScreen(graph, route.index)
    is Route.TopicSpeak -> TopicSpeakScreen(graph, route.index)
    Route.Games -> GamesScreen(graph)
    Route.VerbTable -> VerbTableScreen(graph)
    Route.ComparisonTable -> ComparisonTableScreen(graph)
    is Route.Game -> GameScreen(graph, route.kind)
    Route.Grammar -> GrammarScreen(graph)
    is Route.GrammarSection -> GrammarSectionScreen(graph, route.index)
    is Route.Rule -> RuleScreen(graph, route.section, route.rule)
    Route.Pronunciation -> PronunciationScreen(graph)
    Route.WritingList -> WritingListScreen(graph)
    is Route.Writing -> WritingScreen(graph, route.index)
    Route.Tutor -> TutorScreen(graph)
    Route.Settings -> SettingsScreen(graph)
}

/** The title shown in the top bar for each screen. */
fun titleOf(route: Route, graph: AppGraph): String {
    val content = graph.repository.content
    return when (route) {
        Route.Home -> ""
        Route.Today -> "Сьогодні"
        Route.Review -> "Повторення"
        Route.Topics -> "Слова"
        is Route.Topic -> route.name ?: "Усі слова"
        is Route.Cards -> route.topic ?: "Усі слова"
        is Route.WordDetails -> graph.repository.findWord(route.danish)?.display ?: route.danish
        is Route.AddWord -> "Нове слово"
        Route.PhotoWords -> "Слова з фото"
        Route.Speaking -> "Говоримо вголос"
        Route.Numbers -> "Числа на слух"
        Route.Hear -> "Що ти почув?"
        Route.Shadow -> "Повтори за диктором"
        Route.Dialogues -> "Діалоги на слух"
        is Route.Dialogue -> content.listening.dialogues.getOrNull(route.index)?.ukrainian ?: "Діалог"
        Route.Mistakes -> "Мої помилки"
        is Route.Exam -> "Іспит ${route.level.short}"
        is Route.Oral -> "Усна частина ${route.level.short}"
        Route.Citizen -> "Тест про Данію"
        is Route.CitizenTest -> content.citizen.topics.firstOrNull { it.key == route.topic }?.title ?: "Пробний тест"
        is Route.MockExam -> "Пробний іспит ${route.level.short}"
        Route.Search -> "Пошук"
        Route.Stats -> "Мій прогрес"
        is Route.Quiz -> if (route.topic == null) "Бліц" else "Тест"
        Route.Exercises -> "Завдання"
        is Route.Exercise -> route.type.title
        is Route.RulePractice -> "Тренування правила"
        Route.ReadingList -> "Читання"
        is Route.Reading -> content.reading[route.index].kind
        is Route.TopicTalk -> "Розмова з ШІ"
        is Route.TopicPictures -> "Картинки"
        is Route.TopicSpeak -> "Поговоримо"
        Route.Games -> "Ігри"
        Route.VerbTable -> "Неправильні дієслова"
        Route.ComparisonTable -> "Ступені порівняння"
        is Route.Game -> route.kind.title
        Route.Grammar -> "Граматика"
        is Route.GrammarSection -> content.grammar[route.index].title
        is Route.Rule -> "Правило"
        Route.Pronunciation -> "Вимова"
        Route.WritingList -> "Письмо"
        is Route.Writing -> content.writingTasks[route.index].title
        Route.Tutor -> "ШІ-тренер"
        Route.Settings -> "Налаштування"
    }
}

/** Standard scrollable screen body with comfortable margins. */
@Composable
fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberKeptScroll()
    val past = with(LocalDensity.current) { TITLE_SCROLL.dp.toPx() }
    TrackTitle { scroll.value > past }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        content = content,
    )
}
