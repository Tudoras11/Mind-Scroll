package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity

@Composable
fun QuizSessionScreen(source: QuizSource, onClose: () -> Unit, onOpenLesson: (LessonRef) -> Unit, viewModel: QuizSessionViewModel = hiltViewModel()) {
    LaunchedEffect(source) { viewModel.open(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    QuizSessionContent(
        state = state,
        onAnswered = viewModel::onAnswered,
        onNext = viewModel::next,
        onRetry = viewModel::retryMistakes,
        onClose = onClose,
        intensity = rememberMotionIntensity(),
        onOpenLesson = onOpenLesson,
    )
}

@Composable
fun QuizSessionContent(
    state: QuizSessionState,
    onAnswered: (String, Boolean, Long) -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    intensity: MotionIntensity,
    onOpenLesson: (LessonRef) -> Unit = {},
) {
    val current = state.current
    AnimatedTopicTheme(current?.theme ?: DefaultTopicTheme, intensity) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when {
                state.loading -> Unit
                state.finished -> QuizResultScreen(state, onRetry, onClose, intensity)
                current == null -> Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.no_questions), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                    Button(onClose) { Text(stringResource(R.string.close)) }
                }
                else -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.question_n_of, state.index + 1, state.questions.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        LinearProgressIndicator(progress = { state.index.toFloat() / state.questions.size }, modifier = Modifier.fillMaxWidth())
                    }
                    val id = current.question.id
                    key(state.session, id) {
                        QuizCard(
                            current.question, current.theme, { correct, ms -> onAnswered(id, correct, ms) },
                            Modifier.weight(1f), label = current.topicLabel, intensity = intensity,
                            onOpenLesson = state.lessons[id]?.let { { onOpenLesson(it) } },
                        )
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
                        if (id in state.answers) {
                            Button(onNext) {
                                Text(stringResource(if (state.index == state.questions.lastIndex) R.string.see_result else R.string.next))
                            }
                        } else {
                            TextButton(onClose) { Text(stringResource(R.string.close)) }
                        }
                    }
                }
            }
        }
    }
}
