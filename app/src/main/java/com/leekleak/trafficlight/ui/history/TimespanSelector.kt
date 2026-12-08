package com.leekleak.trafficlight.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.components.iconToggleButton

@Composable
internal fun TimespanSelector(
    selectedTimespan: Timespan,
    onSelectTimespan: (Timespan) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthText = stringResource(R.string.months)
    val weekText = stringResource(R.string.weeks)
    val dayText = stringResource(R.string.days)
    val hourText = stringResource(R.string.hours)

    ButtonGroup(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        expandedRatio = 0.05f,
        overflowIndicator = {}
    ) {
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Month) },
            text = monthText,
            icon = { Icon(painterResource(R.drawable.calendar_month), null) },
            selected = selectedTimespan == Timespan.Month,
            weight = 1f,
        )
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Week) },
            text = weekText,
            icon = { Icon(painterResource(R.drawable.date_range), null) },
            selected = selectedTimespan == Timespan.Week,
            weight = 1f,
        )
    }
    ButtonGroup(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        expandedRatio = 0.05f,
        overflowIndicator = {}
    ) {
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Day) },
            text = dayText,
            icon = { Icon(painterResource(R.drawable.calendar_today), null) },
            selected = selectedTimespan == Timespan.Day,
            weight = 1f,
        )
        iconToggleButton(
            onSelect = { onSelectTimespan(Timespan.Hour) },
            text = hourText,
            icon = { Icon(painterResource(R.drawable.clock), null) },
            selected = selectedTimespan == Timespan.Hour,
            weight = 1f,
        )
    }
}
