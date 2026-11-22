package com.ambientintent.olymp.ui.theme

import androidx.compose.ui.graphics.Color

/** App-owned brand colors from design-spec.json `theme.brandColors`; native ColorScheme roles stay untouched. */
object OlympColors {
    val trailBlue = Color(0xFF2F7DF6) // design-style: fixed-figma-color design-spec brandColors.trailBlue
    val trailOutline = Color(0xFFFFFFFF) // design-style: fixed-figma-color design-spec brandColors.trailOutline
    val waypointPeach = Color(0xFFF6C4A0) // design-style: fixed-figma-color design-spec brandColors.waypointPeach
    val waypointInk = Color(0xFF3A2414) // design-style: fixed-figma-color design-spec brandColors.waypointInk
    // Peach as text (dates, years) on the light glass: the fill peach is about 1.5:1 there, this is about 4.5:1.
    val peachText = Color(0xFFA65A2A) // design-style: fixed-figma-color design-spec brandColors.waypointPeach (text tone)
    // Summit passport: the gold of the summited pedestal (stage-pedestal-summited.glb, #F2C46B), deepened
    // to hold as an icon on the light glass.
    val summitGold = Color(0xFFC8962E) // design-style: fixed-figma-color design-spec brandColors.summitGold
    // The selection ring on light glass (white vanished against it).
    val selectionRing = Color(0xCC1F2328) // design-style: fixed-figma-color design-spec brandColors.waypointInk (ring tone)
    val placeholderStone = Color(0x2EFFFFFF) // design-style: fixed-figma-color design-spec brandColors.placeholderStone (white at 18%)
    // Profile steepness, as in Olymp: green < 10%, yellow < 20%, red from 20% (climb or descent). A little
    // softer than the system hues, which read muddy as tints on the muted glass.
    val gradeGentle = Color(0xFF5DBB78) // design-style: fixed-figma-color design-spec brandColors.gradeGentle
    val gradeModerate = Color(0xFFE8B93A) // design-style: fixed-figma-color design-spec brandColors.gradeModerate
    val gradeSteep = Color(0xFFE5604F) // design-style: fixed-figma-color design-spec brandColors.gradeSteep
    // The Weather tab's daylight curve: the sun on it by day, the moon (in its phase) after dark.
    val daylightSun = Color(0xFFFFD27A) // design-style: fixed-figma-color design-spec brandColors.daylightSun
    val daylightMoon = Color(0xFFE9ECF5) // design-style: fixed-figma-color design-spec brandColors.daylightMoon
}
