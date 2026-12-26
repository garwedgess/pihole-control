package eu.wedgess.jacoco

private const val APPLICATION_PACKAGE = "eu/wedgess/piholecontrol/"

/**
 * Decides which compiled classes count towards eligible production coverage.
 *
 * Only two kinds of class are left out: code written by a generator, and Compose functions that
 * only draw. Everything else counts, whether or not it is easy to test.
 * docs/remediation/coverage-exclusions.md explains every rule.
 */
internal object CoverageScope {

    private val generatedClasses = listOf(
        // Android resources
        Regex(""".*/R(\$.*)?"""),
        Regex(""".*/(BuildConfig|Manifest)(\$.*)?"""),
        // Hilt and Dagger
        Regex("""(dagger/hilt|hilt_aggregated_deps)/.*"""),
        Regex(""".*/(Hilt_|Dagger)[^/]*"""),
        Regex(""".*/[^/]*(_Factory|_MembersInjector|_HiltModules|_GeneratedInjector|_HiltComponents|_AssistedFactory)([_$][^/]*)?"""),
        Regex(""".*/[^/]*_(Provide|Bind|Impl_Factory)[^/]*Factory(\$.*)?"""),
        Regex(""".*/[^/]*_ComponentTreeDeps"""),
        // SQLDelight queries and protobuf messages
        Regex(
            APPLICATION_PACKAGE +
                """(Connection|ConnectionQueries|ConnectionTriggersQueries|data/PiHoleControlDatabase|data/app/.*)(\$.*)?"""
        ),
        Regex("""${APPLICATION_PACKAGE}data/model/UserPreferences(OrBuilder|OuterClass)?(\$.*)?""")
    )

    private val drawingClasses = listOf(
        // Lambdas and top-level functions of Compose files. Classes in the same folders still count.
        Regex(""".*/ComposableSingletons\$.*"""),
        Regex("""${APPLICATION_PACKAGE}presentation/(.*/)?(view|components|compose|tabs)/(.*/)?[^/$]*Kt(\$.*)?"""),
        Regex("""${APPLICATION_PACKAGE}utils/(vico/MarkerUtils|extensions/BorderExt)Kt(\$.*)?"""),
        Regex("""${APPLICATION_PACKAGE}utils/extensions/Border(\$.*)?"""),
        // Colours, sizes and type styles
        Regex("""${APPLICATION_PACKAGE}presentation/theme/.*"""),
        // Sample data for Android Studio previews
        Regex(""".*/[^/]*Preview(s)?(Param|Params|Provider|Parameters|ParameterProvider)(\$.*)?""")
    )

    // Files matched above whose functions calculate, or connect state to the screen.
    private val filesWithBehaviour = listOf(
        "DonutChartUtilsKt",
        "DonutChartCollectionExtKt",
        "PiHoleControlAppKt"
    )

    fun isEligible(classFilePath: String): Boolean {
        val className = classFilePath.removeSuffix(".class")
        val fileName = className.substringAfterLast('/').substringBefore('$')
        val isGenerated = generatedClasses.any { it.matches(className) }
        // A navigation folder connects state to the screen, also where it lies under one that only draws.
        val isDrawing = drawingClasses.any { it.matches(className) } &&
            fileName !in filesWithBehaviour && !("/navigation/" in className && "/tabs/" in className)
        return !isGenerated && !isDrawing
    }
}
