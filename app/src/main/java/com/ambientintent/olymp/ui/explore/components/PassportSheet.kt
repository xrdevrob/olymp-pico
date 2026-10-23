package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.CountryCatalogue
import com.ambientintent.olymp.domain.usecase.PassportUseCase
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

/**
 * The summit passport: every summit with a hike, by country, stamped once its hike has been walked
 * to the finish with Play the hike. Collecting all of them is the app's long goal.
 */
@Composable
internal fun PassportSheet(
    catalogues: List<CountryCatalogue>,
    summited: Set<String>,
    tally: PassportUseCase.Tally,
    onDismiss: () -> Unit,
) {
    Sheet(
        leadingAction = null,
        trailingAction = { SheetCloseButton(onClose = onDismiss) },
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.passport_title)) },
    ) {
        Column(
            Modifier.width(560.dp).heightIn(max = 680.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.passport_tally, tally.stamped, tally.total),
                style = PicoTheme.typography.titleMedium,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            Text(
                stringResource(if (tally.stamped == tally.total) R.string.passport_complete else R.string.passport_hint),
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
            catalogues.forEach { catalogue ->
                Text(
                    catalogue.name.text(),
                    style = PicoTheme.typography.titleSmall,
                    color = PicoTheme.colorScheme.labelPrimary,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                )
                catalogue.mountains.filter { it.hike != null }.forEach { mountain ->
                    val stamped = mountain.id in summited
                    ListItem(
                        modifier = Modifier.fillMaxWidth(),
                        headlineContent = { Text(mountain.name.text(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                stringResource(R.string.passport_row, mountain.hike!!.name.text(), meters(mountain.summitM)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            Icon(
                                painter = painterResource(if (stamped) R.drawable.ic_check_circle_fill else R.drawable.ic_mountain),
                                contentDescription = stringResource(if (stamped) R.string.passport_stamped else R.string.passport_open_stamp),
                                modifier = Modifier.size(24.dp),
                                tint = if (stamped) PicoTheme.colorScheme.passable else PicoTheme.colorScheme.labelTertiary,
                            )
                        },
                    )
                }
            }
        }
    }
}
