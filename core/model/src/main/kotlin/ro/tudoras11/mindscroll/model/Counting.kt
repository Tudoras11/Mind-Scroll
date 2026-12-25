package ro.tudoras11.mindscroll.model

/** „1 card”, „12 carduri”, „20 de carduri”: româna cere „de” când ultimele două cifre nu sunt între 1 și 19. */
fun roCount(n: Int, one: String, many: String): String = when {
    n == 1 -> "1 $one"
    n == 0 || n % 100 in 1..19 -> "$n $many"
    else -> "$n de $many"
}
