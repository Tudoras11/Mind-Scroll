package ro.tudoras11.mindscroll.cli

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
}
