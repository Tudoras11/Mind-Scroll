/** `X.Y.Z` → `X*10000 + Y*100 + Z`; tag-urile `vX.Y.Z` dau astfel un versionCode strict crescător. */
fun versionCode(version: String): Int {
    val parts = Regex("""(\d+)\.(\d{1,2})\.(\d{1,2})""").matchEntire(version)?.destructured?.toList()
        ?: throw IllegalArgumentException("Versiune invalidă: $version (aștept X.Y.Z, cu Y și Z sub 100)")
    val (x, y, z) = parts.map(String::toInt)
    return x * 10000 + y * 100 + z
}
