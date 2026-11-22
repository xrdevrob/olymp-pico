package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.ui.theme.OlympButtons
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint

/** One tab of [SideTabs]: its icon and label, whether it is shown, and what picking it does. */
internal class SideTab(val icon: Int, val label: Int, val selected: Boolean, val onClick: () -> Unit)

/**
 * A two-way switch at the top of [SideTabs] (terrain | satellite): both options in one capsule, the
 * one on filled, so it reads as a setting with two positions rather than a button.
 */
internal class SideToggle(val options: List<Pair<Int, Int>>, val selected: Int, val onSelect: (Int) -> Unit)

/** A button under the tabs of [SideTabs] (zoom in, zoom out): an action, not a tab. */
internal class SideAction(val icon: Int, val label: Int, val enabled: Boolean = true, val filled: Boolean = false, val onClick: () -> Unit)

/**
 * A vertical tab rail beside the terrain, at the volume's lower left or, with [right], its lower
 * right. On the left, the hike's tabs switch what the ornament below shows, one feature at a time;
 * on the right, the map style (terrain or satellite) holds for every view. The selected tab is
 * filled; the others are glass.
 */
@Composable
internal fun SideTabs(
    tabs: List<SideTab>,
    right: Boolean = false,
    actions: List<List<SideAction>> = emptyList(),
    toggle: SideToggle? = null,
) {
    Augment(
        anchor = if (right) NormalizedPoint3D.BottomRightFront else NormalizedPoint3D.BottomLeftFront,
        alignment = if (right) AugmentContentAlignment.BottomLeft else AugmentContentAlignment.BottomRight,
        offset = DpOffset3D(if (right) 20.dp else (-20).dp, (-24).dp, 0.dp),
        followViewpoints = ViewPoint.All,
        cornerRadius = 36.dp,
        enableMaterialBackground = true,
    ) {
        Column(
            Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            toggle?.let { SwitchCapsule(it) }
            tabs.forEach { tab ->
                IconButton(
                    colors = if (tab.selected) {
                        IconButtonDefaults.iconButtonColors(
                            containerColor = PicoTheme.colorScheme.fillPrimary,
                            contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                        )
                    } else {
                        OlympButtons.iconColors()
                    },
                    onClick = tab.onClick,
                    // Read out as a tab, with whether it is the one shown.
                    modifier = Modifier.semantics {
                        role = Role.Tab
                        selected = tab.selected
                    },
                ) {
                    Icon(painter = painterResource(tab.icon), contentDescription = stringResource(tab.label))
                }
            }
            // Groups of actions, set apart from the tabs and from each other by a thin rule.
            val rule = PicoTheme.colorScheme.dividerLine
            actions.filter { it.isNotEmpty() }.forEachIndexed { i, group ->
                if (i > 0 || tabs.isNotEmpty() || toggle != null) Canvas(Modifier.width(24.dp).height(1.dp)) { drawRect(rule) }
                group.forEach { action ->
                    IconButton(
                        colors = if (action.filled) {
                            IconButtonDefaults.iconButtonColors(
                                containerColor = PicoTheme.colorScheme.fillPrimary,
                                contentColor = PicoTheme.colorScheme.labelPrimaryLight,
                            )
                        } else {
                            OlympButtons.iconColors()
                        },
                        enabled = action.enabled,
                        onClick = action.onClick,
                    ) {
                        Icon(painter = painterResource(action.icon), contentDescription = stringResource(action.label))
                    }
                }
            }
        }
    }
}

/** [SideToggle]'s capsule: a recessed track with the options stacked, the one on filled. */
@Composable
private fun SwitchCapsule(toggle: SideToggle) {
    Column(
        Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(PicoTheme.colorScheme.fillSecondary)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        toggle.options.forEachIndexed { i, (icon, label) ->
            val on = i == toggle.selected
            IconButton(
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (on) PicoTheme.colorScheme.fillPrimary else Color.Transparent,
                    contentColor = if (on) PicoTheme.colorScheme.labelPrimaryLight else PicoTheme.colorScheme.labelSecondary,
                ),
                onClick = { if (!on) toggle.onSelect(i) },
                // Read out as one of two options, with whether it is the one on.
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    selected = on
                },
            ) {
                Icon(painter = painterResource(icon), contentDescription = stringResource(label))
            }
        }
    }
}
