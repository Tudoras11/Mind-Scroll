package ro.tudoras11.mindscroll.cli

import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.ParseResult
import ro.tudoras11.mindscroll.model.parseDiagram
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SiteBuilderTest {

    private fun build(now: Instant) = SiteBuilder().build(okContent(), Files.createTempDirectory("site").toFile(), now)

    @Test fun hashes_are_stable() {
        val a = build(Instant.parse("2026-01-01T00:00:00Z"))
        val b = build(Instant.parse("2026-06-01T00:00:00Z"))
        assertEquals(a.topics.map { it.hash }, b.topics.map { it.hash })
    }

    @Test fun index_lists_every_topic_folder() {
        val out = Files.createTempDirectory("site").toFile()
        val index = SiteBuilder().build(okContent(), out, Instant.EPOCH)
        assertEquals(listOf("bgp", "mpls"), index.topics.map { it.id })
        assertNull(index.movedTo)
        assertTrue(out.resolve("index.json").isFile)
        index.topics.forEach { assertEquals(it.bytes, out.resolve(it.path).length()) }
    }

    @Test fun course_html_is_embedded_in_bundle() {
        val root = okContent().apply { resolve("networking/bgp/course.html").writeText("<!DOCTYPE html><p>curs</p>") }
        val out = Files.createTempDirectory("site").toFile()
        SiteBuilder().build(root, out, Instant.EPOCH)
        val bgp = ContentParser.parseBundle(out.resolve("topics/bgp.json").readText()) as ParseResult.Ok
        assertEquals("<!DOCTYPE html><p>curs</p>", bgp.value.course)
        val mpls = ContentParser.parseBundle(out.resolve("topics/mpls.json").readText()) as ParseResult.Ok
        assertNull(mpls.value.course)
    }

    @Test fun diagram_reaches_bundle() {
        val root = okContent().apply {
            edit("networking/bgp/facts.json", "\"Al doilea fapt.\"", """"Al doilea fapt.", "diagram": {"type":"number","value":"179","caption":"portul TCP"}""")
        }
        val out = Files.createTempDirectory("site").toFile()
        SiteBuilder().build(root, out, Instant.EPOCH)
        val bgp = ContentParser.parseBundle(out.resolve("topics/bgp.json").readText()) as ParseResult.Ok
        assertEquals(Diagram.Number("179", "portul TCP"), bgp.value.facts.firstNotNullOf { parseDiagram(it.diagram) })
    }
}
