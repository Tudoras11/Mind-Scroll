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

    /** Echipamente pe o grilă de 3 × 3, legate între ele; [path] = nodurile prin care trece pachetul animat, în ordine. */
    @Serializable
    @SerialName("network")
    data class Network(val nodes: List<NetworkNode>, val links: List<NetworkLink>, val path: List<Int> = emptyList(), val highlight: Int? = null) : Diagram

    /** Mesaje între 2–3 participanți, de sus în jos. */
    @Serializable
    @SerialName("sequence")
    data class Sequence(val actors: List<String>, val items: List<SequenceMessage>, val highlight: Int? = null) : Diagram

    /** Câmpurile unui antet, în ordinea de pe fir. */
    @Serializable
    @SerialName("packet")
    data class Packet(val items: List<PacketField>, val highlight: Int? = null) : Diagram

    /** Două lucruri puse alături, criteriu cu criteriu. */
    @Serializable
    @SerialName("compare")
    data class Compare(val left: String, val right: String, val items: List<CompareRow>, val highlight: Int? = null) : Diagram
}

/** [x] = coloana 0–2, [y] = rândul 0–2. */
@Serializable
data class NetworkNode(val label: String, val x: Int, val y: Int)

/** Indici în `nodes`. [blocked] = legătură pe care traficul nu trece. */
@Serializable
data class NetworkLink(val from: Int, val to: Int, val blocked: Boolean = false)

/** Indici în `actors`. */
@Serializable
data class SequenceMessage(val from: Int, val to: Int, val label: String)

/** [size] dă lungimea câmpului în desen, [display] e textul de lângă el. */
@Serializable
data class PacketField(val label: String, val size: Double, val display: String)

@Serializable
data class CompareRow(val label: String, val left: String, val right: String)

@Serializable
data class Label(val label: String)

@Serializable
data class Event(@SerialName("when") val at: String, val label: String)

/** [value] dă lungimea barei, [display] e textul de lângă ea. */
@Serializable
data class Bar(val label: String, val value: Double, val display: String)

private val json = Json { ignoreUnknownKeys = true }
private val diagramTypes = setOf("steps", "timeline", "bars", "cycle", "layers", "tree", "number", "network", "sequence", "packet", "compare")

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
