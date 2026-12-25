package ro.tudoras11.mindscroll.feature.feed

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.TopicTheme
import ro.tudoras11.mindscroll.designsystem.toTopicTheme
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.srs.FeedItem
import java.io.File
import kotlin.math.ceil
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-mdpi")
class DiagramCardTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val bars = """{"type":"bars","items":[{"label":"hold time","value":180,"display":"180 s"},{"label":"keepalive","value":60,"display":"60 s"}]}"""
    private val barsDescription = "Comparație: hold time, 180 s; keepalive, 60 s"
    private val steps = """{"type":"steps","highlight":2,"items":[{"label":"primește ruta"},{"label":"aplică politica"},{"label":"alege cea mai bună rută"},{"label":"o anunță vecinilor"}]}"""
    private val timeline = """{"type":"timeline","highlight":1,"items":[{"when":"1299","label":"întemeierea"},{"when":"1453","label":"Constantinopol"},{"when":"1922","label":"sfârșitul"}]}"""
    private val cycle = """{"type":"cycle","highlight":1,"items":[{"label":"impresie"},{"label":"judecată"},{"label":"acțiune"}]}"""

    private val knew = mutableListOf<String>()

    private fun card(i: Int, diagram: String?, text: String = "Faptul $i", detail: String = "Detaliu $i", theme: TopicTheme = DefaultTopicTheme) = FeedCardUi(
        i.toLong(), FeedItem.Fact("f$i", "bgp"), TopicUi("bgp", "BGP", "🌐", theme),
        fact = Fact("f$i", text, detail = detail, diagram = diagram?.let(Json::parseToJsonElement)),
    )

    private fun show(vararg cards: FeedCardUi, intensity: MotionIntensity = MotionIntensity.OFF) = rule.setContent {
        FeedContent(
            state = FeedUiState(items = cards.toList(), loading = false),
            onKnew = { knew += it }, onNew = {}, onForgot = {}, onFlag = { _, _ -> }, onAnswered = { _, _, _ -> },
            onPageChanged = {}, onRefresh = {}, onOpenSelector = {}, intensity = intensity,
        )
    }

    private fun screen(): Bitmap = rule.runOnUiThread {
        val view = rule.activity.window.decorView
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** Cât din bare se vede pe ecran: pixelii de culoarea accentului din zona schemei. */
    private fun SemanticsNodeInteraction.accentPixels(): Int {
        val b = fetchSemanticsNode().boundsInWindow
        val bitmap = screen()
        val accent = DefaultTopicTheme.colors.primary.toArgb()
        return (b.top.toInt() until ceil(b.bottom).toInt()).sumOf { y -> (b.left.toInt() until ceil(b.right).toInt()).count { x -> bitmap.getPixel(x, y) == accent } }
    }

    // Arborele neunit: cardul întreg e un singur nod pentru TalkBack, deci altfel textul și schema ar fi același nod.
    private fun barsNode() = rule.onNodeWithContentDescription(barsDescription, useUnmergedTree = true)

    private fun text(t: String) = rule.onNodeWithText(t, useUnmergedTree = true)

    /** Derularea din interiorul cardului, nu a feed-ului. */
    private fun scrollCardToEnd() {
        val card = rule.onNode(hasScrollAction() and hasAnyAncestor(hasScrollAction()), useUnmergedTree = true)
        // Exact cât a rămas: surplusul ar trece la feed și ar schimba pagina.
        val left = card.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].let { it.maxValue() - it.value() }
        card.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, left) }
        rule.waitForIdle()
    }

    @Test fun card_shows_diagram_and_text() {
        show(card(0, bars))
        barsNode().assertIsDisplayed()
        text("Faptul 0").assertIsDisplayed()
        assertTrue(barsNode().fetchSemanticsNode().boundsInRoot.bottom <= text("Faptul 0").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test fun unknown_diagram_shows_only_text() {
        show(card(0, """{"type":"hologram","items":[]}"""))
        text("Faptul 0").assertIsDisplayed()
        rule.onNode(hasContentDescription("", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun diagram_plays_when_page_settles() {
        rule.mainClock.autoAdvance = false
        show(card(0, null), card(1, bars), intensity = MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(500)
        text("știam").performClick()
        rule.mainClock.advanceTimeBy(150)
        assertEquals(0, barsNode().accentPixels(), "în timpul derulării")
        rule.mainClock.advanceTimeBy(5_000)
        assertTrue(barsNode().accentPixels() > 1_000)
    }

    @Test fun diagram_is_complete_after_returning() {
        rule.mainClock.autoAdvance = false
        show(card(0, bars), card(1, null), intensity = MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(3_000)
        val complete = barsNode().accentPixels()
        assertTrue(complete > 1_000)
        rule.onRoot().performTouchInput { swipeUp(durationMillis = 100) }
        rule.mainClock.advanceTimeBy(400)
        rule.onRoot().performTouchInput { swipeDown(durationMillis = 100) }
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(complete, barsNode().accentPixels())
    }

    private val longDetail = "Un detaliu lung, care nu are cum să încapă pe un ecran mic. ".repeat(8).trim()

    @Config(qualifiers = "w320dp-h480dp-mdpi")
    @Test fun long_detail_is_reachable_on_small_screen() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(card(0, steps, detail = longDetail), card(1, null))
        text("Faptul 0").performScrollTo().performClick()
        scrollCardToEnd()
        val detail = text(longDetail).assertIsDisplayed().getUnclippedBoundsInRoot()
        val buttons = text("știam").getUnclippedBoundsInRoot()
        assertTrue(detail.bottom < buttons.top, "sfârșitul detaliului: $detail, butoanele: $buttons")
        text("știam").performClick()
        rule.waitForIdle()
        assertEquals(listOf("f0"), knew)
        text("Faptul 1").assertIsDisplayed()
    }

    /** Altfel, pe un ecran mic, atingerea pare să nu facă nimic: detaliul se deschide sub marginea cardului. */
    @Config(qualifiers = "w320dp-h480dp-mdpi")
    @Test fun opening_detail_brings_it_into_view() {
        show(card(0, steps, detail = longDetail), card(1, null))
        rule.onNodeWithContentDescription("Pași", substring = true, useUnmergedTree = true).performClick()
        rule.waitForIdle()
        text(longDetail).assertIsDisplayed()
        text("Faptul 1").assertDoesNotExist()
    }

    @Config(qualifiers = "w320dp-h480dp-mdpi")
    @Test fun swipe_still_changes_page_when_card_scrolls() {
        show(card(0, steps, detail = longDetail), card(1, null))
        rule.onRoot().performTouchInput { swipeUp() } // derulează cardul până la capăt
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        text("Faptul 1").assertIsDisplayed()
    }

    /** Gestul obișnuit: scurt și rapid, mult sub jumătate de pagină. */
    private fun flickUp() {
        rule.onRoot().performTouchInput { swipeUp(startY = centerY + 75f, endY = centerY - 75f, durationMillis = 80) }
        rule.waitForIdle()
    }

    @Test fun flick_changes_page_when_card_fits() {
        show(card(0, bars), card(1, null))
        flickUp()
        text("Faptul 1").assertIsDisplayed()
    }

    @Config(qualifiers = "w320dp-h480dp-mdpi")
    @Test fun flick_changes_page_when_card_is_at_its_end() {
        show(card(0, steps, detail = longDetail), card(1, null))
        text("Faptul 0").performScrollTo().performClick()
        rule.waitForIdle()
        scrollCardToEnd()
        flickUp()
        text("Faptul 1").assertIsDisplayed()
    }

    @Config(qualifiers = "w320dp-h480dp-mdpi")
    @Test fun flick_over_unread_text_only_scrolls_the_card() {
        show(card(0, steps, detail = longDetail), card(1, null))
        text("Faptul 0").performScrollTo().performClick()
        rule.waitForIdle()
        flickUp()
        text(longDetail).assertIsDisplayed()
    }

    @Test fun diagram_starts_right_after_the_button() {
        rule.mainClock.autoAdvance = false
        show(card(0, null), card(1, bars), intensity = MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(500)
        text("știam").performClick()
        rule.mainClock.advanceTimeBy(480)
        assertTrue(barsNode().accentPixels() > 0, "cardul s-a oprit, dar schema e goală")
    }

    @Test fun small_nudge_does_not_replay_the_diagram() {
        rule.mainClock.autoAdvance = false
        show(card(0, bars), card(1, null), intensity = MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(3_000)
        val complete = barsNode().accentPixels()
        rule.onRoot().performTouchInput { swipeUp(startY = centerY + 50f, endY = centerY - 50f, durationMillis = 1_500) }
        repeat(8) {
            rule.mainClock.advanceTimeBy(100)
            assertEquals(complete, barsNode().accentPixels())
        }
    }

    @Test fun card_that_fits_changes_page_on_first_swipe() {
        show(card(0, bars), card(1, null))
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        text("Faptul 1").assertIsDisplayed()
    }

    /** Fontul mono e cel mai lat: pe un telefon obișnuit, ambele butoane rămân pe un rând. */
    private fun assertButtonsOnOneLine(seen: Boolean, left: String, right: String) {
        val mono = theme(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono", "terminal-packets")
        show(card(0, null, theme = mono).copy(seen = seen))
        fun height(t: String) = text(t).fetchSemanticsNode().size.height
        val oneLine = height("Atinge pentru detalii")
        assertTrue(height(left) < 2 * oneLine, "„$left” se rupe")
        assertTrue(height(right) < 2 * oneLine, "„$right” se rupe")
    }

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun review_buttons_fit_on_one_line() = assertButtonsOnOneLine(seen = true, "mi-am amintit", "am uitat")

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun first_view_buttons_fit_on_one_line() = assertButtonsOnOneLine(seen = false, "știam", "nou pentru mine")

    // ---- Imagini pentru ochi, în build/diagrams

    private fun theme(p: Palette, font: String, background: String) = ThemeSpec(p, font, BackgroundSpec(background)).toTopicTheme()

    private fun picture(name: String, diagram: String, text: String, theme: TopicTheme) {
        show(card(0, diagram, text, theme = theme))
        rule.waitForIdle()
        val file = File("build/diagrams/card-$name.png").also { it.parentFile!!.mkdirs() }
        file.outputStream().use { screen().compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(file.length() > 5_000)
    }

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun picture_steps() = picture(
        "pasi", steps, "Un router BGP nu anunță tot ce știe: din rutele primite trimite mai departe doar ruta aleasă.",
        theme(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono", "terminal-packets"),
    )

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun picture_timeline() = picture(
        "cronologie", timeline, "Imperiul Otoman a durat peste șase secole; Constantinopolul a căzut după primul secol și jumătate.",
        theme(Palette("#C0392B", "#E9C46A", "#FAF3EA", "#FFFFFF", "#2B1410", "#2B1410"), "serif-classic", "tiles"),
    )

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun picture_cycle() = picture(
        "ciclu", cycle, "Pentru stoici, între ce ni se întâmplă și ce facem stă judecata, iar ea depinde de noi.",
        theme(Palette("#7A3B22", "#B08A4A", "#F2ECE1", "#FAF7F1", "#26221D", "#26221D"), "serif-renaissance", "parchment"),
    )
}
