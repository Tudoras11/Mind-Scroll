package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.model.AnswerChecker
import ro.tudoras11.mindscroll.model.FillResult
import ro.tudoras11.mindscroll.model.Question

@Composable
internal fun FillContent(q: Question.Fill, exam: Boolean = false, report: (Boolean) -> Unit) {
    var input by rememberSaveable(q.id) { mutableStateOf("") }
    var submitted by rememberSaveable(q.id) { mutableStateOf(false) }
    val result = if (submitted) AnswerChecker.checkFill(input, q.answers) else null
    val submit = {
        if (!submitted && input.isNotBlank()) {
            if (!exam) submitted = true
            report(AnswerChecker.checkFill(input, q.answers) != FillResult.Wrong)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        q.hint?.let {
            Text(stringResource(R.string.hint, it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
        OutlinedTextField(
            input, { input = it },
            label = { Text(stringResource(R.string.your_answer)) },
            enabled = result == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth(),
        )
        if (result == null) Button(submit, enabled = input.isNotBlank()) { Text(stringResource(if (exam) R.string.answer else R.string.check)) }
        AnswerFeedback(
            verdict = when (result) {
                null -> null
                FillResult.Exact -> stringResource(R.string.correct)
                is FillResult.Tolerated -> stringResource(R.string.tolerated, result.canonical)
                FillResult.Wrong -> stringResource(R.string.correct_answer, q.answers.first())
            },
            correct = result != FillResult.Wrong,
            explanation = q.explanation,
        )
    }
}
