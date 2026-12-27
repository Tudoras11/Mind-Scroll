package ro.tudoras11.mindscroll.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.StatsPrefs
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.data.themeSpec
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.TopicTheme
import ro.tudoras11.mindscroll.designsystem.toTopicTheme
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.model.resolve
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.FeedComposer
import ro.tudoras11.mindscroll.srs.FeedConfig
import ro.tudoras11.mindscroll.srs.FeedItem
import ro.tudoras11.mindscroll.srs.FeedSession
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ReviewEvent
import ro.tudoras11.mindscroll.srs.StatsCalculator
import ro.tudoras11.mindscroll.sync.ContentSyncer
import ro.tudoras11.mindscroll.sync.SyncPrefs
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.random.Random

data class TopicUi(val id: String, val title: String, val emoji: String, val theme: TopicTheme)

data class FeedCardUi(
    val key: Long,
    val item: FeedItem,
    val topic: TopicUi? = null,
    val fact: Fact? = null,
    val question: Question? = null,
    /** Fapt cu progres salvat când a intrat în feed: cardul îl verifică, nu îl prezintă. */
    val seen: Boolean = false,
    /** După un răspuns greșit: capitolul care îl explică. */
    val lesson: LessonRef? = null,
)

data class DailyProgress(val done: Int = 0, val goal: Int = 20, val streak: Int = 0)

data class FeedUiState(
    val items: List<FeedCardUi> = emptyList(),
    val daily: DailyProgress = DailyProgress(),
    val combo: Int = 0,
    /** Crește o dată pe zi, când obiectivul zilnic e atins. */
    val goalCelebration: Int = 0,
    val emptySelection: Boolean = false,
    val lastSyncAt: Instant? = null,
    val refreshing: Boolean = false,
    val loading: Boolean = true,
    /** Crește când se schimbă selecția: feed-ul o ia de la capăt. */
    val generation: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FeedViewModel @Inject constructor(
    private val study: StudyRepository,
    selection: SelectionRepository,
    private val syncer: ContentSyncer,
    syncPrefs: SyncPrefs,
    private val statsPrefs: StatsPrefs,
    private val clock: Clock,
) : ViewModel() {
    private val composer = FeedComposer(FeedConfig(), Random.Default)
    private val mutex = Mutex()
    private var session = FeedSession()
    private var candidates = emptyList<Candidate>()
    private var topics = emptyMap<String, TopicUi>()
    private var selected = emptySet<String>()
    private var shownSelection: Selection? = null
    private var page = 0
    /** Pornește mereu din alt loc: cu aceleași chei, un card nou ar primi răspunsul salvat înainte de repornire. */
    private var nextKey = System.nanoTime()

    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(selection.selection, study.topics, ::Pair).flatMapLatest { (sel, entities) ->
                topics = entities.associate { it.id to it.toUi() }
                val ids = sel.resolve(entities.map { it.id to it.domainId })
                if (ids.isEmpty()) flowOf(Triple(sel, ids, emptyList())) else study.candidates(ids).map { Triple(sel, ids, it) }
            }.collect { (sel, ids, list) -> mutex.withLock { onCandidates(sel, ids, list) } }
        }
        viewModelScope.launch { syncPrefs.lastSyncAt.collect { t -> _state.update { it.copy(lastSyncAt = t) } } }
        viewModelScope.launch {
            var celebrated: LocalDate? = null
            // Tot istoricul, la fiecare răspuns: nu pe firul care desenează.
            val counts = study.reviews.map { log ->
                StatsCalculator.dailyCounts(log.map { ReviewEvent(it.itemId, it.topicId, it.at, it.grade) }, ZoneId.systemDefault())
            }.flowOn(Dispatchers.Default)
            combine(counts, statsPrefs.dailyGoal, statsPrefs.goalCelebratedOn, ::Triple).collect { (daily, goal, celebratedOn) ->
                // Ziua se recalculează la fiecare emisie, deci trecerea peste miezul nopții se vede la primul card al zilei.
                val today = LocalDate.now(clock.withZone(ZoneId.systemDefault()))
                val done = daily[today] ?: 0
                val celebrate = done >= goal && celebratedOn != today && celebrated != today
                if (celebrate) celebrated = today
                _state.update {
                    it.copy(
                        daily = DailyProgress(done, goal, StatsCalculator.streak(daily, goal, today)),
                        goalCelebration = it.goalCelebration + if (celebrate) 1 else 0,
                    )
                }
                // Direct, nu în launch: un launch imbricat rămânea uneori nerulat (test agățat în CI).
                if (celebrate) statsPrefs.markGoalCelebrated(today)
            }
        }
    }

    fun onPageChanged(index: Int) {
        page = index
        viewModelScope.launch { mutex.withLock { fill() } }
    }

    fun onKnew(itemId: String) = grade(itemId, Grade.KNEW_FACT, null)

    fun onNew(itemId: String) = grade(itemId, Grade.NEW_FACT, null)

    /** La revedere: faptul uitat revine și în sesiunea asta, ca o întrebare greșită. */
    fun onForgot(itemId: String) {
        viewModelScope.launch { mutex.withLock { composer.recordWrong(session, itemId) } }
        grade(itemId, Grade.FORGOT_FACT, null)
    }

    fun onAnswered(itemId: String, correct: Boolean, latencyMs: Long) {
        _state.update { it.copy(combo = if (correct) it.combo + 1 else 0) }
        if (!correct) viewModelScope.launch {
            mutex.withLock {
                composer.recordWrong(session, itemId)
                attachLesson(itemId)
            }
        }
        grade(itemId, if (correct) Grade.CORRECT else Grade.WRONG, latencyMs)
    }

    private suspend fun attachLesson(questionId: String) {
        val card = _state.value.items.firstOrNull { it.question?.id == questionId } ?: return
        val lesson = study.lesson((card.item as FeedItem.Quiz).topicId, card.question!!.factIds) ?: return
        _state.update { s -> s.copy(items = s.items.map { if (it.question?.id == questionId) it.copy(lesson = lesson) else it }) }
    }

    fun onFlag(itemId: String, note: String?) {
        viewModelScope.launch { study.flag(itemId, note?.takeIf { it.isNotBlank() }) }
    }

    /** Erorile de rețea nu ajung în UI: `sync()` nu aruncă. */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            syncer.sync()
            _state.update { it.copy(refreshing = false) }
        }
    }

    private fun grade(itemId: String, grade: Grade, latencyMs: Long?) {
        val topicId = _state.value.items.firstNotNullOfOrNull { card ->
            when (val item = card.item) {
                is FeedItem.Fact -> item.topicId.takeIf { item.itemId == itemId }
                is FeedItem.Quiz -> item.topicId.takeIf { item.itemId == itemId }
                else -> null
            }
        } ?: return
        viewModelScope.launch { study.grade(itemId, topicId, grade, latencyMs, clock.instant()) }
    }

    private suspend fun onCandidates(selection: Selection, ids: Set<String>, list: List<Candidate>) {
        candidates = list
        // Aceeași alegere, cu un topic adus între timp de sync: intră în feed din mers, fără să-l ia de la capăt.
        val joined = selection == shownSelection && selected.isNotEmpty() && ids.containsAll(selected)
        val changed = shownSelection == null || ids != selected
        shownSelection = selection
        selected = ids
        if (changed && !joined) {
            session = FeedSession()
            page = 0
            _state.update {
                it.copy(items = emptyList(), emptySelection = ids.isEmpty(), loading = false, generation = it.generation + 1)
            }
        }
        if (ids.isNotEmpty()) fill()
    }

    /** Ține mereu [AHEAD] carduri pregătite după pagina curentă. */
    private suspend fun fill() {
        var items = _state.value.items
        if (items.singleOrNull()?.item == FeedItem.Empty && candidates.isNotEmpty()) items = emptyList()
        // Obiectivul zilnic e și pragul de restanțe peste care nu mai vin carduri noi.
        val goal = statsPrefs.dailyGoal.first()
        while (items.size < page + 1 + AHEAD) {
            val item = composer.next(clock.instant(), candidates, session, maxDue = goal)
            if (item == FeedItem.Empty) {
                if (items.isEmpty()) items = listOf(FeedCardUi(nextKey++, item))
                break
            }
            val card = card(item)
            composer.record(session, item, hasDiagram = card?.fact?.diagram != null)
            card?.let { items = items + it }
        }
        _state.update { it.copy(items = items, loading = false) }
    }

    /** `null` dacă itemul a dispărut între timp (conținut reimportat). */
    private suspend fun card(item: FeedItem): FeedCardUi? = when (item) {
        is FeedItem.Fact -> runCatching { study.fact(item.itemId) }.getOrNull()
            ?.let { fact ->
                val seen = candidates.any { it.itemId == item.itemId && it.state != null }
                FeedCardUi(nextKey++, item, topics[item.topicId], fact = fact, seen = seen)
            }
        is FeedItem.Quiz -> runCatching { study.question(item.itemId) }.getOrNull()
            ?.let { FeedCardUi(nextKey++, item, topics[item.topicId], question = it) }
        else -> FeedCardUi(nextKey++, item)
    }

    private fun TopicEntity.toUi() = TopicUi(id, title, emoji, themeSpec()?.toTopicTheme() ?: DefaultTopicTheme)

    private companion object {
        const val AHEAD = 3
    }
}
