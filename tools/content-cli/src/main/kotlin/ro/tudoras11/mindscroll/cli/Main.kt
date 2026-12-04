package ro.tudoras11.mindscroll.cli

import java.io.File
import java.time.Instant
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val cmd = args.getOrNull(0)
    if (cmd !in setOf("validate", "build") || args.size != (if (cmd == "build") 3 else 2)) {
        System.err.println("Utilizare: validate <contentDir> | build <contentDir> <outDir>")
        exitProcess(2)
    }
    val root = File(args[1])
    val errors = ContentValidator().validate(root)
    if (errors.isNotEmpty()) {
        errors.forEach { System.err.println("${it.file}: ${it.message}") }
        System.err.println("${errors.size} erori.")
        exitProcess(1)
    }
    if (cmd == "validate") {
        println("Conținut valid: ${topicDirs(root).size} topicuri.")
    } else {
        val index = SiteBuilder().build(root, File(args[2]), Instant.now())
        println("Site construit: ${index.topics.size} topicuri în ${args[2]}.")
    }
}
