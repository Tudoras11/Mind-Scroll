package ro.tudoras11.mindscroll.feature.feed

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

/**
 * Pagina pe care feed-ul s-a oprit, la ochi. `settledPage` vine cu circa jumătate de secundă mai târziu după butoane:
 * așteaptă și coada invizibilă a spring-ului. O mișcare mică, fără schimbarea paginii, nu schimbă valoarea.
 */
@Composable
internal fun rememberRestingPage(pager: PagerState): State<Int> {
    val resting = remember(pager) { mutableIntStateOf(pager.currentPage) }
    LaunchedEffect(pager) {
        snapshotFlow { if (abs(pager.currentPageOffsetFraction) < 0.01f) pager.currentPage else null }
            .collect { if (it != null) resting.intValue = it }
    }
    return resting
}

/**
 * Implicit, pager-ul oprește viteza rămasă de la un card care se derulează, deci un gest scurt nu mai schimbă pagina.
 * Aici viteza trece mai departe dacă gestul a mișcat mai mult pagina decât cardul: textul necitit nu se sare.
 */
@Composable
internal fun rememberCardScrollConnection(pager: PagerState): CardScrollConnection {
    val default = PagerDefaults.pageNestedScrollConnection(pager, Orientation.Vertical)
    return remember(default) { CardScrollConnection(default) }
}

/** Numără gestul de la atingere: derularea pornită de aplicație (deschiderea detaliului) vine tot ca `UserInput`. */
internal fun Modifier.countGestures(connection: CardScrollConnection) = pointerInput(connection) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        connection.reset()
    }
}

internal class CardScrollConnection(private val default: NestedScrollConnection) : NestedScrollConnection {
    private var card = 0f
    private var page = 0f

    fun reset() {
        card = 0f
        page = 0f
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        default.onPreScroll(available, source).also { if (source == NestedScrollSource.UserInput) page += abs(it.y) }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput) {
            card += abs(consumed.y)
            page += abs(available.y)
        }
        return default.onPostScroll(consumed, available, source)
    }

    override suspend fun onPreFling(available: Velocity): Velocity = default.onPreFling(available)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        return if (page > card) Velocity.Zero else default.onPostFling(consumed, available)
    }
}
