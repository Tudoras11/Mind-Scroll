package ro.tudoras11.mindscroll.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object ContentParser {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val knownTypes = setOf("mcq", "fill", "order")

    fun parseBundle(json: String): ParseResult<TopicBundle> = parse(json) { root ->
        val (questions, skipped) = questionsOf(root["questions"]?.jsonArray ?: JsonArray(emptyList()))
        ParseResult.Ok(
            TopicBundle(
                schemaVersion = root.schemaVersion(),
                topic = this.json.decodeFromJsonElement(TopicMeta.serializer(), root.getValue("topic")),
                facts = factsOf(root),
                questions = questions,
                course = (root["course"] as? JsonPrimitive)?.takeIf { it.isString }?.content,
            ),
            skippedQuestions = skipped,
        )
    }

    fun encodeBundle(b: TopicBundle): String = json.encodeToString(TopicBundle.serializer(), b)

    fun parseIndex(json: String): ParseResult<ContentIndex> = parse(json) { root ->
        ParseResult.Ok(this.json.decodeFromJsonElement(ContentIndex.serializer(), root))
    }

    fun parseTopicMeta(json: String): ParseResult<TopicMeta> = parse(json) { root ->
        ParseResult.Ok(this.json.decodeFromJsonElement(TopicMeta.serializer(), root))
    }

    fun parseFacts(json: String): List<Fact> = factsOf(this.json.parseToJsonElement(json).jsonObject)

    fun parseQuestions(json: String): Pair<List<Question>, Int> =
        questionsOf(this.json.parseToJsonElement(json).jsonObject.getValue("questions").jsonArray)

    private fun factsOf(root: JsonObject): List<Fact> =
        root["facts"]?.jsonArray?.map { json.decodeFromJsonElement(Fact.serializer(), it) } ?: emptyList()

    /** Tipurile necunoscute și întrebările stricate sunt sărite și numărate, nu aruncă. */
    private fun questionsOf(arr: JsonArray): Pair<List<Question>, Int> {
        var skipped = 0
        val questions = arr.mapNotNull { el ->
            val type = (el as? JsonObject)?.get("type")?.jsonPrimitive?.content
            val q = if (type in knownTypes) {
                runCatching { json.decodeFromJsonElement(Question.serializer(), el) }.getOrNull()
            } else null
            if (q == null) skipped++
            q
        }
        return questions to skipped
    }

    private fun JsonObject.schemaVersion(): Int = getValue("schemaVersion").jsonPrimitive.int

    private inline fun <T> parse(text: String, block: (JsonObject) -> ParseResult<T>): ParseResult<T> =
        try {
            val root = json.parseToJsonElement(text).jsonObject
            val v = root.schemaVersion()
            if (v > SUPPORTED_SCHEMA_VERSION) ParseResult.Unsupported(v) else block(root)
        } catch (e: SerializationException) {
            ParseResult.Invalid(e.message ?: "JSON invalid")
        } catch (e: IllegalArgumentException) {
            ParseResult.Invalid(e.message ?: "JSON invalid")
        } catch (e: NoSuchElementException) {
            ParseResult.Invalid(e.message ?: "câmp lipsă")
        }
}
