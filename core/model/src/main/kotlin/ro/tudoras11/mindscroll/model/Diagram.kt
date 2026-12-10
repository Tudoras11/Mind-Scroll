package ro.tudoras11.mindscroll.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Schema unui fapt. Un tip nou intră aici și în aplicație înainte să apară în conținut. */
@Serializable
sealed interface Diagram {
    @Serializable
    @SerialName("steps")
    data class Steps(val items: List<Label>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("timeline")
    data class Timeline(val items: List<Event>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("bars")
    data class Bars(val items: List<Bar>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("cycle")
    data class Cycle(val items: List<Label>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("layers")
    data class Layers(val items: List<Label>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("tree")
    data class Tree(val root: String, val items: List<Label>, val highlight: Int? = null) : Diagram

    @Serializable
    @SerialName("number")
    data class Number(val value: String, val caption: String) : Diagram
}

@Serializable
data class Label(val label: String)

@Serializable
data class Event(@SerialName("when") val at: String, val label: String)

/** [value] dă lungimea barei, [display] e textul de lângă ea. */
@Serializable
data class Bar(val label: String, val value: Double, val display: String)

private val json = Json { ignoreUnknownKeys = true }
private val diagramTypes = setOf("steps", "timeline", "bars", "cycle", "layers", "tree", "number")

/** `null` la tip necunoscut, date stricate sau peste limite: cardul arată atunci doar textul. */
fun parseDiagram(raw: JsonElement?): Diagram? = raw?.let {
    runCatching { json.decodeFromJsonElement(Diagram.serializer(), it) }.getOrNull()?.takeIf { d -> diagramErrors(d).isEmpty() }
}

/** Pentru validator: ce e greșit la o schemă din conținut. */
fun diagramProblems(raw: JsonElement): List<String> {
    val type = ((raw as? JsonObject)?.get("type") as? JsonPrimitive)?.content
    if (type !in diagramTypes) return listOf("tip de schemă necunoscut: $type")
    return runCatching { json.decodeFromJsonElement(Diagram.serializer(), raw) }
        .fold(::diagramErrors) { listOf("schemă stricată: ${it.message}") }
}
