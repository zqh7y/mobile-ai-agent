package com.zqh7y.showonce.pages

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.MainActivity
import com.zqh7y.showonce.R
import com.zqh7y.showonce.chat.Report
import com.zqh7y.showonce.look.Paper
import com.zqh7y.showonce.model.RunEnd
import com.zqh7y.showonce.model.RunRecord
import com.zqh7y.showonce.pen.Ink
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Whoever sends a problem report has seen every letter of it before. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], qualifiers = "en-w411dp-h891dp-mdpi")
class ReportPageTest {
    /** Longer than the page is high. */
    private val text = Report.of(
        Report.Phone("1.0.0 (7)", "16 (36)", "Google Pixel 9"),
        emptyList(),
        List(60) { RunRecord("t$it", 1, 2, RunEnd.FAILED, it, 0, "NOT_FOUND") },
    )

    private fun nodes(v: View): List<SemanticsNode> = when (v) {
        is RootForTest -> all(v.semanticsOwner.rootSemanticsNode)
        is ViewGroup -> (0 until v.childCount).flatMap { nodes(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::all)

    private fun says(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    @Test
    fun `what is shared is what stands on the page, whole`() {
        val phone = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val shared = ArrayList<String>()
        phone.get().setContent { Paper(Ink.LIGHT) { ReportPage(text, share = { shared += it }, back = {}) } }
        shadowOf(Looper.getMainLooper()).idle()
        val page = nodes(phone.get().window.decorView)
        val share = page.first { phone.get().getString(R.string.report_share) in says(it) && it.config.getOrNull(SemanticsActions.OnClick) != null }
        share.config[SemanticsActions.OnClick].action?.invoke()
        assertThat(shared).containsExactly(text)
        assertThat(page.flatMap(::says)).contains(shared.single())
        phone.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    @Test
    fun `the other app gets this text and nothing else`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).get()
        activity.share(text)
        val asked = checkNotNull(shadowOf(activity).nextStartedActivity)

        @Suppress("DEPRECATION")
        val sent = checkNotNull(asked.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertThat(checkNotNull(sent.extras).keySet()).containsExactly(Intent.EXTRA_TEXT)
        assertThat(sent.getStringExtra(Intent.EXTRA_TEXT)).isEqualTo(text)
        assertThat(sent.data).isNull()
    }
}
