import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** În APK, textele cu același nume din module diferite se suprapun: rămâne unul singur, pentru toate ecranele. */
class StringNamesTest {
    private val string = Regex("""<string name="([^"]+)">(.*?)</string>""")

    @Test fun modules_do_not_overwrite_each_others_texts() {
        val files = listOf("app", "core", "feature").flatMap { dir ->
            File("..", dir).walk().onEnter { it.name != "build" }.filter { it.path.replace('\\', '/').endsWith("src/main/res/values/strings.xml") }
        }
        val clashes = files.flatMap { string.findAll(it.readText()) }.groupBy({ it.groupValues[1] }, { it.groupValues[2] }).filterValues { it.toSet().size > 1 }
        assertEquals(true, files.size >= 6, "fișiere găsite: $files")
        assertEquals(emptyMap(), clashes)
    }
}
