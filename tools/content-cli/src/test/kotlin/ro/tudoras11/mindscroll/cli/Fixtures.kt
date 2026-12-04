package ro.tudoras11.mindscroll.cli

import java.io.File
import java.nio.file.Files
import kotlin.test.assertTrue

/** Copie a fixture-ului valid într-un director temporar, ca testele să-l poată strica. */
fun okContent(): File {
    val src = File(requireNotNull(object {}.javaClass.getResource("/content-ok")).toURI())
    val dst = Files.createTempDirectory("content").toFile()
    src.copyRecursively(dst)
    return dst
}

fun File.edit(path: String, old: String, new: String) {
    val f = resolve(path)
    val text = f.readText()
    assertTrue(old in text, "'$old' lipsește din $path")
    f.writeText(text.replace(old, new))
}
