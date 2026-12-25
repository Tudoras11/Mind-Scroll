package ro.tudoras11.mindscroll.feature.quiz

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.designsystem.rememberHaptics
import ro.tudoras11.mindscroll.designsystem.MindMotion
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.ParticleBurst
import ro.tudoras11.mindscroll.designsystem.TopicTheme
import ro.tudoras11.mindscroll.model.Question

/**
 * Un quiz din feed. Se răspunde o singură dată; explicația apare după răspuns, iar feed-ul continuă la scroll.
 * [onOpenLesson] vine după un răspuns greșit, când cursul are un capitol despre el; răspunsul rămâne la întoarcere.
 * Cu [exam] nu arată nimic despre răspuns: nici verdict, nici vibrație, nici explicație.
 */
@Composable
fun QuizCard(
    question: Question,
    theme: TopicTheme,
    onAnswered: (correct: Boolean, latencyMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    intensity: MotionIntensity = MotionIntensity.FULL,
    onOpenLesson: (() -> Unit)? = null,
    exam: Boolean = false,
) {
    val haptics = rememberHaptics()
    // shortcut: latența se măsoară de la prima compunere (pager-ul poate compune pagina vecină mai devreme); de precizat dacă statisticile o cer.
    val shownAt = remember(question.id) { SystemClock.uptimeMillis() }
    var burst by remember(question.id) { mutableIntStateOf(0) }
    val shake = remember(question.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val report: (Boolean) -> Unit = { correct ->
        onAnswered(correct, SystemClock.uptimeMillis() - shownAt)
        if (exam) {
            // Verdictul vine abia în raport.
        } else if (correct) {
            haptics.correct()
            burst++
        } else {
            haptics.wrong()
            if (intensity != MotionIntensity.OFF) scope.launch { shake.animateTo(0f, MindMotion.shake) }
        }
    }
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Surface(
            Modifier.fillMaxSize().offset { IntOffset(shake.value.dp.roundToPx(), 0) },
            color = colors.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(label ?: stringResource(R.string.quiz), style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Text(question.prompt, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                when (question) {
                    is Question.Mcq -> McqContent(question, exam, report)
                    is Question.Fill -> FillContent(question, exam, report)
                    is Question.Order -> OrderContent(question, intensity, exam, report)
                }
                onOpenLesson?.let { OutlinedButton(it) { Text(stringResource(R.string.open_lesson)) } }
            }
        }
        ParticleBurst(burst, theme.particle, theme.colors.primary, Modifier.matchParentSize(), intensity)
    }
}
