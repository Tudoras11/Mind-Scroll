package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CourseChaptersTest {
    @Test fun chapters_keep_the_page_order_with_their_title_and_facts() {
        val html = """<!DOCTYPE html><html><body>
            <section class="ch" id="c1"><p>Capitolul 1</p><h2>Sesiunea</h2>
              <div class="note" data-fact-ids="a-f-1  a-f-2"></div><div data-fact-ids="a-f-3"></div></section>
            <section id="c2" class="wide ch"><h2 class="t">Un <em>UPDATE</em></h2></section>
            </body></html>"""
        assertEquals(
            listOf(CourseChapter("Sesiunea", setOf("a-f-1", "a-f-2", "a-f-3")), CourseChapter("Un UPDATE", emptySet())),
            courseChapters(html),
        )
    }

    /** Indexul trebuie să fie cel din `section.ch`, altfel cursul s-ar deschide la alt capitol. */
    @Test fun other_sections_and_facts_before_the_first_chapter_do_not_count() {
        val html = """<section class="chart" data-fact-ids="a-f-1"></section><p data-fact-ids="a-f-2"></p>
            <section class="ch"><h2>Unu</h2><i data-fact-ids="a-f-3"></i></section>"""
        assertEquals(listOf(CourseChapter("Unu", setOf("a-f-3"))), courseChapters(html))
    }

    @Test fun a_page_without_chapters_gives_none() = assertEquals(emptyList(), courseChapters("<!DOCTYPE html><html></html>"))
}
