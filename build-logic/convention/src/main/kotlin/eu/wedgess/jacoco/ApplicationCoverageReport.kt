package eu.wedgess.jacoco

import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Internal
import org.gradle.testing.jacoco.tasks.JacocoReport

/** A JaCoCo report whose classes come from the Android plugin instead of a guessed build folder. */
abstract class ApplicationCoverageReport : JacocoReport() {

    @get:Internal
    abstract val classJars: ListProperty<RegularFile>

    @get:Internal
    abstract val applicationClassDirectories: ListProperty<Directory>
}
