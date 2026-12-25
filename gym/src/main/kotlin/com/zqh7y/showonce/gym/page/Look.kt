package com.zqh7y.showonce.gym.page

/** Colours and direction of a page, the same in all kits. */
internal class Look(val dark: Boolean, val rtl: Boolean, val textScale: Float) {
    val page = pick(0xFFFFFFFF, 0xFF131418)
    val ink = pick(0xFF1B1C20, 0xFFECEDF1)
    val soft = pick(0xFF5E6168, 0xFFA9ACB4)
    val accent = pick(0xFF1F5FBF, 0xFF8AB4F8)
    val onAccent = pick(0xFFFFFFFF, 0xFF0B1B33)
    val card = pick(0xFFF1F3F6, 0xFF22242A)
    val line = pick(0xFFD9DCE1, 0xFF3A3D45)
    val scrim = 0x99000000.toInt()

    private fun pick(light: Long, night: Long): Int = (if (dark) night else light).toInt()
}
