package ro.tudoras11.mindscroll.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import ro.tudoras11.mindscroll.model.BACKGROUND_KEYS
import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.Contrast
import ro.tudoras11.mindscroll.model.Domain
import ro.tudoras11.mindscroll.model.FONT_KEYS
import ro.tudoras11.mindscroll.model.MAX_DIAGRAM_FACT_TEXT
import ro.tudoras11.mindscroll.model.PARTICLE_KEYS
import ro.tudoras11.mindscroll.model.ParseResult
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.diagramProblems
import ro.tudoras11.mindscroll.model.hideErrors
import java.io.File

data class ValidationError(val file: String, val message: String)

internal val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

internal fun readDomains(root: File): List<Domain> =
    json.parseToJsonElement(root.resolve("domains.json").readText()).jsonObject.getValue("domains").jsonArray
        .map { json.decodeFromJsonElement(Domain.serializer(), it) }

/** Directoarele `<domeniu>/<topic>/` care au `topic.json`, în ordine stabilă. */
internal fun topicDirs(root: File): List<File> =
    root.listFiles(File::isDirectory).orEmpty()
        .flatMap { it.listFiles(File::isDirectory).orEmpty().toList() }
        .filter { it.resolve("topic.json").isFile }
        .sortedBy { it.path }

private val external = Regex("""src\s*=\s*["']?\s*https?:|url\(\s*["']?\s*https?:|<link\b|@import|fetch\s*\(""", RegexOption.IGNORE_CASE)
private val factIdsAttr = Regex("""data-fact-ids\s*=\s*"([^"]*)"""")

private val slug = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

class ContentValidator {
    fun validate(root: File): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        val domainIds = try {
            readDomains(root).map { it.id }.onEach { if (!slug.matches(it)) errors += ValidationError("domains.json", "id de domeniu invalid: $it") }
        } catch (e: Exception) {
            return listOf(ValidationError("domains.json", "nu se poate citi: ${e.message}"))
        }
        val topicIds = mutableSetOf<String>()
        for (dir in topicDirs(root)) {
            val rel = dir.relativeTo(root).path
            try {
                validateTopic(dir, rel, domainIds.toSet(), topicIds, errors)
            } catch (e: Exception) {
                errors += ValidationError(rel, "nu se poate citi: ${e.message}")
            }
        }
        return errors
    }

    private fun validateTopic(dir: File, rel: String, domainIds: Set<String>, topicIds: MutableSet<String>, errors: MutableList<ValidationError>) {
        fun err(file: String, msg: String) { errors += ValidationError("$rel/$file", msg) }

        val meta = when (val r = ContentParser.parseTopicMeta(dir.resolve("topic.json").readText())) {
            is ParseResult.Ok -> r.value
            is ParseResult.Unsupported -> return err("topic.json", "schemaVersion ${r.schemaVersion} nesuportat")
            is ParseResult.Invalid -> return err("topic.json", r.message)
        }
        val id = meta.id
        if (!slug.matches(id)) err("topic.json", "id de topic invalid: $id")
        if (!topicIds.add(id)) err("topic.json", "id de topic duplicat: $id")
        if (dir.name != id) err("topic.json", "numele folderului '${dir.name}' diferă de id '$id'")
        if (meta.domainId !in domainIds) err("topic.json", "domeniu inexistent în domains.json: ${meta.domainId}")
        val theme = meta.theme
        if (theme.font !in FONT_KEYS) err("topic.json", "font necunoscut: ${theme.font}")
        if (theme.background.key !in BACKGROUND_KEYS) err("topic.json", "fundal necunoscut: ${theme.background.key}")
        if (theme.particle != null && theme.particle !in PARTICLE_KEYS) err("topic.json", "particule necunoscute: ${theme.particle}")
        val p = theme.palette
        if (!Contrast.passesAA(p.onBackground, p.background)) err("topic.json", "contrast sub AA: onBackground/background")
        if (!Contrast.passesAA(p.onSurface, p.surface)) err("topic.json", "contrast sub AA: onSurface/surface")
        if (listOf(p.surface, p.background).any { !Contrast.passesAA(p.primary, it) }) err("topic.json", "contrast sub AA: primary/surface sau primary/background")

        val ids = mutableSetOf<String>()
        fun checkId(file: String, itemId: String, kind: Char) {
            if (!ids.add(itemId)) err(file, "id duplicat: $itemId")
            if (!Regex("^${Regex.escape(id)}-$kind-\\d{4}$").matches(itemId)) err(file, "format id greșit: $itemId (așteptat $id-$kind-NNNN)")
        }

        val facts = ContentParser.parseFacts(dir.resolve("facts.json").readText())
        for (f in facts) {
            checkId("facts.json", f.id, 'f')
            if (f.text.length > 280) err("facts.json", "${f.id}: textul are ${f.text.length} caractere (max 280)")
            hideErrors(f.text, f.hide).forEach { err("facts.json", "${f.id}: hide: $it") }
            f.diagram?.let { d ->
                diagramProblems(d).forEach { err("facts.json", "${f.id}: $it") }
                if (f.text.length > MAX_DIAGRAM_FACT_TEXT) {
                    err("facts.json", "${f.id}: textul are ${f.text.length} caractere (max $MAX_DIAGRAM_FACT_TEXT la un fapt cu schemă)")
                }
            }
        }
        val factIds = facts.map { it.id }.toSet()

        val (questions, skipped) = ContentParser.parseQuestions(dir.resolve("questions.json").readText())
        if (skipped > 0) err("questions.json", "$skipped întrebări cu tip necunoscut sau stricate")
        for (q in questions) {
            checkId("questions.json", q.id, 'q')
            q.factIds.filter { it !in factIds }.forEach { err("questions.json", "${q.id}: fapt inexistent $it") }
            when (q) {
                is Question.Mcq -> {
                    if (q.options.size !in 3..5) err("questions.json", "${q.id}: ${q.options.size} variante (3–5)")
                    if (q.correct.isEmpty() || q.correct.any { it !in q.options.indices }) err("questions.json", "${q.id}: correct în afara variantelor")
                }
                is Question.Fill -> if (q.answers.isEmpty()) err("questions.json", "${q.id}: fără răspunsuri")
                is Question.Order -> if (q.items.size !in 3..6) err("questions.json", "${q.id}: ${q.items.size} elemente (3–6)")
            }
        }

        val courseFile = dir.resolve("course.html")
        if (courseFile.isFile) {
            val html = courseFile.readText()
            if (courseFile.length() > 256_000) err("course.html", "are ${courseFile.length()} octeți (max 250 KB)")
            if (!html.trimStart().startsWith("<!DOCTYPE html>", ignoreCase = true)) err("course.html", "nu începe cu <!DOCTYPE html>")
            external.find(html)?.let { err("course.html", "resursă externă: ${it.value}") }
            factIdsAttr.findAll(html).flatMap { it.groupValues[1].split(' ', ',') }.filter { it.isNotBlank() && it !in factIds }
                .distinct().forEach { err("course.html", "data-fact-ids: fapt inexistent $it") }
        }
    }
}
