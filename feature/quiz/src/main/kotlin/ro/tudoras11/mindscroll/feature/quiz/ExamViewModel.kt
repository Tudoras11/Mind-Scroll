package ro.tudoras11.mindscroll.feature.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.model.EXAM_DOMAIN
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import kotlin.random.Random

private val LENGTHS = listOf(20, 50, 100)

/** 100 de întrebări în 120 de minute, durata oficială ENCOR. Numărul oficial de întrebări nu e publicat. */
private const val SECONDS_PER_QUESTION = 72L

internal fun examTime(questions: Int): Duration = Duration.ofSeconds(SECONDS_PER_QUESTION * questions)

/** [n] întrebări trase la sorți, la fel de multe din fiecare topic; ce nu are un topic mic se ia din celelalte. */
internal fun pickExam(candidates: List<Candidate>, n: Int, random: Random): List<Candidate> {
    val byTopic = candidates.filter { it.kind == ItemKind.QUESTION }.groupBy { it.topicId }.values.map { it.shuffled(random) }.shuffled(random)
    val rounds = byTopic.maxOfOrNull { it.size } ?: 0
    return (0 until rounds).flatMap { i -> byTopic.mapNotNull { it.getOrNull(i) } }.take(n).shuffled(random)
}

/** Un capitol de reluat și câte greșeli duc la el. */
data class ExamReview(val lesson: LessonRef, val topicLabel: String, val mistakes: Int)

data class ExamState(
    val loading: Boolean = true,
    /** Modulele din care se trag întrebările și câte întrebări au cu totul. */
    val modules: List<String> = emptyList(),
    val available: Int = 0,
    val questions: List<QuizQuestionUi> = emptyList(),
    /** id întrebare → corect; „Nu știu” e greșit. Fără întrebările la care n-ai ajuns. */
    val answers: Map<String, Boolean> = emptyMap(),
    val remaining: Duration = Duration.ZERO,
    /** Cât a durat; `null` cât timp examenul e în curs. */
    val took: Duration? = null,
    val review: List<ExamReview> = emptyList(),
) {
    val lengths: List<Int> get() = LENGTHS.filter { it <= available }.ifEmpty { listOf(available) }
    val current: QuizQuestionUi? get() = if (took != null) null else questions.firstOrNull { it.question.id !in answers }
    val correct: Int get() = answers.values.count { it }

    /** De la modulul cel mai slab. */
    val byTopic: List<TopicScore>
        get() = questions.groupBy { it.topicLabel }
            .map { (label, qs) -> TopicScore(label, qs.count { answers[it.question.id] == true }, qs.size) }
            .sortedBy { it.correct.toDouble() / it.total }
}

/** Examenul în curs stă și în [SavedStateHandle]: Android poate închide aplicația cât timp e în fundal. */
@HiltViewModel
class ExamViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val study: StudyRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(ExamState())
    val state: StateFlow<ExamState> = _state.asStateFlow()

    private var topics = emptyList<TopicEntity>()
    private var pool = emptyList<Candidate>()
    private var timer: Job? = null

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            topics = study.topics.first().filter { it.domainId == EXAM_DOMAIN }
            pool = if (topics.isEmpty()) emptyList() else study.candidates(topics.map { it.id }.toSet()).first().filter { it.kind == ItemKind.QUESTION }
            val withQuestions = pool.map { it.topicId }.toSet()
            val setup = ExamState(loading = false, modules = topics.filter { it.id in withQuestions }.map { it.label() }, available = pool.size)
            val ids = savedState.get<ArrayList<String>>(IDS)
            if (ids == null) {
                _state.value = setup
                return@launch
            }
            val byId = pool.associateBy { it.itemId }
            val resumed = setup.copy(
                questions = study.questionsUi(ids.mapNotNull(byId::get), topics),
                answers = savedState.get<HashMap<String, Boolean>>(ANSWERS).orEmpty(),
                took = savedState.get<Long>(TOOK)?.let(Duration::ofMillis),
            )
            if (resumed.took == null) run(resumed) else report(resumed)
        }
    }

    fun start(length: Int) {
        val setup = _state.value
        if (setup.loading || setup.questions.isNotEmpty()) return
        _state.value = setup.copy(loading = true)
        viewModelScope.launch {
            val questions = study.questionsUi(pickExam(pool, length, Random.Default), topics)
            savedState[IDS] = ArrayList(questions.map { it.question.id })
            savedState[STARTED_AT] = clock.millis()
            run(setup.copy(questions = questions))
        }
    }

    /** Timpul merge după ceas, nu după [delay]: cu ecranul stins, corutina poate dormi. */
    private fun run(exam: ExamState) {
        _state.value = exam.copy(remaining = remaining(exam))
        timer = viewModelScope.launch {
            while (true) {
                val left = remaining(exam)
                if (left <= Duration.ZERO) break
                _state.update { it.copy(remaining = left) }
                delay(1_000)
            }
            finish()
        }
    }

    private fun elapsed() = Duration.ofMillis(clock.millis() - checkNotNull(savedState.get<Long>(STARTED_AT)))

    private fun remaining(exam: ExamState): Duration = examTime(exam.questions.size) - elapsed()

    fun onAnswered(questionId: String, correct: Boolean, latencyMs: Long) {
        val s = _state.value
        val q = s.current?.takeIf { it.question.id == questionId } ?: return
        if (remaining(s) <= Duration.ZERO) return finish()
        val answers = s.answers + (questionId to correct)
        savedState[ANSWERS] = HashMap(answers)
        _state.update { it.copy(answers = answers) }
        viewModelScope.launch { study.grade(questionId, q.topicId, if (correct) Grade.CORRECT else Grade.WRONG, latencyMs, clock.instant()) }
        if (answers.size == s.questions.size) finish()
    }

    /** La ultimul răspuns, la expirarea timpului sau când renunți. */
    fun finish() {
        val s = _state.value
        if (s.questions.isEmpty() || s.took != null) return
        timer?.cancel()
        val took = elapsed().coerceIn(Duration.ZERO, examTime(s.questions.size))
        savedState[TOOK] = took.toMillis()
        report(s.copy(took = took))
    }

    private fun report(exam: ExamState) {
        _state.value = exam
        viewModelScope.launch {
            val review = exam.questions.filter { exam.answers[it.question.id] == false }
                .mapNotNull { q -> study.lesson(q.topicId, q.question.factIds)?.let { it to q.topicLabel } }
                .groupingBy { it }.eachCount()
                .map { (chapter, n) -> ExamReview(chapter.first, chapter.second, n) }
                .sortedByDescending { it.mistakes }
            _state.update { it.copy(review = review) }
        }
    }

    /** „Altă simulare”: înapoi la alegerea lungimii. */
    fun reset() {
        timer?.cancel()
        listOf(IDS, STARTED_AT, ANSWERS, TOOK).forEach { savedState.remove<Any>(it) }
        _state.value = ExamState()
        load()
    }

    private companion object {
        const val IDS = "exam_ids"
        const val STARTED_AT = "exam_started_at"
        const val ANSWERS = "exam_answers"
        const val TOOK = "exam_took"
    }
}
