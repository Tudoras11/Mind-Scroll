package ro.tudoras11.mindscroll.model

import kotlinx.serialization.Serializable

/** `all` și `domains` includ și topicurile apărute ulterior; `topics` e o listă explicită. */
@Serializable
data class Selection(val all: Boolean = true, val domains: Set<String> = emptySet(), val topics: Set<String> = emptySet())

enum class TriState { ON, OFF, PARTIAL }

fun Selection.resolve(topics: List<Pair<String, String>>): Set<String> =
    topics.filter { (id, domain) -> all || domain in domains || id in this.topics }.map { it.first }.toSet()

fun Selection.domainState(domainId: String, topicsInDomain: List<String>): TriState {
    if (all || domainId in domains) return TriState.ON
    val n = topicsInDomain.count { it in topics }
    return when {
        n == 0 -> TriState.OFF
        n == topicsInDomain.size -> TriState.ON
        else -> TriState.PARTIAL
    }
}

fun Selection.toggleAll(): Selection = if (all) Selection(all = false) else Selection()

fun Selection.toggleDomain(domainId: String, topicsInDomain: List<String>, allDomains: Set<String>): Selection {
    val on = domainState(domainId, topicsInDomain) == TriState.ON
    val base = explicit(allDomains)
    return base.copy(
        domains = if (on) base.domains - domainId else base.domains + domainId,
        topics = base.topics - topicsInDomain.toSet(),
    ).normalized(allDomains)
}

/** Debifarea unui topic dintr-un domeniu bifat complet transformă domeniul în topicuri explicite, minus acela. */
fun Selection.toggleTopic(topicId: String, domainId: String, topicsInDomain: List<String>, allDomains: Set<String>): Selection {
    val base = explicit(allDomains)
    val s = when {
        domainId in base.domains -> base.copy(domains = base.domains - domainId, topics = base.topics + topicsInDomain - topicId)
        topicId in base.topics -> base.copy(topics = base.topics - topicId)
        else -> base.copy(topics = base.topics + topicId)
    }
    val full = topicsInDomain.isNotEmpty() && s.topics.containsAll(topicsInDomain)
    val promoted = if (full) s.copy(domains = s.domains + domainId, topics = s.topics - topicsInDomain.toSet()) else s
    return promoted.normalized(allDomains)
}

private fun Selection.explicit(allDomains: Set<String>) = if (all) Selection(all = false, domains = allDomains) else this

private fun Selection.normalized(allDomains: Set<String>) =
    if (!all && allDomains.isNotEmpty() && domains.containsAll(allDomains)) Selection() else this
