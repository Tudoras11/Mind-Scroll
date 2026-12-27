package ro.tudoras11.mindscroll.designsystem.diagram

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import ro.tudoras11.mindscroll.designsystem.toTopicTheme
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Bar
import ro.tudoras11.mindscroll.model.CompareRow
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.Event
import ro.tudoras11.mindscroll.model.Label
import ro.tudoras11.mindscroll.model.NetworkLink
import ro.tudoras11.mindscroll.model.NetworkNode
import ro.tudoras11.mindscroll.model.PacketField
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.SequenceMessage
import ro.tudoras11.mindscroll.model.ThemeSpec
import java.io.File
import kotlin.math.ceil
import kotlin.test.assertTrue

/** Scrie toate formele ca PNG în `build/diagrams`, pentru ochi. Testul verifică doar că imaginile nu sunt goale. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiagramGalleryTest {
    private fun labels(vararg s: String) = s.map(::Label)

    private val samples = mapOf(
        "steps-orizontal" to Diagram.Steps(labels("AS 1", "AS 2", "AS 3"), 1),
        "steps-vertical" to Diagram.Steps(labels("primește ruta", "aplică politica", "alege cea mai bună rută", "o anunță vecinilor"), 2),
        "timeline" to Diagram.Timeline(listOf(Event("1299", "întemeierea"), Event("1453", "Constantinopol"), Event("1922", "sfârșitul")), 1),
        "timeline-lung" to Diagram.Timeline(listOf(Event("sec. V", "invaziile hunilor"), Event("1040–1157", "imperiul selgiucizilor"), Event("29 oct. 1923", "Republica Turcia"))),
        "bars" to Diagram.Bars(listOf(Bar("rută iBGP", 200.0, "200"), Bar("rută OSPF", 110.0, "110"), Bar("rută eBGP", 20.0, "20")), 2),
        "bars-fara-accent" to Diagram.Bars(listOf(Bar("hold time", 180.0, "180 s"), Bar("keepalive", 60.0, "60 s"), Bar("dezactivat", 0.0, "0 s"))),
        "cycle-3" to Diagram.Cycle(labels("impresie", "judecată", "acțiune"), 1),
        "cycle-4" to Diagram.Cycle(labels("monarhie", "tiranie", "republică", "anarhie")),
        "cycle-5" to Diagram.Cycle(labels("variație", "luptă", "selecție", "moștenire", "specie nouă"), 2),
        "cycle-lung" to Diagram.Cycle(labels("împăratul cere tribut", "provinciile se răscoală", "armata costă mai mult", "taxele cresc din nou"), 0),
        "layers" to Diagram.Layers(labels("aplicație", "transport", "rețea", "legătură de date"), 2),
        "tree" to Diagram.Tree("virtutea", labels("curaj", "dreptate", "cumpătare"), 1),
        "tree-lung" to Diagram.Tree("amenințări", labels("phishing prin e-mail", "programe de răscumpărare", "parole refolosite"), 0),
        "number" to Diagram.Number("179", "portul TCP pe care vorbesc doi vecini BGP"),
        "network-stp" to Diagram.Network(
            listOf(NetworkNode("SW1", 1, 0), NetworkNode("SW2", 0, 1), NetworkNode("SW3", 2, 1), NetworkNode("PC", 0, 2), NetworkNode("Server", 2, 2)),
            listOf(NetworkLink(0, 1), NetworkLink(0, 2), NetworkLink(1, 2, blocked = true), NetworkLink(1, 3), NetworkLink(2, 4)), listOf(3, 1, 0, 2, 4), 0,
        ),
        "network-hsrp" to Diagram.Network(
            listOf(NetworkNode("PC", 0, 1), NetworkNode("D1", 1, 0), NetworkNode("D2", 1, 2), NetworkNode("R1", 2, 1)),
            listOf(NetworkLink(0, 1), NetworkLink(0, 2), NetworkLink(1, 3), NetworkLink(2, 3)), listOf(0, 1, 3), 1,
        ),
        "sequence-2" to Diagram.Sequence(
            listOf("master", "slave"),
            listOf(SequenceMessage(0, 1, "Sync"), SequenceMessage(0, 1, "Follow_Up, cu t1"), SequenceMessage(1, 0, "Delay_Req"), SequenceMessage(0, 1, "Delay_Resp, cu t4")), 2,
        ),
        "sequence-3" to Diagram.Sequence(
            listOf("client", "R3", "RP"),
            listOf(SequenceMessage(0, 1, "raport IGMP"), SequenceMessage(1, 2, "Join (*,G)"), SequenceMessage(2, 0, "fluxul, pe arbore comun")), 1,
        ),
        "packet" to Diagram.Packet(
            listOf(PacketField("TPID 0x8100", 16.0, "16 biți"), PacketField("prioritate (PCP)", 3.0, "3 biți"), PacketField("DEI", 1.0, "1 bit"), PacketField("VLAN ID", 12.0, "12 biți")), 3,
        ),
        "compare" to Diagram.Compare(
            "HSRP", "VRRP", listOf(CompareRow("standard", "Cisco", "deschis"), CompareRow("preempt implicit", "oprit", "pornit"), CompareRow("preluare", "10 s", "3,6 s")), 1,
        ),
    )

    private fun theme(p: Palette, font: String) = ThemeSpec(p, font, BackgroundSpec("default")).toTopicTheme()
    private val themes = mapOf(
        "intunecat" to (theme(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono") to "mono"),
        "deschis" to (theme(Palette("#7A3B22", "#B08A4A", "#F2ECE1", "#FAF7F1", "#26221D", "#26221D"), "serif-renaissance") to "serif-renaissance"),
    )

    private fun render(name: String, d: Diagram, themeName: String, scale: Float, progress: Float = 1f, flow: Float = -1f): ImageBitmap {
        val (theme, font) = themes.getValue(themeName)
        val layout = testLayout(d, 272, scale, font)
        val pad = 24 * TEST_DENSITY
        val size = Size(layout.size.width + 2 * pad, ceil(layout.size.height) + 2 * pad)
        val bitmap = ImageBitmap(size.width.toInt(), size.height.toInt())
        CanvasDrawScope().draw(Density(TEST_DENSITY, scale), LayoutDirection.Ltr, Canvas(bitmap), size) {
            drawRect(theme.colors.surface)
            translate(pad, pad) { drawDiagram(layout, progress, theme.colors, flow) }
        }
        val android = bitmap.asAndroidBitmap()
        val pixels = IntArray(android.width * android.height).also { android.getPixels(it, 0, android.width, 0, 0, android.width, android.height) }
        assertTrue(pixels.toSet().size > 10, "$name e gol")
        return bitmap
    }

    /** Toate formele pe o singură imagine, pe 4 coloane. */
    private fun sheet(file: String, images: List<ImageBitmap>) {
        val gap = 16
        val columns = List(4) { mutableListOf<ImageBitmap>() }
        images.forEach { image -> columns.minBy { c -> c.sumOf { it.height + gap } } += image }
        val width = images.first().width
        val sheet = ImageBitmap(columns.size * (width + gap) + gap, columns.maxOf { c -> c.sumOf { it.height + gap } } + gap)
        val canvas = Canvas(sheet)
        canvas.drawRect(0f, 0f, sheet.width.toFloat(), sheet.height.toFloat(), Paint().apply { color = Color.Gray })
        columns.forEachIndexed { i, column ->
            var y = gap
            column.forEach { canvas.drawImage(it, Offset((gap + i * (width + gap)).toFloat(), y.toFloat()), Paint()); y += it.height + gap }
        }
        val out = File("build/diagrams/$file.png").also { it.parentFile!!.mkdirs() }
        out.outputStream().use { sheet.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun writes_every_shape() {
        for (theme in themes.keys) for (scale in listOf(1f, 1.3f)) {
            sheet("$theme-font-$scale", samples.map { (name, d) -> render(name, d, theme, scale) })
        }
        sheet("intunecat-la-jumatatea-animatiei", samples.map { (name, d) -> render(name, d, "intunecat", 1f, progress = 0.5f) })
        sheet("intunecat-pachet-pe-drum", samples.filterValues { it is Diagram.Network }.map { (name, d) -> render(name, d, "intunecat", 1f, flow = 0.4f) })
    }
}
