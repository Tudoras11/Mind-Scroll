package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.model.AnswerChecker
import ro.tudoras11.mindscroll.model.Question

/** O singură variantă corectă: răspunde la atingere. Mai multe: bifezi, apoi „Verifică”. La examen alegi, te poți răzgândi și confirmi. */
@Composable
internal fun McqContent(q: Question.Mcq, exam: Boolean = false, report: (Boolean) -> Unit) {
    val order = rememberSaveable(q.id) { q.options.indices.shuffled() }
    var chosen by rememberSaveable(q.id) { mutableStateOf(emptySet<Int>()) }
    var answered by rememberSaveable(q.id) { mutableStateOf<Boolean?>(null) }
    val multi = q.correct.size > 1
    val submit = { sel: Set<Int> ->
        val ok = AnswerChecker.checkMcq(sel, q.correct)
        if (!exam) answered = ok
        report(ok)
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        order.forEach { i ->
            val picked = i in chosen
            val mark = when {
                answered == null -> null
                i in q.correct -> "✓"
                picked -> "✗"
                else -> null
            }
            val bg = when (mark) {
                "✓" -> colors.primary.copy(alpha = 0.25f)
                "✗" -> colors.error.copy(alpha = 0.25f)
                else -> colors.onSurface.copy(alpha = if (picked) 0.16f else 0.06f)
            }
            Row(
                Modifier.fillMaxWidth().clip(shape).background(bg)
                    .selectable(picked, enabled = answered == null, role = if (multi) Role.Checkbox else Role.RadioButton) {
                        if (multi) {
                            chosen = if (picked) chosen - i else chosen + i
                        } else {
                            chosen = setOf(i)
                            if (!exam) submit(chosen)
                        }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(q.options[i], Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                if (mark != null) Text(mark, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            }
        }
        if ((multi || exam) && answered == null) {
            Button({ submit(chosen) }, enabled = chosen.isNotEmpty()) { Text(stringResource(if (exam) R.string.answer else R.string.check)) }
        }
        AnswerFeedback(
            verdict = answered?.let { stringResource(if (it) R.string.correct else R.string.wrong) },
            correct = answered == true,
            explanation = q.explanation,
        )
    }
}
