package ro.tudoras11.mindscroll.cli

import ro.tudoras11.mindscroll.model.ContentIndex
import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.IndexEntry
import ro.tudoras11.mindscroll.model.ParseResult
import ro.tudoras11.mindscroll.model.SUPPORTED_SCHEMA_VERSION
import ro.tudoras11.mindscroll.model.TopicBundle
import java.io.File
import java.security.MessageDigest
import java.time.Instant

class SiteBuilder {
    fun build(root: File, out: File, now: Instant): ContentIndex {
        val topicsOut = out.resolve("topics").apply { mkdirs() }
        val bundles = topicDirs(root).map { dir ->
            val meta = (ContentParser.parseTopicMeta(dir.resolve("topic.json").readText()) as ParseResult.Ok).value
            TopicBundle(
                schemaVersion = meta.schemaVersion,
                topic = meta,
                facts = ContentParser.parseFacts(dir.resolve("facts.json").readText()),
                questions = ContentParser.parseQuestions(dir.resolve("questions.json").readText()).first,
                course = dir.resolve("course.html").takeIf { it.isFile }?.readText(),
            )
        }.sortedWith(compareBy({ it.topic.order }, { it.topic.id }))

        val entries = bundles.map { b ->
            val bytes = ContentParser.encodeBundle(b).toByteArray()
            val path = "topics/${b.topic.id}.json"
            out.resolve(path).writeBytes(bytes)
            IndexEntry(b.topic.id, b.topic.domainId, b.schemaVersion, sha256(bytes), bytes.size.toLong(), path)
        }
        val index = ContentIndex(
            schemaVersion = SUPPORTED_SCHEMA_VERSION,
            generatedAt = now.toString(),
            domains = readDomains(root).sortedBy { it.order },
            topics = entries,
        )
        out.resolve("index.json").writeText(json.encodeToString(ContentIndex.serializer(), index))
        return index
    }

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
