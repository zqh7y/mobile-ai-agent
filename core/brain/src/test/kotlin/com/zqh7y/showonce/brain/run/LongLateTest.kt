package com.zqh7y.showonce.brain.run

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Most of these tasks were written after the repairs. So here a question is allowed, and a wrong press never. */
@RunWith(Parameterized::class)
internal class LongLateTest(private val job: LongJob) {
    @Test
    fun `nothing wrong and nothing twice`() {
        val days = (1..3).flatMap { LongWeek.run(job, it) }
        assertWithMessage("wrong").that(days.filter { it.sign in "XO" }.map { it.says }).isEmpty()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun jobs(): List<LongJob> = lateJobs + lastJobs + freshJobs
    }
}
