package ro.tudoras11.mindscroll.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

const val SUPPORTED_SCHEMA_VERSION = 1

@Serializable
data class Domain(val id: String, val name: String, val emoji: String, val order: Int)

@Serializable
data class TopicMeta(
    val schemaVersion: Int,
    val id: String,
    val domainId: String,
    val title: String,
    val subtitle: String? = null,
    val emoji: String,
    val order: Int,
    val theme: ThemeSpec,
    val attribution: List<String> = emptyList(),
)

@Serializable
data class ThemeSpec(
    val palette: Palette,
    val font: String,
    val background: BackgroundSpec,
    val particle: String? = null,
)

/** Culori `#RRGGBB`. */
@Serializable
data class Palette(
    val primary: String,
    val accent: String,
    val background: String,
    val surface: String,
    val onBackground: String,
    val onSurface: String,
)

@Serializable
data class BackgroundSpec(val key: String, val speed: Float = 1f, val density: Float = 1f)

@Serializable
data class Fact(
    val id: String,
    val text: String,
    val detail: String? = null,
    val tags: List<String> = emptyList(),
    val source: String? = null,
    val quote: Boolean = false,
    /** Schema, brută: un tip necunoscut azi apare după actualizare, fără resincronizare. Vezi [parseDiagram]. */
    val diagram: JsonElement? = null,
    /** Fragmente din [text], acoperite la revedere până ceri răspunsul. Vezi [hiddenRanges]. */
    val hide: List<String> = emptyList(),
)

@Serializable
sealed interface Question {
    val id: String
    val prompt: String
    val explanation: String
    val factIds: List<String>
    val difficulty: Int?

    @Serializable
    @SerialName("mcq")
    data class Mcq(
        override val id: String,
        override val prompt: String,
        val options: List<String>,
        val correct: List<Int>,
        override val explanation: String,
        override val factIds: List<String> = emptyList(),
        override val difficulty: Int? = null,
    ) : Question

    @Serializable
    @SerialName("fill")
    data class Fill(
        override val id: String,
        override val prompt: String,
        val answers: List<String>,
        val hint: String? = null,
        override val explanation: String,
        override val factIds: List<String> = emptyList(),
        override val difficulty: Int? = null,
    ) : Question

    @Serializable
    @SerialName("order")
    data class Order(
        override val id: String,
        override val prompt: String,
        val items: List<String>,
        override val explanation: String,
        override val factIds: List<String> = emptyList(),
        override val difficulty: Int? = null,
    ) : Question
}

@Serializable
data class TopicBundle(
    val schemaVersion: Int,
    val topic: TopicMeta,
    val facts: List<Fact>,
    val questions: List<Question>,
    /** `course.html` al topicului, dacă există; aplicațiile vechi ignoră câmpul. */
    val course: String? = null,
)

@Serializable
data class ContentIndex(
    val schemaVersion: Int,
    val generatedAt: String,
    val movedTo: String? = null,
    val domains: List<Domain>,
    val topics: List<IndexEntry>,
)

@Serializable
data class IndexEntry(
    val id: String,
    val domainId: String,
    val schemaVersion: Int,
    val hash: String,
    val bytes: Long,
    val path: String,
)

sealed interface ParseResult<out T> {
    data class Ok<T>(val value: T, val skippedQuestions: Int = 0) : ParseResult<T>
    data class Unsupported(val schemaVersion: Int) : ParseResult<Nothing>
    data class Invalid(val message: String) : ParseResult<Nothing>
}
