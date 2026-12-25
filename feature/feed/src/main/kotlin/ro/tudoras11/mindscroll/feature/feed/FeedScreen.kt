package ro.tudoras11.mindscroll.feature.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.rememberHaptics
import ro.tudoras11.mindscroll.designsystem.MindMotion
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.ParticleBurst
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity
import ro.tudoras11.mindscroll.feature.quiz.QuizCard
import ro.tudoras11.mindscroll.srs.FeedItem

@Composable
fun FeedScreen(onOpenSelector: () -> Unit, onOpenLesson: (LessonRef) -> Unit, viewModel: FeedViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FeedContent(
        state = state,
        onKnew = viewModel::onKnew,
        onNew = viewModel::onNew,
        onForgot = viewModel::onForgot,
        onFlag = viewModel::onFlag,
        onAnswered = viewModel::onAnswered,
        onPageChanged = viewModel::onPageChanged,
        onRefresh = viewModel::refresh,
        onOpenSelector = onOpenSelector,
        intensity = rememberMotionIntensity(),
        onOpenLesson = onOpenLesson,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedContent(
    state: FeedUiState,
    onKnew: (String) -> Unit,
    onNew: (String) -> Unit,
    onForgot: (String) -> Unit,
    onFlag: (String, String?) -> Unit,
    onAnswered: (String, Boolean, Long) -> Unit,
    onPageChanged: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenSelector: () -> Unit,
    intensity: MotionIntensity,
    onOpenLesson: (LessonRef) -> Unit = {},
) = key(state.generation) {
    val pager = rememberPagerState { state.items.size }
    val scope = rememberCoroutineScope()
    var flagging by remember { mutableStateOf<String?>(null) }
    val restingPage by rememberRestingPage(pager)
    val cardScroll = rememberCardScrollConnection(pager)
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect(onPageChanged) }
    val theme = state.items.getOrNull(pager.currentPage)?.topic?.theme ?: DefaultTopicTheme

    AnimatedTopicTheme(theme, intensity) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            FeedHeader(state.daily, state.combo, state.lastSyncAt, intensity = intensity)
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.weight(1f)) {
                when {
                    state.emptySelection -> EmptySelection(onOpenSelector)
                    state.items.isEmpty() -> Box(Modifier.fillMaxSize())
                    else -> VerticalPager(
                        state = pager,
                        key = { state.items[it].key },
                        flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = MindMotion.cardSpring),
                        pageNestedScrollConnection = cardScroll,
                        modifier = Modifier.fillMaxSize().countGestures(cardScroll),
                    ) { page ->
                        val card = state.items[page]
                        val advance: () -> Unit = { scope.launch { pager.animateScrollToPage(page + 1, animationSpec = MindMotion.cardSpring) } }
                        when (val item = card.item) {
                            is FeedItem.Fact -> FactCard(
                                fact = card.fact!!,
                                topic = card.topic,
                                seen = card.seen,
                                onKnew = { onKnew(item.itemId); advance() },
                                onNew = { onNew(item.itemId); advance() },
                                onForgot = { onForgot(item.itemId); advance() },
                                onLongPress = { flagging = item.itemId },
                                active = restingPage == page,
                                intensity = intensity,
                            )
                            is FeedItem.Quiz -> QuizCard(
                                question = card.question!!,
                                theme = card.topic?.theme ?: DefaultTopicTheme,
                                onAnswered = { correct, ms -> onAnswered(item.itemId, correct, ms) },
                                label = card.topic?.let { "${it.emoji}  ${it.title}" },
                                intensity = intensity,
                                onOpenLesson = card.lesson?.let { { onOpenLesson(it) } },
                            )
                            FeedItem.AllCaughtUp -> AllCaughtUpCard()
                            FeedItem.Empty -> MessageCard("📭", stringResource(R.string.nothing_yet))
                        }
                    }
                }
            }
        }
        val haptics = rememberHaptics()
        LaunchedEffect(state.goalCelebration) { if (state.goalCelebration > 0) haptics.celebrate() }
        ParticleBurst(state.goalCelebration, theme.particle, MaterialTheme.colorScheme.primary, Modifier.fillMaxSize(), intensity)
        flagging?.let { id ->
            FlagSheet(onDismiss = { flagging = null }, onSubmit = { note -> onFlag(id, note); flagging = null })
        }
    }
}

@Composable
private fun EmptySelection(onOpenSelector: () -> Unit) {
    // Scrollabil, ca pull-to-refresh să meargă și aici.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.empty_selection), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Button(onOpenSelector) { Text(stringResource(R.string.choose_topics)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlagSheet(onDismiss: () -> Unit, onSubmit: (String?) -> Unit) {
    var note by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.flag_card), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.flag_hint), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.flag_note)) }, modifier = Modifier.fillMaxWidth())
            Button({ onSubmit(note.trim().ifEmpty { null }) }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.flag_submit)) }
        }
    }
}
