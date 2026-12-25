package ro.tudoras11.mindscroll

import android.net.Uri
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.feature.feed.FeedScreen
import ro.tudoras11.mindscroll.feature.quiz.ExamScreen
import ro.tudoras11.mindscroll.feature.quiz.QuizSessionScreen
import ro.tudoras11.mindscroll.feature.quiz.QuizSource
import ro.tudoras11.mindscroll.feature.settings.AboutScreen
import ro.tudoras11.mindscroll.feature.settings.FlagsScreen
import ro.tudoras11.mindscroll.feature.settings.SettingsScreen
import ro.tudoras11.mindscroll.feature.settings.SettingsViewModel
import ro.tudoras11.mindscroll.feature.stats.MistakesScreen
import ro.tudoras11.mindscroll.feature.stats.StatsScreen
import ro.tudoras11.mindscroll.feature.stats.StatsViewModel
import ro.tudoras11.mindscroll.feature.topics.CourseScreen
import ro.tudoras11.mindscroll.feature.topics.TopicsScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Feed("feed", "Feed", Icons.Filled.Home),
    Quiz("quiz", "Quiz", Icons.Filled.PlayArrow),
    Topics("topics-graph", "Topicuri", Icons.Filled.List),
    Stats("stats-graph", "Statistici", Icons.Filled.DateRange),
    Settings("settings-graph", "Setări", Icons.Filled.Settings),
}

private const val COURSE = "course/{id}"
private const val LESSON = "lesson/{id}?chapter={chapter}"

/** „Vezi în curs”: peste ecranul curent, ca Înapoi să ducă la întrebarea de la care ai plecat. */
private fun NavController.openLesson(lesson: LessonRef) = navigate("lesson/${lesson.topicId}?chapter=${lesson.chapter}")

/** Tab-urile își păstrează starea când treci de la unul la altul; o lecție deschisă se închide, ca tab-ul să revină la întrebare. */
private fun NavController.openTab(route: String) {
    while (popBackStack(LESSON, inclusive = true)) Unit
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** ViewModel-ul graf-ului părinte, ca ecranele din același graf să-l împartă. */
@Composable
private inline fun <reified VM : androidx.lifecycle.ViewModel> NavController.graphViewModel(entry: NavBackStackEntry, graph: String): VM {
    val parent = remember(entry) { getBackStackEntry(graph) }
    return hiltViewModel(parent)
}

@Composable
fun MindScrollNavHost() {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    // Lecția nu are tab propriu: rămâne marcat cel din care a fost deschisă.
    val tabEntry = if (current?.destination?.route == LESSON) nav.previousBackStackEntry else current
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tabEntry?.destination?.hierarchy?.any { it.route == tab.route } == true,
                        onClick = { nav.openTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.Feed.route, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(Tab.Feed.route) { FeedScreen(onOpenSelector = { nav.openTab(Tab.Topics.route) }, onOpenLesson = nav::openLesson) }
            composable(Tab.Quiz.route) { QuizSessionScreen(QuizSource.Selection, onClose = { nav.popBackStack() }, onOpenLesson = nav::openLesson) }
            composable(LESSON) {
                CourseScreen(onBack = { nav.popBackStack() }, onOpenQuiz = { nav.navigate("topic-quiz/$it") })
            }
            navigation(startDestination = "topics", route = Tab.Topics.route) {
                composable("topics") { TopicsScreen(onOpenCourse = { nav.navigate("course/$it") }, onOpenExam = { nav.navigate("exam") }) }
                composable("exam") { ExamScreen(onClose = { nav.popBackStack() }, onOpenLesson = nav::openLesson) }
                composable(COURSE) {
                    CourseScreen(onBack = { nav.popBackStack() }, onOpenQuiz = { nav.navigate("topic-quiz/$it") })
                }
                composable("topic-quiz/{id}") { entry ->
                    QuizSessionScreen(
                        QuizSource.Topic(entry.arguments?.getString("id").orEmpty()),
                        // shortcut: întoarcerea din quiz sare peste curs (s-ar reîncărca de la început), înapoi la Topicuri; dintr-o lecție duce la capitolul ei.
                        onClose = { if (nav.previousBackStackEntry?.destination?.route == COURSE) nav.popBackStack("topics", inclusive = false) else nav.popBackStack() },
                        onOpenLesson = nav::openLesson,
                    )
                }
            }
            navigation(startDestination = "stats", route = Tab.Stats.route) {
                composable("stats") { entry ->
                    StatsScreen(onOpenMistakes = { nav.navigate("mistakes") }, viewModel = nav.graphViewModel<StatsViewModel>(entry, Tab.Stats.route))
                }
                composable("mistakes") { entry ->
                    MistakesScreen(
                        viewModel = nav.graphViewModel<StatsViewModel>(entry, Tab.Stats.route),
                        onRetry = { ids -> nav.navigate("retry?ids=" + Uri.encode(ids.joinToString(","))) },
                        onBack = { nav.popBackStack() },
                    )
                }
                composable("retry?ids={ids}") { entry ->
                    val ids = entry.arguments?.getString("ids").orEmpty().split(',').filter(String::isNotEmpty)
                    QuizSessionScreen(QuizSource.Mistakes(ids), onClose = { nav.popBackStack() }, onOpenLesson = nav::openLesson)
                }
            }
            navigation(startDestination = "settings", route = Tab.Settings.route) {
                composable("settings") { entry ->
                    SettingsScreen(
                        onOpenFlags = { nav.navigate("flags") },
                        onOpenAbout = { nav.navigate("about") },
                        viewModel = nav.graphViewModel<SettingsViewModel>(entry, Tab.Settings.route),
                    )
                }
                composable("flags") { entry -> FlagsScreen(nav.graphViewModel<SettingsViewModel>(entry, Tab.Settings.route), onBack = { nav.popBackStack() }) }
                composable("about") { entry -> AboutScreen(nav.graphViewModel<SettingsViewModel>(entry, Tab.Settings.route), onBack = { nav.popBackStack() }) }
            }
        }
    }
}
