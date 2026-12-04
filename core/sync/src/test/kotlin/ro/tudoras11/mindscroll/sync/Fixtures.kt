package ro.tudoras11.mindscroll.sync

import kotlinx.serialization.json.Json
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.ContentIndex
import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.Domain
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.IndexEntry
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta

val domain = Domain("networking", "Networking", "🌐", 1)

fun bundle(id: String, vararg facts: String) = TopicBundle(
    1,
    TopicMeta(
        schemaVersion = 1, id = id, domainId = domain.id, title = id.uppercase(), emoji = "📘", order = 1,
        theme = ThemeSpec(
            Palette("#112233", "#445566", "#000000", "#111111", "#FFFFFF", "#EEEEEE"),
            font = "inter", background = BackgroundSpec("grid"),
        ),
    ),
    facts.mapIndexed { i, text -> Fact("$id-f-000${i + 1}", text) },
    emptyList(),
)

fun TopicBundle.json() = ContentParser.encodeBundle(this)

fun TopicBundle.entry(hash: String = sha256(json().toByteArray()), schemaVersion: Int = 1) =
    IndexEntry(topic.id, topic.domainId, schemaVersion, hash, json().length.toLong(), "topics/${topic.id}.json")

fun index(vararg entries: IndexEntry, movedTo: String? = null) = Json.encodeToString(
    ContentIndex.serializer(),
    ContentIndex(1, "2026-12-04T10:00:00Z", movedTo, listOf(domain), entries.toList()),
)
