package com.zqh7y.showonce.gym.page

import android.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

/** Simple signs in a 24 x 24 box, written as SVG paths so that every kit can draw the same ones. */
internal enum class Icon(
    val data: String,
    /** Points the other way when people read from right to left. */
    val mirrors: Boolean = false,
) {
    BACK("M15 4 L17 6 L11 12 L17 18 L15 20 L7 12 Z", mirrors = true),
    NEXT("M9 4 L7 6 L13 12 L7 18 L9 20 L17 12 Z", mirrors = true),
    MENU("M3 5 H21 V7.5 H3 Z M3 10.75 H21 V13.25 H3 Z M3 16.5 H21 V19 H3 Z"),
    MORE("M10 3 H14 V7 H10 Z M10 10 H14 V14 H10 Z M10 17 H14 V21 H10 Z"),
    CLOSE("M5 7 L7 5 L12 10 L17 5 L19 7 L14 12 L19 17 L17 19 L12 14 L7 19 L5 17 L10 12 Z"),
    CHECK("M4 12 L6 10 L10 14 L18 6 L20 8 L10 18 Z"),
    PLUS("M10.5 4 H13.5 V10.5 H20 V13.5 H13.5 V20 H10.5 V13.5 H4 V10.5 H10.5 Z"),
    MINUS("M4 10.5 H20 V13.5 H4 Z"),
    SEND("M3 4 L22 12 L3 20 L6 13 L14 12 L6 11 Z", mirrors = true),
    REPLY("M10 4 V9 C17 9 20 13 21 20 C18 16 15 14.5 10 14.5 V19.5 L3 11.75 Z", mirrors = true),
    SEARCH(
        "M10 3 A7 7 0 1 0 10 17 A7 7 0 1 0 10 3 Z M10 6 A4 4 0 1 1 10 14 A4 4 0 1 1 10 6 Z " +
            "M15 13.5 L21.5 20 L20 21.5 L13.5 15 Z",
    ),
    BELL(
        "M12 3 C8 3 6 6 6 10 V15 L4 18 H20 L18 15 V10 C18 6 16 3 12 3 Z " +
            "M10 19.5 H14 C14 21 13 22 12 22 C11 22 10 21 10 19.5 Z",
    ),
    STAR("M12 2.5 L14.9 8.9 L21.9 9.6 L16.6 14.3 L18.2 21.1 L12 17.5 L5.8 21.1 L7.4 14.3 L2.1 9.6 L9.1 8.9 Z"),
    HEART(
        "M12 21 L3.5 12.5 C1 10 1.5 5.5 5 4.3 C8 3.3 10.8 5 12 7.2 C13.2 5 16 3.3 19 4.3 C22.5 5.5 23 10 20.5 12.5 Z",
    ),
    BROKEN(
        "M11 20 L3.5 12.5 C1 10 1.5 5.5 5 4.3 C7.5 3.5 9.8 4.5 11 6 L9 11 L12 14 Z " +
            "M13 20 L20.5 12.5 C23 10 22.5 5.5 19 4.3 C16.5 3.5 14.2 4.5 13 6 L11.5 10.5 L14.5 13.5 Z",
    ),
    PLAY("M7 4 L20 12 L7 20 Z"),
    PAUSE("M6 4 H10 V20 H6 Z M14 4 H18 V20 H14 Z"),
    SKIP_BACK("M18 4 L8 12 L18 20 Z M5 4 H7.5 V20 H5 Z"),
    SKIP_NEXT("M6 4 L16 12 L6 20 Z M16.5 4 H19 V20 H16.5 Z"),
    PHONE(
        "M6 3 H10 L11.5 8 L9 10 C10 12.5 11.5 14 14 15 L16 12.5 L21 14 V18 " +
            "C21 20 19.5 21 18 21 C10 20.5 3.5 14 3 6 C3 4.5 4 3 6 3 Z",
    ),
    TRASH("M9 3 H15 V5 H20 V7 H4 V5 H9 Z M6 8.5 H18 L17 21 H7 Z"),
    SHARE("M12 2 L17 7 H13.5 V15 H10.5 V7 H7 Z M5 11 H8 V19 H16 V11 H19 V22 H5 Z"),
    PERSON("M12 3 A4.5 4.5 0 1 0 12 12 A4.5 4.5 0 1 0 12 3 Z M3 21 C3 16 7 14 12 14 C17 14 21 16 21 21 Z"),
    HOME("M12 3 L22 12 H19 V21 H14 V15 H10 V21 H5 V12 H2 Z"),
    GEAR("M12 2 L20.7 7 V17 L12 22 L3.3 17 V7 Z M12 8 A4 4 0 1 0 12 16 A4 4 0 1 0 12 8 Z"),
    CHAT("M3 4 H21 V16 H12 L7 21 V16 H3 Z"),
    PHOTO("M3 5 H21 V19 H3 Z M6 16 H18 L14 10 L11 14 L9 12 Z"),
    PIN(
        "M12 2 C7.5 2 4.5 5.5 4.5 9.5 C4.5 15 12 22 12 22 C12 22 19.5 15 19.5 9.5 C19.5 5.5 16.5 2 12 2 Z " +
            "M12 7 A2.7 2.7 0 1 0 12 12.4 A2.7 2.7 0 1 0 12 7 Z",
    ),
    DOWNLOAD("M10.5 3 H13.5 V11 H17.5 L12 17 L6.5 11 H10.5 Z M4 19 H20 V21.5 H4 Z"),
    UPLOAD("M10.5 17 H13.5 V9 H17.5 L12 3 L6.5 9 H10.5 Z M4 19 H20 V21.5 H4 Z"),
    FILE("M5 2 H14 L19 7 V22 H5 Z"),
    CLOCK("M12 2 A10 10 0 1 0 12 22 A10 10 0 1 0 12 2 Z M13.5 6 H11 V13 L16 16 L17.3 14 L13.5 11.7 Z"),
    CALENDAR("M4 5 H20 V21 H4 Z M6.5 10 V18.5 H17.5 V10 Z"),
    SUN(
        "M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 Z M11 1 H13 V5 H11 Z M11 19 H13 V23 H11 Z " +
            "M1 11 H5 V13 H1 Z M19 11 H23 V13 H19 Z",
    ),
    SOUND("M3 9 H7 L13 4 V20 L7 15 H3 Z M16 8 C18.5 10 18.5 14 16 16 Z", mirrors = true),
    MICROPHONE(
        "M12 2 A3 3 0 0 0 9 5 V11 A3 3 0 0 0 15 11 V5 A3 3 0 0 0 12 2 Z " +
            "M5 11 H7 C7 18 17 18 17 11 H19 C19 15.5 16.5 17.6 13.2 18 V22 H10.8 V18 C7.5 17.6 5 15.5 5 11 Z",
    ),
    TICKET("M2 6 H22 V10 C20 10 20 14 22 14 V18 H2 V14 C4 14 4 10 2 10 Z"),
    ;

    /** A shape inside a shape is a hole. */
    fun path(): Path =
        PathParser().parsePathString(data).toPath().asAndroidPath().apply { fillType = Path.FillType.EVEN_ODD }

    companion object {
        const val BOX = 24f
    }
}
