package com.zqh7y.showonce.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zqh7y.showonce.Pictures
import com.zqh7y.showonce.Seen
import com.zqh7y.showonce.pen.Ink
import com.zqh7y.showonce.service.over.Answer
import com.zqh7y.showonce.service.over.Bubble
import com.zqh7y.showonce.service.over.BubbleView
import com.zqh7y.showonce.service.over.Paper
import org.junit.Test
import com.zqh7y.showonce.service.R as ServiceR

class BubblePictures(private val seen: Seen) : Pictures(seen) {
    @Test
    fun `the bubble on top of other apps`() {
        show("bubble", 0..3)
        show("bubble-asks", 4..5)
    }

    private fun show(name: String, which: IntRange) {
        picture(name) {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
                for (i in which) {
                    AndroidView({ context ->
                        fun say(id: Int, vararg what: Any) = context.getString(id, *what)
                        val yes = listOf(ServiceR.string.choice_yes, ServiceR.string.choice_no).map { Answer(say(it)) {} }
                        val touched = listOf(Answer(say(ServiceR.string.choice_go_on)) {}, Answer(say(ServiceR.string.choice_stop)) {})
                        val all = listOf(
                            Bubble.Watching(3, {}, {}, {}),
                            Bubble.Paused(12, {}, {}),
                            Bubble.Working(say(ServiceR.string.bubble_of, 4, 6), 4 / 6f) {},
                            Bubble.Working(say(ServiceR.string.starts_in, if (seen.lang == "ru") "Утро" else "Morning", 2), 0f) {},
                            Bubble.Asking(say(ServiceR.string.did_it_work, if (seen.lang == "ru") "Начать смену" else "Go online"), yes) {},
                            Bubble.Asking(say(ServiceR.string.touched), touched, works = false),
                        )
                        BubbleView(Paper(context, Ink.LIGHT)).apply { show(all[i]) }
                    })
                }
            }
        }
    }
}
