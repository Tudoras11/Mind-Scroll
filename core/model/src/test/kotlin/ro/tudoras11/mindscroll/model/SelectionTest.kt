package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SelectionTest {
    private val net = listOf("bgp", "mpls")
    private val fil = listOf("camus")
    private val domains = setOf("net", "fil")
    private val topics = listOf("bgp" to "net", "mpls" to "net", "camus" to "fil")

    @Test fun default_resolves_to_all() {
        assertEquals(setOf("bgp", "mpls", "camus"), Selection().resolve(topics))
    }

    @Test fun all_includes_topic_added_later() {
        assertTrue("nietzsche" in Selection().resolve(topics + ("nietzsche" to "fil")))
    }

    @Test fun domain_selection_includes_later_topic_of_that_domain() {
        val s = Selection(all = false, domains = setOf("fil"))
        assertEquals(setOf("camus", "nietzsche"), s.resolve(topics + ("nietzsche" to "fil")))
    }

    @Test fun toggling_one_topic_in_full_domain_yields_partial() {
        val s = Selection().toggleTopic("bgp", "net", net, domains)
        assertEquals(TriState.PARTIAL, s.domainState("net", net))
        assertEquals(TriState.ON, s.domainState("fil", fil))
        assertEquals(setOf("mpls", "camus"), s.resolve(topics))
    }

    @Test fun toggling_every_topic_off_yields_off_and_empty() {
        val s = Selection()
            .toggleTopic("bgp", "net", net, domains)
            .toggleTopic("mpls", "net", net, domains)
            .toggleTopic("camus", "fil", fil, domains)
        assertEquals(TriState.OFF, s.domainState("net", net))
        assertEquals(TriState.OFF, s.domainState("fil", fil))
        assertTrue(s.resolve(topics).isEmpty())
    }

    @Test fun selecting_every_topic_again_returns_to_all() {
        val s = Selection().toggleAll()
            .toggleTopic("bgp", "net", net, domains)
            .toggleTopic("mpls", "net", net, domains)
            .toggleDomain("fil", fil, domains)
        assertEquals(Selection(), s)
    }

    @Test fun toggle_domain_off_from_all_keeps_other_domains() {
        val s = Selection().toggleDomain("net", net, domains)
        assertEquals(TriState.OFF, s.domainState("net", net))
        assertEquals(setOf("camus"), s.resolve(topics))
    }

    @Test fun toggle_all_flips_everything() {
        assertTrue(Selection().toggleAll().resolve(topics).isEmpty())
        assertEquals(Selection(), Selection(all = false, topics = setOf("bgp")).toggleAll())
    }
}
