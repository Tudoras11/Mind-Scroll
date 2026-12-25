package ro.tudoras11.mindscroll.model

/** Un capitol din `course.html`: titlul și faptele pe care le explică (`data-fact-ids`). */
data class CourseChapter(val title: String, val factIds: Set<String>)

private val CHAPTER = Regex("""<section\b[^>]*\bclass="(?:[^"]*\s)?ch(?:\s[^"]*)?"[^>]*>""")
private val HEADING = Regex("""<h2\b[^>]*>(.*?)</h2>""", RegexOption.DOT_MATCHES_ALL)
private val FACT_IDS = Regex("""\bdata-fact-ids="([^"]*)"""")
private val TAG = Regex("<[^>]+>")

/** Capitolele în ordinea din pagină, ca `document.querySelectorAll('section.ch')`. */
fun courseChapters(html: String): List<CourseChapter> {
    val starts = CHAPTER.findAll(html).map { it.range.first }.toList()
    return starts.zip(starts.drop(1) + html.length) { from, to ->
        val body = html.substring(from, to)
        CourseChapter(
            title = HEADING.find(body)?.groupValues?.get(1)?.replace(TAG, "")?.trim().orEmpty(),
            factIds = FACT_IDS.findAll(body).flatMap { it.groupValues[1].split(' ') }.filter(String::isNotEmpty).toSet(),
        )
    }
}
