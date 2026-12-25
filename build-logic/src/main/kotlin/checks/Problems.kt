package checks

import org.gradle.api.GradleException

/** Collects what is wrong and stops the build with one readable list. */
class Problems(private val check: String) {
    private val found = ArrayList<String>()

    fun add(what: String) {
        found += what
    }

    fun stopIfAny(why: String) {
        if (found.isEmpty()) return
        val list = found.distinct().sorted()
        throw GradleException("$check: ${list.size} problem(s). $why\n" + list.joinToString("\n") { "  - $it" })
    }
}
