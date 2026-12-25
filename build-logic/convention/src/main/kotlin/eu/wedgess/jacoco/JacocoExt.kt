package eu.wedgess.jacoco

import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.ApplicationVariant
import com.android.build.api.variant.ScopedArtifacts
import eu.wedgess.config.libs
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

private const val COVERED_BUILD_TYPE = "debug"

internal fun Project.configureJacoco() {
    configure<JacocoPluginExtension> {
        toolVersion = this@configureJacoco.libs.findVersion("jacoco").get().toString()
    }

    val androidComponents = extensions.getByType<ApplicationAndroidComponentsExtension>()
    androidComponents.onVariants(androidComponents.selector().withBuildType(COVERED_BUILD_TYPE)) { variant ->
        val rawReport = registerCoverageReport(
            variant = variant,
            taskName = "rawCoverageReport",
            taskDescription = "Unit test coverage of every class in the application, with nothing excluded."
        ) { true }
        val eligibleReport = registerCoverageReport(
            variant = variant,
            taskName = "coverageReport",
            taskDescription = "Unit test coverage of eligible production code.",
            isIncluded = CoverageScope::isEligible
        )
        tasks.register<CoverageVerification>("coverageVerification") {
            group = "verification"
            description = "Fails when eligible coverage falls below config/coverage/minimums.properties."
            coverageReport.set(layout.file(eligibleReport.map { it.reports.xml.outputLocation.get().asFile }))
            minimums.set(rootProject.layout.projectDirectory.file("config/coverage/minimums.properties"))
            completeReport.set(layout.file(rawReport.map { it.reports.xml.outputLocation.get().asFile }))
            sources.set(layout.projectDirectory.dir("src/main/java"))
            summary.set(layout.buildDirectory.file("reports/jacoco/coverage-summary.md"))
            dependsOn(eligibleReport, rawReport)
        }
    }

    tasks.withType<Test>().configureEach {
        configure<JacocoTaskExtension> {
            // Robolectric loads classes without a code location
            // https://github.com/robolectric/robolectric/issues/2230
            isIncludeNoLocationClasses = true
            // https://github.com/gradle/gradle/issues/5184#issuecomment-391982009
            excludes = listOf("jdk.internal.*")
        }
    }
}

private fun Project.registerCoverageReport(
    variant: ApplicationVariant,
    taskName: String,
    taskDescription: String,
    isIncluded: (String) -> Boolean
): TaskProvider<ApplicationCoverageReport> {
    val unitTestTaskName = "test${variant.name.replaceFirstChar(Char::uppercase)}UnitTest"
    val report = tasks.register<ApplicationCoverageReport>(taskName) {
        group = "verification"
        description = taskDescription
        dependsOn(unitTestTaskName)
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
        classDirectories.from(
            applicationClassDirectories.map { directories ->
                directories.map { directory ->
                    directory.asFileTree.matching {
                        include { it.isDirectory || (it.name.endsWith(".class") && isIncluded(it.path)) }
                    }
                }
            },
            classJars.map { jars ->
                jars.map { jar ->
                    zipTree(jar).matching {
                        include { it.isDirectory || (it.name.endsWith(".class") && isIncluded(it.path)) }
                    }
                }
            }
        )
        sourceDirectories.from("src/main/java", "src/main/kotlin")
        executionData.from(
            layout.buildDirectory.file(
                "outputs/unit_test_code_coverage/${variant.name}UnitTest/$unitTestTaskName.exec"
            )
        )
    }
    variant.artifacts
        .forScope(ScopedArtifacts.Scope.PROJECT)
        .use(report)
        .toGet(
            ScopedArtifact.CLASSES,
            ApplicationCoverageReport::classJars,
            ApplicationCoverageReport::applicationClassDirectories
        )
    return report
}
