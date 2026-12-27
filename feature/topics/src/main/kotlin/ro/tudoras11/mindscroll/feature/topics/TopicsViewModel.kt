package ro.tudoras11.mindscroll.feature.topics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.db.DomainEntity
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.model.TriState
import ro.tudoras11.mindscroll.model.domainState
import ro.tudoras11.mindscroll.model.resolve
import ro.tudoras11.mindscroll.srs.StatsCalculator
import ro.tudoras11.mindscroll.sync.SyncPrefs
import java.time.Clock
import javax.inject.Inject
import kotlin.math.roundToInt

data class TopicRowUi(
    val id: String,
    val title: String,
    val subtitle: String?,
    val emoji: String,
    val selected: Boolean,
    val due: Int,
    val isNew: Boolean,
    /** Procent, din `StatsCalculator.mastery`. */
    val mastery: Int = 0,
    val hasCourse: Boolean = false,
)

data class DomainRowUi(val id: String, val name: String, val emoji: String, val state: TriState, val topics: List<TopicRowUi>)

data class TopicsUiState(
    val all: Boolean,
    val domains: List<DomainRowUi>,
    val unsupported: List<String>,
) {
    /** Doar domeniile cu topicuri: bifarea tuturor trebuie să însemne „Toate”. */
    val allDomains: Set<String> get() = domains.map { it.id }.toSet()
}

fun topicsUiState(
    selection: Selection,
    domains: List<DomainEntity>,
    topics: List<TopicEntity>,
    due: Map<String, Int>,
    newTopics: Set<String>,
    unsupported: List<String>,
    mastery: Map<String, Double> = emptyMap(),
    courses: Set<String> = emptySet(),
): TopicsUiState {
    val selected = selection.resolve(topics.map { it.id to it.domainId })
    val rows = domains.mapNotNull { d ->
        val ts = topics.filter { it.domainId == d.id }.ifEmpty { return@mapNotNull null }
        DomainRowUi(
            d.id, d.name, d.emoji, selection.domainState(d.id, ts.map { it.id }),
            ts.map { TopicRowUi(it.id, it.title, it.subtitle, it.emoji, it.id in selected, due[it.id] ?: 0, it.id in newTopics, ((mastery[it.id] ?: 0.0) * 100).roundToInt(), it.id in courses) },
        )
    }
    return TopicsUiState(selection.all, rows, unsupported)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TopicsViewModel @Inject constructor(
    study: StudyRepository,
    private val selection: SelectionRepository,
    private val syncPrefs: SyncPrefs,
    clock: Clock,
) : ViewModel() {
    /** Pe topic: (itemi scadenți, stăpânire). */
    private val progress = study.topics.flatMapLatest { ts ->
        if (ts.isEmpty()) flowOf(emptyList()) else study.candidates(ts.map { it.id }.toSet())
    }.map { list ->
        val now = clock.instant()
        val byTopic = list.groupBy { it.topicId }
        byTopic.mapValues { (_, cs) -> cs.count { c -> c.state?.let { it.dueAt <= now } == true } } to
            byTopic.mapValues { (_, cs) -> StatsCalculator.mastery(cs.map { it.state }) }
    }

    private val sync = combine(syncPrefs.newTopics, syncPrefs.unsupportedTopics, study.courseTopicIds, ::Triple)

    val state: StateFlow<TopicsUiState?> =
        combine(selection.selection, study.domains, study.topics, progress, sync) { sel, domains, topics, (due, mastery), (new, unsupported, courses) ->
            topicsUiState(sel, domains, topics, due, new.toSet(), unsupported, mastery, courses)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Insignele „nou” arătate acum dispar la următoarea vizită. */
    fun markNewSeen() {
        val shown = state.value?.domains.orEmpty().flatMap { it.topics }.filter { it.isNew }.map { it.id }
        if (shown.isNotEmpty()) viewModelScope.launch { syncPrefs.markSeen(shown) }
    }

    fun update(f: (Selection) -> Selection) {
        viewModelScope.launch { selection.update(f) }
    }
}
