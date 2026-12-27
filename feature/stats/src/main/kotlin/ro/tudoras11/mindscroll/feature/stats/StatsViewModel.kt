package ro.tudoras11.mindscroll.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import ro.tudoras11.mindscroll.data.StatsPrefs
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.MasteryLevel
import ro.tudoras11.mindscroll.srs.Retention
import ro.tudoras11.mindscroll.srs.RetentionTrend
import ro.tudoras11.mindscroll.srs.ReviewEvent
import ro.tudoras11.mindscroll.srs.StatsCalculator
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TopicStatsUi(
    val id: String,
    val emoji: String,
    val title: String,
    val level: MasteryLevel,
    val mastery: Double,
    val accuracy: Double?,
    val seen: Int,
    val total: Int,
    val lastSession: Instant?,
    /** Nivelul a crescut de la ultima vizită pe ecran. */
    val leveledUp: Boolean,
)

data class MistakeUi(val id: String, val topicLabel: String, val prompt: String)

data class StatsUiState(
    val streak: Int,
    val goal: Int,
    val totalTimeMs: Long,
    /** 84 de zile, cea mai veche prima; valoarea = carduri în ziua aceea. */
    val heatmap: List<Int>,
    val topics: List<TopicStatsUi>,
    val mistakes: List<MistakeUi>,
    val retention: RetentionTrend = RetentionTrend(Retention(0, 0), Retention(0, 0)),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val study: StudyRepository,
    private val prefs: StatsPrefs,
    private val clock: Clock,
) : ViewModel() {
    private val candidates = study.topics.flatMapLatest { ts ->
        if (ts.isEmpty()) flowOf(emptyList()) else study.candidates(ts.map { it.id }.toSet())
    }

    val state: StateFlow<StatsUiState?> = flow {
        // Nivelurile văzute se citesc o dată: animația de level-up ține cât ecranul e deschis.
        val seen = prefs.seenLevels.first()
        emitAll(
            combine(study.topics, candidates, study.reviews, prefs.dailyGoal) { topics, cands, log, goal ->
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(clock.withZone(zone))
                val events = log.map { ReviewEvent(it.itemId, it.topicId, it.at, it.grade) }
                val daily = StatsCalculator.dailyCounts(events, zone)
                val candsByTopic = cands.groupBy { it.topicId }
                val eventsByTopic = events.groupBy { it.topicId }
                val topicStats = topics.map { t ->
                    val cs = candsByTopic[t.id].orEmpty()
                    val ev = eventsByTopic[t.id].orEmpty()
                    val mastery = StatsCalculator.mastery(cs.map { it.state })
                    val level = StatsCalculator.level(mastery)
                    TopicStatsUi(
                        t.id, t.emoji, t.title, level, mastery, StatsCalculator.accuracy(ev),
                        cs.count { it.state != null }, cs.size, ev.maxOfOrNull { it.at },
                        leveledUp = seen[t.id]?.let { level > it } ?: false,
                    )
                }
                val active = cands.filter { it.kind == ItemKind.QUESTION }.map { it.itemId }.toSet()
                val labels = topics.associate { it.id to "${it.emoji}  ${it.title}" }
                val mistakes = StatsCalculator.mistakes(events).filter { it in active }.mapNotNull { id ->
                    val q = runCatching { study.question(id) }.getOrNull() ?: return@mapNotNull null
                    MistakeUi(id, labels[cands.first { it.itemId == id }.topicId].orEmpty(), q.prompt)
                }
                StatsUiState(
                    streak = StatsCalculator.streak(daily, goal, today),
                    goal = goal,
                    totalTimeMs = log.sumOf { it.latencyMs ?: 0L },
                    heatmap = (HEATMAP_DAYS - 1 downTo 0).map { daily[today.minusDays(it.toLong())] ?: 0 },
                    topics = topicStats,
                    mistakes = mistakes,
                    retention = StatsCalculator.retention(events, clock.instant()),
                )
            },
        )
    }.flowOn(Dispatchers.Default).onEach { s ->
        val levels = s.topics.associate { it.id to it.level }
        if (levels != lastSaved) {
            lastSaved = levels
            prefs.setSeenLevels(levels)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var lastSaved: Map<String, MasteryLevel>? = null

    private companion object {
        const val HEATMAP_DAYS = 84
    }
}
