package ro.tudoras11.mindscroll.feature.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import ro.tudoras11.mindscroll.model.roCount
import java.time.Duration
import kotlin.math.roundToInt

@Composable
fun ExamScreen(onClose: () -> Unit, onOpenLesson: (LessonRef) -> Unit, viewModel: ExamViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExamContent(
        state = state,
        onStart = viewModel::start,
        onAnswered = viewModel::onAnswered,
        onFinish = viewModel::finish,
        onRestart = viewModel::reset,
        onOpenLesson = onOpenLesson,
        onClose = onClose,
        intensity = rememberMotionIntensity(),
    )
}

/** Alegerea lungimii, apoi întrebările fără verdict, apoi raportul. */
@Composable
fun ExamContent(
    state: ExamState,
    onStart: (Int) -> Unit,
    onAnswered: (String, Boolean, Long) -> Unit,
    onFinish: () -> Unit,
    onRestart: () -> Unit,
    onOpenLesson: (LessonRef) -> Unit,
    onClose: () -> Unit,
    intensity: MotionIntensity,
) {
    val current = state.current
    AnimatedTopicTheme(current?.theme ?: DefaultTopicTheme, intensity) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when {
                state.loading -> Unit
                current != null -> ExamQuestion(state, current, onAnswered, onFinish, intensity)
                state.took != null -> ExamReport(state, state.took, onRestart, onOpenLesson, onClose)
                else -> ExamSetup(state, onStart, onClose)
            }
        }
    }
}

@Composable
private fun ExamSetup(state: ExamState, onStart: (Int) -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.exam_title), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        if (state.available == 0) {
            Text(stringResource(R.string.exam_no_questions), style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
        } else {
            Text(stringResource(R.string.exam_about), style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
            Text(
                stringResource(R.string.exam_modules, state.modules.joinToString(" · ")),
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.75f),
            )
            state.lengths.forEach { n ->
                Button({ onStart(n) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.exam_length, roCount(n, "întrebare", "întrebări"), examTime(n).minutesUp()))
                }
            }
        }
        TextButton(onClose) { Text(stringResource(R.string.close)) }
    }
}

@Composable
private fun ExamQuestion(
    state: ExamState,
    current: QuizQuestionUi,
    onAnswered: (String, Boolean, Long) -> Unit,
    onFinish: () -> Unit,
    intensity: MotionIntensity,
) {
    val colors = MaterialTheme.colorScheme
    val id = current.question.id
    var leaving by remember { mutableStateOf(false) }
    BackHandler { leaving = true }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val style = MaterialTheme.typography.labelLarge
                Text(stringResource(R.string.question_n_of, state.answers.size + 1, state.questions.size), style = style, color = colors.onBackground)
                Text(formatClock(state.remaining), style = style, color = colors.onBackground)
            }
            LinearProgressIndicator(progress = { state.answers.size.toFloat() / state.questions.size }, modifier = Modifier.fillMaxWidth())
        }
        key(id) {
            QuizCard(
                current.question, current.theme, { correct, ms -> onAnswered(id, correct, ms) },
                Modifier.weight(1f), label = stringResource(R.string.exam_title), intensity = intensity, exam = true,
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ leaving = true }) { Text(stringResource(R.string.exam_end)) }
            TextButton({ onAnswered(id, false, 0) }) { Text(stringResource(R.string.exam_do_not_know)) }
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text(stringResource(R.string.exam_end_title)) },
            text = { Text(stringResource(R.string.exam_end_text)) },
            confirmButton = { TextButton(onFinish) { Text(stringResource(R.string.exam_end_confirm)) } },
            dismissButton = { TextButton({ leaving = false }) { Text(stringResource(R.string.exam_continue)) } },
        )
    }
}

@Composable
private fun ExamReport(state: ExamState, took: Duration, onRestart: () -> Unit, onOpenLesson: (LessonRef) -> Unit, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val dim = colors.onBackground.copy(alpha = 0.75f)
    val total = state.questions.size
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.score, state.correct, total), style = type.displaySmall, color = colors.onBackground)
        Text(
            stringResource(R.string.exam_score_line, (100.0 * state.correct / total).roundToInt(), took.minutesUp(), examTime(total).minutesUp()),
            style = type.titleMedium, color = colors.onBackground,
        )
        val unanswered = total - state.answers.size
        if (unanswered > 0) Text(stringResource(R.string.exam_unanswered, unanswered), style = type.bodyMedium, color = dim)

        Text(stringResource(R.string.exam_by_module), style = type.titleMedium, color = colors.primary)
        state.byTopic.forEach {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(it.label, Modifier.weight(1f), style = type.bodyLarge, color = colors.onBackground)
                Text(stringResource(R.string.score, it.correct, it.total), style = type.bodyLarge, color = colors.onBackground)
            }
        }

        if (state.review.isNotEmpty()) {
            Text(stringResource(R.string.exam_review), style = type.titleMedium, color = colors.primary)
            state.review.forEach {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(it.lesson.title, style = type.bodyLarge, color = colors.onBackground)
                        Text(stringResource(R.string.exam_review_count, it.topicLabel, it.mistakes), style = type.bodySmall, color = dim)
                    }
                    OutlinedButton({ onOpenLesson(it.lesson) }) { Text(stringResource(R.string.open_lesson)) }
                }
            }
            Text(stringResource(R.string.exam_mistakes_hint), style = type.bodySmall, color = dim)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onRestart) { Text(stringResource(R.string.exam_again)) }
            OutlinedButton(onClose) { Text(stringResource(R.string.close)) }
        }
    }
}

/** Minute întregi, rotunjite în sus: 90 de secunde sunt „2 min”. */
private fun Duration.minutesUp(): Long = (seconds + 59) / 60

/** `41:20` sau `1:02:05`. */
private fun formatClock(d: Duration): String {
    val s = d.seconds.coerceAtLeast(0)
    val minutesAndSeconds = "%02d:%02d".format(s / 60 % 60, s % 60)
    return if (s >= 3600) "${s / 3600}:$minutesAndSeconds" else minutesAndSeconds
}
