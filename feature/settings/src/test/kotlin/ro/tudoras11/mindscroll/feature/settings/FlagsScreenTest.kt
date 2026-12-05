package ro.tudoras11.mindscroll.feature.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.FlaggedCard
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class FlagsScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun copy_list_gives_one_line_per_card() {
        val cards = listOf(
            FlaggedCard("bgp-f-0001", "BGP", "BGP rulează peste TCP, portul 179.", null),
            FlaggedCard("bgp-q-0002", "BGP", "Ce atribut are prioritate?", "răspuns greșit"),
        )
        var copied: String? = null
        rule.setContent { FlagsContent(cards, onCopy = { copied = it }, onBack = {}, intensity = MotionIntensity.OFF) }

        rule.onNodeWithText("BGP rulează peste TCP, portul 179.").assertExists()
        rule.onNodeWithText("Copiază lista").performClick()

        assertEquals(
            "bgp-f-0001 — BGP — BGP rulează peste TCP, portul 179.\n" +
                "bgp-q-0002 — BGP — Ce atribut are prioritate? — răspuns greșit",
            copied,
        )
    }

    @Test fun empty_list_has_no_copy_button() {
        rule.setContent { FlagsContent(emptyList(), onCopy = {}, onBack = {}, intensity = MotionIntensity.OFF) }
        rule.onNodeWithText("Niciun card semnalat.").assertExists()
        rule.onNodeWithText("Copiază lista").assertDoesNotExist()
    }
}
