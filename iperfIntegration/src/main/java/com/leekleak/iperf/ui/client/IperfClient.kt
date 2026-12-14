package com.leekleak.iperf.ui.client

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leekleak.core.R
import com.leekleak.core.charts.SpeedGraph
import com.leekleak.core.ui.components.CategoryTitleSmallText
import com.leekleak.core.ui.components.FancyDialog
import com.leekleak.core.ui.components.SearchField
import com.leekleak.core.ui.components.SettingsCategoryColumn
import com.leekleak.core.ui.components.iconToggleButton
import com.leekleak.core.ui.components.rememberSyncedIntInput
import com.leekleak.core.ui.navigation.Navigator
import com.leekleak.core.ui.theme.card
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.DataSize
import com.leekleak.core.util.DataSizeUnit
import com.leekleak.core.util.animateAlignmentAsState
import com.leekleak.core.util.formattedParts
import com.leekleak.iperf.IperfSide
import com.leekleak.iperf.data.IPerfEntry
import com.leekleak.iperf.ui.PlayButton
import com.leekleak.iperf.ui.logs.IperfLogScreenKey
import org.koin.compose.viewmodel.koinViewModel
import java.util.UUID

enum class IperfProtocol {
    TCP, UDP // SCTP should also be here, but it doesn't work and no one uses it either way
}

enum class IperfDirection {
    UPLOAD, DOWNLOAD
}

@Composable
fun ClientScreen(
    navigator: Navigator,
    myIp: String?,
    viewModel: IperfClientVM = koinViewModel(),
) {
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState

    if (uiState.showEntrySelector) {
        EntrySelectorComponent(
            onDismissRequest = { viewModel.setShowEntrySelector(false) },
            entries = uiState.entries,
            selectEntry = viewModel::selectEntry,
            setShowEntryEdit = {
                viewModel.setEditEntry(it)
                viewModel.setShowEntryCreator(true)
            },
            setShowEntryDeletion = {
                viewModel.setEditEntry(it)
                viewModel.setShowEntryDeletion(true)
            },
            setShowEntryCreator = { viewModel.setShowEntryCreator(true) }
        )
    }

    if (uiState.showEntryDeletion) {
        uiState.editEntry?.let { entry ->
            EntryDeletionComponent(
                onDismissRequest = { viewModel.setShowEntryDeletion(false) },
                deleteEntry = {
                    viewModel.deleteEntry(entry)
                    viewModel.setShowEntryCreator(false)
                    viewModel.setEditEntry(null)
                }
            )
        }
    }

    if (uiState.showEntryCreator) {
        EntryCreatorComponent(
            onDismissRequest = {
                viewModel.setShowEntryCreator(false)
                viewModel.setEditEntry(null)
            },
            entry = uiState.editEntry,
            selectEntry = viewModel::selectEntry,
            myIp = myIp
        )
    }

    if (uiState.showTestSettings) {
        TestSettingsComponent(
            onDismissRequest = { viewModel.setShowTestSettings(false) },
            selectedProtocol = uiState.selectedProtocol,
            onProtocolSelected = viewModel::setSelectedProtocol,
            selectedDirection = uiState.selectedDirection,
            onDirectionSelected = viewModel::setSelectedDirection,
            bandwidth = uiState.bandwidth,
            bandwidthUnit = uiState.bandwidthUnit,
            onBandwidthChanged = viewModel::setBandwidth,
            onBandwidthUnitChanged = viewModel::setBandwidthUnit,
            parallelStreams = uiState.parallelStreams,
            onParallelStreamsChanged = viewModel::setParallelStreams,
            testDuration = uiState.testDuration,
            onTestDurationChanged = viewModel::setTestDuration,
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Button(
            modifier = Modifier
                .padding(top = 4.dp)
                .heightIn(min = 48.dp)
                .align(Alignment.TopCenter),
            shape = MaterialTheme.shapes.medium,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                viewModel.setShowEntrySelector(true)
            },
            contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 8.dp, bottom = 4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.selectedEntry == null) {
                    Text(text = stringResource(R.string.no_server_selected))
                } else {
                    Column {
                        Text(uiState.selectedEntry!!.name, fontWeight = FontWeight.Bold)
                        Text(uiState.selectedEntry!!.ip + ":" + uiState.selectedEntry!!.port)
                    }
                }
                Icon(painterResource(R.drawable.arrow_drop_down), null)
            }
        }

        val iPerfRunning = uiState.isIperfRunning
        val graphColor by animateColorAsState(
            if (iPerfRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
        )

        SpeedGraph(
            modifier = Modifier
                .fillMaxHeight(0.5f)
                .align(Alignment.BottomCenter),
            data = uiState.speedData,
            graphColor = graphColor,
        )

        val alignment by animateAlignmentAsState(if (iPerfRunning) Alignment.BottomCenter else Alignment.Center)

        val context = LocalContext.current
        PlayButton(
            modifier = Modifier.padding(64.dp).align(alignment),
            enabled = uiState.selectedEntry != null,
            isIperfRunning = uiState.isIperfRunning,
            isIperfStopping = uiState.isIperfStopping,
            onStartTest = { viewModel.startTest(context) },
            onStopTest = { viewModel.stopTest() }
        )

        AnimatedVisibility(
            visible = iPerfRunning,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val currentItem = uiState.speedData.lastOrNull() ?: return@AnimatedVisibility
            val text = DataSize(byteValue = currentItem.toLong()/8).formattedParts(extraPrecision = true, speed = true, inBits = true)

            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val width by animateFloatAsState(
                targetValue = if (pressed) 55f else 50f,
                animationSpec = spring()
            )
            val weight by animateFloatAsState(if (pressed) 800f else 500f, spring())
            val fontFamily1 = remember(weight, width) { googleSans(weight = weight, width = width, roundness = 60f) }

            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 256.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        onClick = {},
                        indication = null
                    ),
                textAlign = TextAlign.Center,
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(fontFamily = fontFamily1, fontSize = 88.sp)) {
                        append("${text.first}${text.second}")
                    }
                    withStyle(style = SpanStyle(fontFamily = fontFamily1, fontSize = 42.sp)) {
                        appendLine(text.third)
                    }
                }
            )
        }

        Row(Modifier.align(Alignment.BottomCenter)) {
            AnimatedVisibility(
                visible = !iPerfRunning,
                enter = fadeIn(tween(delayMillis = 300)) + expandHorizontally(tween(300)),
                exit = fadeOut(tween(300)) + shrinkHorizontally(tween(delayMillis = 300))
            ) {
                Button(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    viewModel.setShowTestSettings(true)
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.settings), null)
                        Text(
                            modifier = Modifier.padding(start = 8.dp),
                            text = stringResource(R.string.settings)
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            AnimatedVisibility(
                visible = uiState.hasLogEvents,
                enter = fadeIn(tween(delayMillis = 300)) + expandHorizontally(tween(300)),
                exit = fadeOut(tween(300)) + shrinkHorizontally(tween(delayMillis = 300))
            ) {
                FilledTonalButton(
                    onClick = { navigator.goTo(IperfLogScreenKey(IperfSide.CLIENT)) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.text_snippet), null)
                        Text(
                            modifier = Modifier.padding(start = 8.dp),
                            text = stringResource(R.string.logs)
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun EntrySelectorComponent(
    onDismissRequest: () -> Unit,
    entries: List<IPerfEntry>,
    selectEntry: (IPerfEntry) -> Unit,
    setShowEntryEdit: (IPerfEntry) -> Unit,
    setShowEntryDeletion: (IPerfEntry) -> Unit,
    setShowEntryCreator: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    FancyDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.select_server),
        icon = R.drawable.language,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Spacer(Modifier)
        SettingsCategoryColumn {
            entries.forEach {
                var showDropdown by remember { mutableStateOf(false) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .card(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                selectEntry(it)
                                onDismissRequest()
                            },
                            onLongClick = {
                                showDropdown = true
                            }
                        )
                        .padding(vertical = 8.dp, horizontal = 12.dp)
                ) {
                    Text(text = it.name)
                    Text(text = it.ip + ":" + it.port)
                    DropdownMenu(
                        expanded = showDropdown,
                        onDismissRequest = { showDropdown = false },
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            leadingIcon = { Icon(painterResource(R.drawable.edit), null) },
                            onClick = {
                                showDropdown = false
                                setShowEntryEdit(it)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            leadingIcon = { Icon(painterResource(R.drawable.deleted), null) },
                            onClick = {
                                showDropdown = false
                                setShowEntryDeletion(it)
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .card(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        setShowEntryCreator()
                    })
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.add), null)
                Text(stringResource(R.string.add_server))
            }
        }
    }
}

@Composable
private fun EntryCreatorComponent(
    onDismissRequest: () -> Unit,
    entry: IPerfEntry?,
    selectEntry: (IPerfEntry) -> Unit,
    myIp: String?,
) {
    val nameFieldState = rememberTextFieldState(entry?.name ?: "")
    var nameFieldError: String? by remember { mutableStateOf(null) }
    val ipFieldState = rememberTextFieldState(entry?.ip ?: myIp?.replaceAfterLast(".", "").orEmpty())
    var ipFieldError: String? by remember { mutableStateOf(null) }
    val portFieldState = rememberTextFieldState(entry?.port ?: "5201")
    var portFieldError: String? by remember { mutableStateOf(null) }

    val emptyNameError = stringResource(R.string.name_cannot_be_empty)
    //val invalidIpError = stringResource(R.string.invalid_ip_address) Not worth checking as ip address could also be a domain name
    val invalidPortError = stringResource(R.string.invalid_port)
    FancyDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.add_server),
        icon = R.drawable.add,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        actionButton = {
            Button(onClick = {
                val name = nameFieldState.text.toString().trim()
                val validName = name.isNotBlank()

                val ip = ipFieldState.text.toString().trim()

                val validPort = portFieldState.text.toString().split("-").all {
                     val port = it.toIntOrNull()
                     port != null && port in 0..65535
                }

                nameFieldError = if (!validName) { emptyNameError } else null
                portFieldError = if (!validPort) { invalidPortError } else null
                if (validName && validPort) {
                    selectEntry(
                        entry?.copy(
                            name = name,
                            ip = ip,
                            port = portFieldState.text.toString()
                        ) ?: IPerfEntry(
                            uuid = UUID.randomUUID().toString(),
                            name = name,
                            ip = ip,
                            port = portFieldState.text.toString(),
                            selected = true
                        )
                    )
                    onDismissRequest()
                }
            }) {
                Text(stringResource(R.string.save))
            }
        }
    ) {
        Column {
            CategoryTitleSmallText(stringResource(R.string.server_name))
            SearchField(
                textFieldState = nameFieldState,
                placeholder = stringResource(R.string.my_server),
                isError = nameFieldError
            )
        }
        Column {
            CategoryTitleSmallText(stringResource(R.string.server_address))
            val placeholderIP = myIp?.replaceAfterLast(".", "xxx")
            SearchField(
                textFieldState = ipFieldState,
                placeholder = placeholderIP ?: "192.168.xxx.xxx",
                isError = ipFieldError
            )
        }
        Column {
            CategoryTitleSmallText(stringResource(R.string.network_port))
            SearchField(
                textFieldState = portFieldState,
                placeholder = "5201",
                isError = portFieldError
            )
        }
    }
}

@Composable
private fun EntryDeletionComponent(
    onDismissRequest: () -> Unit,
    deleteEntry: () -> Unit
) {
    FancyDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.remove_server),
        icon = R.drawable.deleted,
        actionButton = {
            Button(onClick = {
                deleteEntry()
                onDismissRequest()
            }) {
                Text(stringResource(R.string.remove))
            }
        }
    ) {
        Text(stringResource(R.string.remove_server_question))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestSettingsComponent(
    onDismissRequest: () -> Unit,
    selectedProtocol: IperfProtocol,
    onProtocolSelected: (IperfProtocol) -> Unit,
    selectedDirection: IperfDirection,
    onDirectionSelected: (IperfDirection) -> Unit,
    bandwidth: Int,
    bandwidthUnit: DataSizeUnit,
    onBandwidthChanged: (Int) -> Unit,
    onBandwidthUnitChanged: (DataSizeUnit) -> Unit,
    parallelStreams: Int,
    onParallelStreamsChanged: (Int) -> Unit,
    testDuration: Int,
    onTestDurationChanged: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            val uploadText = stringResource(R.string.upload)
            val downloadText = stringResource(R.string.download)
            CategoryTitleSmallText(stringResource(R.string.direction))
            ButtonGroup(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    4.dp,
                    Alignment.CenterHorizontally
                ),
                overflowIndicator = {}
            ) {
                iconToggleButton(
                    selected = selectedDirection == IperfDirection.UPLOAD,
                    onSelect = { onDirectionSelected(IperfDirection.UPLOAD) },
                    text = uploadText,
                    icon = { Icon(painterResource(R.drawable.arrow_upward_alt), null) },
                    weight = 1f
                )
                iconToggleButton(
                    selected = selectedDirection == IperfDirection.DOWNLOAD,
                    onSelect = { onDirectionSelected(IperfDirection.DOWNLOAD) },
                    text = downloadText,
                    icon = { Icon(painterResource(R.drawable.arrow_downward_alt), null) },
                    weight = 1f
                )
            }

            CategoryTitleSmallText(stringResource(R.string.protocol))
            ButtonGroup(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    4.dp,
                    Alignment.CenterHorizontally
                ),
                overflowIndicator = {}
            ) {
                iconToggleButton(
                    selected = selectedProtocol == IperfProtocol.TCP,
                    onSelect = { onProtocolSelected(IperfProtocol.TCP) },
                    text = "TCP",
                    weight = 1f
                )
                iconToggleButton(
                    selected = selectedProtocol == IperfProtocol.UDP,
                    onSelect = { onProtocolSelected(IperfProtocol.UDP) },
                    text = "UDP",
                    weight = 1f
                )
            }

            AnimatedVisibility(visible = selectedProtocol == IperfProtocol.UDP) {
                val bandwidthState = rememberSyncedIntInput(bandwidth, onChange = onBandwidthChanged)

                Column {
                    CategoryTitleSmallText(stringResource(R.string.bandwidth))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BasicTextField(
                            state = bandwidthState,
                            modifier = Modifier
                                .weight(1f)
                                .card()
                                .background(colorScheme.background)
                                .padding(8.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                            cursorBrush = SolidColor(colorScheme.onSurface),
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                        Button(
                            onClick = {
                                onBandwidthUnitChanged(
                                    when (bandwidthUnit) {
                                        DataSizeUnit.GB -> DataSizeUnit.KB
                                        DataSizeUnit.KB -> DataSizeUnit.MB
                                        else -> DataSizeUnit.GB
                                    }
                                )
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text(bandwidthUnit.name)
                        }
                    }
                }
            }

            val parallelStreamsState = rememberSyncedIntInput(
                parallelStreams,
                onChange = onParallelStreamsChanged,
            )

            Column {
                CategoryTitleSmallText(stringResource(R.string.parallel_streams))
                BasicTextField(
                    state = parallelStreamsState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .card()
                        .background(colorScheme.background)
                        .padding(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                    cursorBrush = SolidColor(colorScheme.onSurface),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }

            val testDurationState = rememberSyncedIntInput(
                testDuration,
                onChange = onTestDurationChanged,
            )

            Column {
                CategoryTitleSmallText(stringResource(R.string.test_duration))
                BasicTextField(
                    state = testDurationState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .card()
                        .background(colorScheme.background)
                        .padding(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = typography.bodyLarge.copy(color = colorScheme.onSurface),
                    cursorBrush = SolidColor(colorScheme.onSurface),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        }
    }
}
