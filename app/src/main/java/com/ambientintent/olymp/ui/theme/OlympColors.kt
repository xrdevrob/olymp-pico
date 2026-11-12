package com.ambientintent.olymp.ui.theme

import androidx.compose.ui.graphics.Color

/** App-owned brand colors from design-spec.json `theme.brandColors`; native ColorScheme roles stay untouched. */
object OlympColors {
    val trailBlue = Color(0xFF2F7DF6) // design-style: fixed-figma-color design-spec brandColors.trailBlue
    val trailOutline = Color(0xFFFFFFFF) // design-style: fixed-figma-color design-spec brandColors.trailOutline
    val waypointPeach = Color(0xFFF6C4A0) // design-style: fixed-figma-color design-spec brandColors.waypointPeach
    val waypointInk = Color(0xFF3A2414) // design-style: fixed-figma-color design-spec brandColors.waypointInk
    val placeholderStone = Color(0x2EFFFFFF) // design-style: fixed-figma-color design-spec brandColors.placeholderStone (white at 18%)
    // Profile steepness, as in Olymp: green < 10%, yellow < 20%, red from 20% (climb or descent).
    val gradeGentle = Color(0xFF34C759) // design-style: fixed-figma-color design-spec brandColors.gradeGentle
    val gradeModerate = Color(0xFFFFCC00) // design-style: fixed-figma-color design-spec brandColors.gradeModerate
    val gradeSteep = Color(0xFFFF3B30) // design-style: fixed-figma-color design-spec brandColors.gradeSteep
    // The Weather tab's daylight curve: the sun on it by day, the moon (in its phase) after dark.
    val daylightSun = Color(0xFFFFD27A) // design-style: fixed-figma-color design-spec brandColors.daylightSun
    val daylightMoon = Color(0xFFE9ECF5) // design-style: fixed-figma-color design-spec brandColors.daylightMoon
}
