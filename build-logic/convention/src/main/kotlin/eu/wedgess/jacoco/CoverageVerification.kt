package eu.wedgess.jacoco

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Prints coverage for each architectural layer and fails when a layer is below its recorded minimum,
 * or when the reports no longer contain the application.
 */
abstract class CoverageVerification : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val coverageReport: RegularFileProperty

    /** The report with nothing excluded. Every source file has to be in it. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val completeReport: RegularFileProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val minimums: RegularFileProperty

    @get:OutputFile
    abstract val summary: RegularFileProperty

    @TaskAction
    fun verify() {
        val requiredValues = Properties().apply { minimums.get().asFile.inputStream().use(::load) }
        val classes = readClasses(coverageReport.get().asFile)
        val coverageByLayer = buildMap {
            put("overall", classes.values.total())
            Layer.values().forEach { layer ->
                put(layer.propertyName, classes.filterKeys { Layer.of(it) == layer }.values.total())
            }
        }

        val table = buildString {
            appendLine("| Scope | Lines | Line coverage | Branches | Branch coverage |")
            appendLine("|---|---|---|---|---|")
            coverageByLayer.forEach { (layer, coverage) ->
                appendLine(
                    "| $layer | ${coverage.coveredLines}/${coverage.totalLines} | ${coverage.linePercentage.format()} " +
                        "| ${coverage.coveredBranches}/${coverage.totalBranches} | ${coverage.branchPercentage.format()} |"
                )
            }
        }
        summary.get().asFile.writeText(table)
        logger.lifecycle(table)

        val minimumClassCount = requiredValues.getProperty("classes").toInt()
        val unreported = unreportedSources()
        val failures = buildList {
            if (unreported.isNotEmpty()) {
                add("not in the report at all: ${unreported.joinToString()}")
            }
            if (classes.size < minimumClassCount) {
                add("the report holds ${classes.size} classes, expected at least $minimumClassCount")
            }
            coverageByLayer.forEach { (layer, coverage) ->
                val minimumLine = requiredValues.getProperty("$layer.line").toDouble()
                val minimumBranch = requiredValues.getProperty("$layer.branch").toDouble()
                if (coverage.linePercentage < minimumLine) {
                    add("$layer line coverage is ${coverage.linePercentage.format()}, minimum $minimumLine%")
                }
                if (coverage.branchPercentage < minimumBranch) {
                    add("$layer branch coverage is ${coverage.branchPercentage.format()}, minimum $minimumBranch%")
                }
            }
        }
        if (failures.isNotEmpty()) {
            throw GradleException("Coverage verification failed:\n" + failures.joinToString("\n") { " - $it" })
        }
    }

    private fun readClasses(report: File): Map<String, Coverage> =
        elements(report, "class").associate { it.getAttribute("name") to it.readCoverage() }

    /** A file that only declares something has no code to report. There is none today, so there is no list of them. */
    private fun unreportedSources(): List<String> {
        val reported = elements(completeReport.get().asFile, "sourcefile")
            .map { "${(it.parentNode as Element).getAttribute("name")}/${it.getAttribute("name")}" }
            .toSet()
        val root = sources.get().asFile
        return root.walk()
            .filter { it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filterNot(reported::contains)
            .sorted()
            .toList()
    }

    private fun elements(report: File, tag: String): List<Element> {
        val documentBuilder = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }.newDocumentBuilder()
        val found = documentBuilder.parse(report).getElementsByTagName(tag)
        return (0 until found.length).map { found.item(it) as Element }
    }

    private fun Element.readCoverage(): Coverage {
        val counters = (0 until childNodes.length)
            .mapNotNull { childNodes.item(it) as? Element }
            .filter { it.tagName == "counter" }
            .associateBy { it.getAttribute("type") }
        fun read(type: String, attribute: String) = counters[type]?.getAttribute(attribute)?.toInt() ?: 0
        return Coverage(
            coveredLines = read("LINE", "covered"),
            missedLines = read("LINE", "missed"),
            coveredBranches = read("BRANCH", "covered"),
            missedBranches = read("BRANCH", "missed")
        )
    }
}

private enum class Layer(val propertyName: String) {
    DOMAIN("domain"),
    VIEW_MODELS("viewModels"),
    NETWORKING("networking"),
    DATA("data"),
    OTHER("other");

    companion object {
        private const val APPLICATION_PACKAGE = "eu/wedgess/piholecontrol/"
        private val networkingPackages = listOf("data/api/", "data/network/", "data/utils/", "di/NetworkModule")

        fun of(className: String): Layer {
            val path = className.removePrefix(APPLICATION_PACKAGE)
            return when {
                path.startsWith("domain/") -> DOMAIN
                "ViewModel" in path.substringAfterLast('/').substringBefore('$') -> VIEW_MODELS
                networkingPackages.any(path::startsWith) -> NETWORKING
                path.startsWith("data/") -> DATA
                else -> OTHER
            }
        }
    }
}

private data class Coverage(
    val coveredLines: Int,
    val missedLines: Int,
    val coveredBranches: Int,
    val missedBranches: Int
) {
    val totalLines = coveredLines + missedLines
    val totalBranches = coveredBranches + missedBranches
    val linePercentage = percentage(coveredLines, totalLines)
    val branchPercentage = percentage(coveredBranches, totalBranches)

    private fun percentage(covered: Int, total: Int) = if (total == 0) 100.0 else covered * 100.0 / total
}

private fun Collection<Coverage>.total() = Coverage(
    coveredLines = sumOf { it.coveredLines },
    missedLines = sumOf { it.missedLines },
    coveredBranches = sumOf { it.coveredBranches },
    missedBranches = sumOf { it.missedBranches }
)

private fun Double.format() = String.format(Locale.ROOT, "%.1f%%", this)
