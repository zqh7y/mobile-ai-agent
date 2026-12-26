package com.zqh7y.showonce.brain

import com.google.common.truth.Truth.assertThat
import com.zqh7y.showonce.model.Box
import com.zqh7y.showonce.model.screen
import org.junit.Test

/** Nothing in an ad is pressed. But an ad on a page doesn't make the page an ad. */
class AdTest {
    /** A tablet gives an app that was made for phones only a part of its width. */
    @Test
    fun `a narrow page on a tablet with an ad on it is no ad`() {
        var download = 0
        var open = 0
        val page = screen("com.manuals", width = 2_560, height = 1_600) {
            window(box = Box(818, 0, 1_743, 1_600)) {
                group(box = Box(818, 160, 1_743, 1_480)) {
                    group(box = Box(850, 200, 1_711, 440)) {
                        text("Ad", box = Box(882, 245, 1_567, 283))
                        open = button("Open", box = Box(1_540, 336, 1_679, 432))
                    }
                    download = button("Download", id = "btn_download", box = Box(850, 628, 1_711, 724))
                }
            }
        }
        assertThat(Look(page).inAd(open)).isTrue()
        assertThat(Look(page).inAd(download)).isFalse()
    }
}
