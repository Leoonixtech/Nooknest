package com.nooknest.app.ui.theme

import androidx.compose.ui.graphics.Color

data class ThemeSeed(
  val name: String,
  val color: Color,
)

object Palettes {
  const val DYNAMIC_INDEX = -1

  val seeds: List<ThemeSeed> = listOf(
    ThemeSeed("Cobalt", Color(0xFF2B63F6)),
    ThemeSeed("Sage", Color(0xFF2E7D5B)),
    ThemeSeed("Coral", Color(0xFFE5534B)),
    ThemeSeed("Violet", Color(0xFF7B52E8)),
    ThemeSeed("Amber", Color(0xFFD97706)),
    ThemeSeed("Rose", Color(0xFFD83B77)),
    ThemeSeed("Teal", Color(0xFF0B8A8A)),
    ThemeSeed("Slate", Color(0xFF546375)),
  )

  fun seedAt(index: Int): ThemeSeed = seeds.getOrElse(index) { seeds.first() }
}
