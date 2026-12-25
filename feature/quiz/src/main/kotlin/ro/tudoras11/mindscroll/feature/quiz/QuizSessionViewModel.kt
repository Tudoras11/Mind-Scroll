package ro.tudoras11.mindscroll.feature.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.data.themeSpec
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.TopicTheme
import ro.tudoras11.mindscroll.designsystem.toTopicTheme
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.resolve
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.seenFactIds
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

sealed interface QuizSource {
    data object Selection : QuizSource
    data class Mistakes(val ids: List<String>) : QuizSource
    /** Din „Exersează în Quiz” al unui curs. */
    data class Topic(val id: String) : QuizSource
}

data class QuizQuestionUi(val question: Question, val topicId: String, val topicLabel: String, val theme: TopicTheme)

data class TopicScore(val label: String, val correct: Int, val total: Int)

data class QuizSessionState(
    val questions: List<QuizQuestionUi> = emptyList(),
    val index: Int = 0,
    /** id întrebare → corect */
    val answers: Map<String, Boolean> = emptyMap(),
    val loading: Boolean = true,
    /** id întrebare greșită → capitolul care o explică */
    val lessons: Map<String, LessonRef> = emptyMap(),
    /** Alta la fiecare sesiune: răspunsurile salvate de ecran nu trec într-una nouă. */
    val session: Long = 0,
) {
    val current: QuizQuestionUi? get() = questions.getOrNull(index)
    val finished: Boolean get() = !loading && questions.isNotEmpty() && index >= questions.size
    val correct: Int get() = answers.values.count { it }
    val mistakes: List<String> get() = questions.map { it.question.id }.filter { answers[it] == false }
    val byTopic: List<TopicScore>
        get() = questions.groupBy { it.topicLabel }.map { (label, qs) -> TopicScore(label, qs.count { answers[it.question.id] == true }, qs.size) }
    val celebrate: Boolean get() = questions.isNotEmpty() && correct * 5 >= questions.size * 4
}

internal fun TopicEntity.label() = "$emoji  $title"

/** Întrebările alese, cu topicul și tema lor; cele dispărute între timp din conținut lipsesc. */
internal suspend fun StudyRepository.questionsUi(picked: List<Candidate>, topics: List<TopicEntity>): List<QuizQuestionUi> {
    val topicById = topics.associateBy { it.id }
    return picked.mapNotNull { c ->
        val q = runCatching { question(c.itemId) }.getOrNull() ?: return@mapNotNull null
        val t = topicById[c.topicId]
        QuizQuestionUi(q, c.topicId, t?.label().orEmpty(), t?.themeSpec()?.toTopicTheme() ?: DefaultTopicTheme)
    }
}

/** Întâi cele scadente (cele mai întârziate primele), apoi cele noi (întâi cele despre fapte văzute, în ordinea primită), apoi cele mai slabe (ease mic). */
internal fun pickQuestions(now: Instant, candidates: List<Candidate>, n: Int): List<Candidate> {
    val qs = candidates.filter { it.kind == ItemKind.QUESTION }
    val due = qs.filter { it.state?.dueAt?.let { d -> d <= now } == true }.sortedBy { it.state!!.dueAt }
    val seen = candidates.seenFactIds()
    val new = qs.filter { it.state == null }.sortedBy { q -> q.linkedFactIds.none { it in seen } }
    val rest = (qs - due.toSet() - new.toSet()).sortedWith(compareBy({ it.state!!.ease }, { -it.state!!.lapses }))
    return (due + new + rest).take(n)
}

@HiltViewModel
class QuizSessionViewModel @Inject constructor(
    private val study: StudyRepository,
    private val selection: SelectionRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(QuizSessionState())
    val state: StateFlow<QuizSessionState> = _state.asStateFlow()
    private var opened = false

    /** O singură dată per ViewModel, ca rotirea ecranului să nu repornească sesiunea. */
    fun open(source: QuizSource) {
        if (opened) return
        opened = true
        load(source)
    }

    fun retryMistakes() = load(QuizSource.Mistakes(_state.value.mistakes))

    fun onAnswered(questionId: String, correct: Boolean, latencyMs: Long) {
        val q = _state.value.questions.firstOrNull { it.question.id == questionId } ?: return
        if (questionId in _state.value.answers) return
        _state.update { it.copy(answers = it.answers + (questionId to correct)) }
        viewModelScope.launch { study.grade(questionId, q.topicId, if (correct) Grade.CORRECT else Grade.WRONG, latencyMs, clock.instant()) }
        if (!correct) viewModelScope.launch {
            val lesson = study.lesson(q.topicId, q.question.factIds) ?: return@launch
            _state.update { it.copy(lessons = it.lessons + (questionId to lesson)) }
        }
    }

    fun next() = _state.update { it.copy(index = it.index + 1) }

    private fun load(source: QuizSource) {
        _state.value = QuizSessionState()
        viewModelScope.launch {
            val topics = study.topics.first()
            val ids = when (source) {
                QuizSource.Selection -> selection.selection.first().resolve(topics.map { it.id to it.domainId })
                is QuizSource.Mistakes -> topics.map { it.id }.toSet()
                is QuizSource.Topic -> setOf(source.id)
            }
            val candidates = if (ids.isEmpty()) emptyList() else study.candidates(ids).first()
            val picked = when (source) {
                QuizSource.Selection, is QuizSource.Topic -> pickQuestions(clock.instant(), candidates, SESSION_SIZE)
                // Doar cele încă active; întrebările șterse din conținut dispar.
                is QuizSource.Mistakes -> candidates.filter { it.kind == ItemKind.QUESTION }.associateBy { it.itemId }
                    .let { byId -> source.ids.distinct().mapNotNull(byId::get) }
            }
            _state.value = QuizSessionState(study.questionsUi(picked, topics), loading = false, session = System.nanoTime())
        }
    }

    private companion object {
        const val SESSION_SIZE = 10
    }
}
