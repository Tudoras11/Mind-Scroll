package ro.tudoras11.mindscroll.designsystem.diagram

import android.content.Context
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.robolectric.RuntimeEnvironment
import ro.tudoras11.mindscroll.designsystem.FontCatalog
import ro.tudoras11.mindscroll.model.Diagram

internal const val TEST_DENSITY = 2f

internal fun testLayout(d: Diagram, widthDp: Int = 272, fontScale: Float = 1f, font: String = "sans"): DiagramLayout {
    val context: Context = RuntimeEnvironment.getApplication()
    val density = Density(TEST_DENSITY, fontScale)
    val measurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr, cacheSize = 0)
    return layoutDiagram(d, measurer, TextStyle(fontFamily = FontCatalog.family(font)), widthDp * TEST_DENSITY, density)
}
