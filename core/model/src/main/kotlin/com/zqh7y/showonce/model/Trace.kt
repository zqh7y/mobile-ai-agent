package com.zqh7y.showonce.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Something that was noticed while the user showed a task. Lives in memory only and is gone when the steps exist. */
@Serializable
sealed interface Raw {
    val at: Long
}

@Serializable
enum class TouchKind {
    TAP,

    /** Two short ones at the same place, quickly: the heart for a film or a picture. */
    TWICE,
    HOLD,

    /** The finger moved: a scroll or a swipe. */
    MOVE,

    /** Two fingers. */
    PINCH,

    /** Somewhere outside the glass: the keyboard, a system bar, or anywhere when there is no glass. No place known. */
    OUTSIDE,
    ;

    /** It was meant for what lies under it. */
    val isPress: Boolean get() = this == TAP || this == TWICE || this == HOLD
}

@Serializable
@SerialName("touch")
data class RawTouch(
    override val at: Long,
    val kind: TouchKind,
    val x: Int = -1,
    val y: Int = -1,
    val toX: Int = -1,
    val toY: Int = -1,
    val millis: Long = 0,
    /** So long the finger stood still before it moved. It is a part of [millis]. */
    val stood: Long = 0,
    /** Where the finger came by between the first place and the last, in order. */
    val via: List<Dot> = emptyList(),
) : Raw

/** A point on the screen of this phone. */
@Serializable
data class Dot(val x: Int, val y: Int)

@Serializable
@SerialName("screen")
data class RawScreen(override val at: Long, val screen: Screen) : Raw

/** Android said that something was pressed. [node] is its index in the last screen, if it could be found there. */
@Serializable
@SerialName("click")
data class RawClick(override val at: Long, val packageName: String, val node: Int?, val hold: Boolean = false) : Raw

@Serializable
@SerialName("text")
data class RawText(override val at: Long, val packageName: String, val node: Int?, val text: String?, val password: Boolean = false) : Raw

@Serializable
enum class Key { BACK, HOME }

@Serializable
@SerialName("key")
data class RawKey(override val at: Long, val key: Key) : Raw

@Serializable
data class RawTrace(val events: List<Raw>)
