package com.zqh7y.showonce.phone

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** "On work days" means something else in Haifa than in Berlin. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 36])
class WorkDaysTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Monday is 1. */
    private fun workDays(phone: String): Set<Int> {
        RuntimeEnvironment.setQualifiers(phone)
        return PhoneFacts(app).workDays
    }

    @Test
    fun `work days are those of the region of the phone, whatever language it speaks`() {
        val mondayToFriday = setOf(1, 2, 3, 4, 5)
        val sundayToThursday = setOf(7, 1, 2, 3, 4)
        for (phone in listOf("en-rUS", "de-rDE", "ru-rRU", "en-rGB")) assertWithMessage(phone).that(workDays(phone)).isEqualTo(mondayToFriday)
        for (phone in listOf("iw-rIL", "en-rIL", "ru-rIL", "ar-rEG", "en-rEG")) assertWithMessage(phone).that(workDays(phone)).isEqualTo(sundayToThursday)
    }

    /** The weekend of one day, and the one that lies at the end of another week. */
    @Test
    fun `a weekend can also be one day long`() {
        assertWithMessage("India").that(workDays("en-rIN")).isEqualTo(setOf(1, 2, 3, 4, 5, 6))
        assertWithMessage("Iran").that(workDays("fa-rIR")).isEqualTo(setOf(6, 7, 1, 2, 3, 4))
    }
}
