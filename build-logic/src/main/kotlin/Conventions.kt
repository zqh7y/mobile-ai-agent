import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

val Project.catalog: VersionCatalog
    get() = rootProject.extensions.getByType<VersionCatalogsExtension>().named("libs")

fun Project.libVersion(alias: String): String = catalog.findVersion(alias).get().requiredVersion

fun Project.lib(alias: String) = catalog.findLibrary(alias).get()
