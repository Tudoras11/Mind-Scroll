import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VersionCodeTest {
    @Test fun derivesCodeFromVersion() {
        assertEquals(10203, versionCode("1.2.3"))
        assertEquals(100, versionCode("0.1.0"))
    }

    @Test fun rejectsInvalidVersion() {
        listOf("", "1.2", "v1.2.3", "1.2.3-beta", "1.100.0").forEach { assertFailsWith<IllegalArgumentException>(it) { versionCode(it) } }
    }
}
