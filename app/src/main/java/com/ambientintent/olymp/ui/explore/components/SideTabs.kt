package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
 * A vertical tab rail at the volume's lower left, beside the terrain: each tab switches what the
 * ornament below shows, one feature at a time. The selected tab is filled; the others are glass.
 */
@Composable
internal fun SideTabs(tabs: List<SideTab>) {
    Augment(
        anchor = NormalizedPoint3D.BottomLeftFront,
        alignment = AugmentContentAlignment.BottomRight,
        offset = DpOffset3D((-20).dp, (-24).dp, 0.dp),
        followViewpoints = ViewPoint.All,
        cornerRadius = 36.dp,
        enableMaterialBackground = true,
    ) {
        Column(
            Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                ) {
                    Icon(painter = painterResource(tab.icon), contentDescription = stringResource(tab.label))
                }
            }
        }
    }
}
