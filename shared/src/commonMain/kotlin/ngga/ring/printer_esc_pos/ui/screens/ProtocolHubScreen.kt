package ngga.ring.printer_esc_pos.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ngga.ring.printer.catalog.PrinterProtocol
import ngga.ring.printer.catalog.SupportedPrinterSpec
import ngga.ring.printer.model.PrinterConfig
import ngga.ring.printer.model.PrinterConnection
import ngga.ring.printer.ui.components.ThermalReceiptPreview
import ngga.ring.printer.util.preview.PreviewResult
import ngga.ring.printer_esc_pos.ui.components.ConnectionStatusBadge
import ngga.ring.printer_esc_pos.ui.components.HexDumpViewer
import ngga.ring.printer_esc_pos.ui.components.PrintStatusBanner
import ngga.ring.printer_esc_pos.ui.theme.LocalThemeIsDark
import ngga.ring.printer_esc_pos.viewmodel.PrinterViewModel

/**
 * Multi-protocol interactive studio and official printer catalog explorer for
 * `:printer:cpcl`, `:printer:starprnt`, TSPL (`:printer:esc_pos`), and `KmpPrinterCatalog`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtocolHubScreen(
    viewModel: PrinterViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val config by viewModel.config.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val printStatus by viewModel.printStatus.collectAsState()
    val isPrinting by viewModel.isPrinting.collectAsState()
    val activeProtocol by viewModel.activeStudioProtocol.collectAsState()
    val asciiPreview by viewModel.protocolAsciiPreview.collectAsState()
    val hexPreview by viewModel.protocolHexPreview.collectAsState()
    val byteCount by viewModel.protocolByteCount.collectAsState()
    val protocolPreviewResult by viewModel.protocolPreviewResult.collectAsState()
    val selectedSpec by viewModel.selectedCatalogSpec.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Studio, 1 = Catalog

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Protocols & Catalog",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "CPCL · StarPRNT · TSPL · KmpPrinterCatalog",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    ConnectionStatusBadge(connectionState = connectionState)
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProtocolHeroCard(
                config = config,
                selectedSpec = selectedSpec,
                counts = viewModel.catalogProtocolCounts,
                onUseVirtual = { viewModel.useVirtualDemoPrinter() },
                onJumpToProtocolCatalog = { protocol ->
                    viewModel.setCatalogProtocolFilter(protocol)
                    selectedTab = 1
                }
            )

            PrintStatusBanner(
                status = printStatus,
                onDismiss = viewModel::resetPrintStatus,
                modifier = Modifier.fillMaxWidth()
            )

            SegmentedHubTabs(
                selectedTab = selectedTab,
                totalCatalogCount = viewModel.catalogProtocolCounts.values.sum(),
                onTabSelected = { selectedTab = it }
            )

            if (selectedTab == 0) {
                ProtocolStudioSection(
                    viewModel = viewModel,
                    activeProtocol = activeProtocol,
                    asciiPreview = asciiPreview,
                    hexPreview = hexPreview,
                    byteCount = byteCount,
                    previewResult = protocolPreviewResult,
                    isPrinting = isPrinting
                )
            } else {
                PrinterCatalogSection(
                    viewModel = viewModel,
                    selectedSpec = selectedSpec,
                    onApplied = { selectedTab = 0 }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtocolHeroCard(
    config: PrinterConfig,
    selectedSpec: SupportedPrinterSpec?,
    counts: Map<PrinterProtocol, Int>,
    onUseVirtual: () -> Unit,
    onJumpToProtocolCatalog: (PrinterProtocol) -> Unit
) {
    val isDark = LocalThemeIsDark.current
    val gradientColors = if (isDark) {
        listOf(Color(0xFF0E3527), Color(0xFF13262E))
    } else {
        listOf(Color(0xFFE0F7EE), Color(0xFFE2F1F8))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACTIVE TARGET",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = config.name.ifBlank { "Virtual Demo Printer" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${config.connectionType} · ${config.paperWidth}mm (${config.characterPerLine} cols)" +
                            (selectedSpec?.let { " · ${it.protocol.displayLabel()}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (config.connectionType != PrinterConnection.VIRTUAL.value) {
                    FilledTonalButton(
                        onClick = onUseVirtual,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Use Virtual", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "SIMULATION READY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrinterProtocol.entries.forEach { protocol ->
                    val count = counts[protocol] ?: 0
                    Surface(
                        onClick = { onJumpToProtocolCatalog(protocol) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(protocol.accentColor())
                            )
                            Text(
                                text = "${protocol.displayLabel()} · $count",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedHubTabs(
    selectedTab: Int,
    totalCatalogCount: Int,
    onTabSelected: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                0 to "Protocol Studio (CPCL · StarPRNT · TSPL)",
                1 to "Printer Catalog ($totalCatalogCount Models)"
            ).forEach { (index, label) ->
                val active = selectedTab == index
                Surface(
                    onClick = { onTabSelected(index) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (active) 2.dp else 0.dp
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtocolStudioSection(
    viewModel: PrinterViewModel,
    activeProtocol: PrinterProtocol,
    asciiPreview: String,
    hexPreview: String,
    byteCount: Int,
    previewResult: PreviewResult,
    isPrinting: Boolean
) {
    // Editable form state for the 3 dedicated protocol builders
    var cpclTracking by remember { mutableStateOf("KMP-EXP-99210") }
    var cpclRecipient by remember { mutableStateOf("Budi Santoso") }
    var cpclDestination by remember { mutableStateOf("Jakarta Selatan 12190") }
    var cpclCopies by remember { mutableStateOf("1") }

    var starStore by remember { mutableStateOf("STAR CAFE & POS") }
    var starOrder by remember { mutableStateOf("ORD-2026-042") }
    var starOpenDrawer by remember { mutableStateOf(true) }

    var tsplName by remember { mutableStateOf("COLD BREW 250ML") }
    var tsplSku by remember { mutableStateOf("SKU-884210") }
    var tsplPrice by remember { mutableStateOf("Rp 28.000") }
    var tsplSize by remember { mutableStateOf("40x30") }

    val studioProtocols = listOf(
        Triple(PrinterProtocol.CPCL, "CPCL Waybill", Icons.Rounded.LocalShipping),
        Triple(PrinterProtocol.STAR_PRNT, "StarPRNT POS", Icons.Rounded.PointOfSale),
        Triple(PrinterProtocol.TSPL, "TSPL Label", Icons.Rounded.QrCode2)
    )
    val selectedStudio = if (activeProtocol == PrinterProtocol.ESC_POS) PrinterProtocol.CPCL else activeProtocol

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Protocol Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            studioProtocols.forEach { (protocol, title, icon) ->
                val isSelected = selectedStudio == protocol
                OutlinedCard(
                    onClick = { viewModel.setStudioProtocol(protocol) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) protocol.accentColor() else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.width(196.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) protocol.accentColor().copy(alpha = 0.09f)
                                else Color.Transparent
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = protocol.accentColor().copy(alpha = 0.16f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = protocol.accentColor(),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (protocol) {
                                    PrinterProtocol.CPCL -> "Zebra / Bixolon / HPRT"
                                    PrinterProtocol.STAR_PRNT -> "Star Micronics POS"
                                    else -> "TSC / Gprinter / XPrinter"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Responsive Split Layout for Editor + Live Byte Inspector
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 840.dp
            val editorCard: @Composable () -> Unit = {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when (selectedStudio) {
                                PrinterProtocol.CPCL -> "CPCL Shipping Waybill (`:printer:cpcl`)"
                                PrinterProtocol.STAR_PRNT -> "StarPRNT Line/Raster Receipt (`:printer:starprnt`)"
                                else -> "TSPL Adhesive Barcode Label (`:printer:esc_pos`)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        when (selectedStudio) {
                            PrinterProtocol.CPCL -> {
                                OutlinedTextField(
                                    value = cpclTracking,
                                    onValueChange = { cpclTracking = it },
                                    label = { Text("Tracking Code (CODE128 + QR)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = cpclRecipient,
                                        onValueChange = { cpclRecipient = it },
                                        label = { Text("Recipient") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = cpclCopies,
                                        onValueChange = { cpclCopies = it.filter(Char::isDigit).ifEmpty { "1" } },
                                        label = { Text("Copies") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }
                                OutlinedTextField(
                                    value = cpclDestination,
                                    onValueChange = { cpclDestination = it },
                                    label = { Text("Destination City / ZIP") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            PrinterProtocol.STAR_PRNT -> {
                                OutlinedTextField(
                                    value = starStore,
                                    onValueChange = { starStore = it },
                                    label = { Text("Merchant / Cafe Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = starOrder,
                                    onValueChange = { starOrder = it },
                                    label = { Text("Order Reference (Barcode + QR)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Kick Cash Drawer (`0x07`)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text("Appends drawer pulse after Star `ESC d` cut", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = starOpenDrawer, onCheckedChange = { starOpenDrawer = it })
                                    }
                                }
                            }

                            else -> {
                                OutlinedTextField(
                                    value = tsplName,
                                    onValueChange = { tsplName = it },
                                    label = { Text("Product Label Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = tsplSku,
                                        onValueChange = { tsplSku = it },
                                        label = { Text("SKU Barcode") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = tsplPrice,
                                        onValueChange = { tsplPrice = it },
                                        label = { Text("Price Tag") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("40x30", "50x30", "60x40", "100x150").forEach { preset ->
                                        FilterChip(
                                            selected = tsplSize == preset,
                                            onClick = { tsplSize = preset },
                                            label = { Text("${preset}mm") }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    when (selectedStudio) {
                                        PrinterProtocol.CPCL -> viewModel.previewCpclWaybill(
                                            cpclTracking,
                                            cpclRecipient,
                                            cpclDestination,
                                            cpclCopies.toIntOrNull() ?: 1
                                        )
                                        PrinterProtocol.STAR_PRNT -> viewModel.previewStarPrntReceipt(
                                            starStore,
                                            starOrder,
                                            starOpenDrawer
                                        )
                                        else -> {
                                            val (w, h) = parseSizeMm(tsplSize)
                                            viewModel.previewTsplLabel(tsplName, tsplSku, tsplPrice, w, h)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview Bytes")
                            }

                            Button(
                                enabled = !isPrinting,
                                onClick = {
                                    when (selectedStudio) {
                                        PrinterProtocol.CPCL -> viewModel.printCpclWaybill(
                                            cpclTracking,
                                            cpclRecipient,
                                            cpclDestination,
                                            cpclCopies.toIntOrNull() ?: 1
                                        )
                                        PrinterProtocol.STAR_PRNT -> viewModel.printStarPrntReceipt(
                                            starStore,
                                            starOrder,
                                            starOpenDrawer
                                        )
                                        else -> {
                                            val (w, h) = parseSizeMm(tsplSize)
                                            viewModel.printTsplLabel(tsplName, tsplSku, tsplPrice, w, h)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isPrinting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Print ${selectedStudio.displayLabel()}")
                            }
                        }
                    }
                }
            }

            val inspectorCard: @Composable () -> Unit = {
                ProtocolPayloadInspectorCard(
                    protocol = selectedStudio,
                    asciiPreview = asciiPreview,
                    hexPreview = hexPreview,
                    byteCount = byteCount,
                    previewResult = previewResult
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) { editorCard() }
                    Box(modifier = Modifier.weight(1f)) { inspectorCard() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    editorCard()
                    inspectorCard()
                }
            }
        }
    }
}

@Composable
private fun ProtocolPayloadInspectorCard(
    protocol: PrinterProtocol,
    asciiPreview: String,
    hexPreview: String,
    byteCount: Int,
    previewResult: PreviewResult
) {
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Visual, 1 = Readable, 2 = Hex

    OutlinedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(
                        text = "${protocol.displayLabel()} Payload ($byteCount bytes)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        label = { Text("Visual") }
                    )
                    FilterChip(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        label = { Text("Readable") }
                    )
                    FilterChip(
                        selected = viewMode == 2,
                        onClick = { viewMode = 2 },
                        label = { Text("Hex") }
                    )
                }
            }

            when (viewMode) {
                0 -> ThermalReceiptPreview(
                    previewResult = previewResult,
                    modifier = Modifier.fillMaxWidth()
                )
                1 -> Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF141916),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = asciiPreview.ifBlank { "Tap 'Preview Bytes' to inspect live protocol output." },
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9BE7C4),
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }
                else -> HexDumpViewer(
                    hexString = hexPreview.ifBlank { "00" },
                    totalBytes = byteCount
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrinterCatalogSection(
    viewModel: PrinterViewModel,
    selectedSpec: SupportedPrinterSpec?,
    onApplied: () -> Unit
) {
    val query by viewModel.catalogQuery.collectAsState()
    val protocolFilter by viewModel.catalogProtocolFilter.collectAsState()
    val brandFilter by viewModel.catalogBrandFilter.collectAsState()
    val brands by viewModel.availableCatalogBrands.collectAsState()
    val printers by viewModel.filteredCatalogPrinters.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::setCatalogQuery,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                AnimatedVisibility(visible = query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setCatalogQuery("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            placeholder = { Text("Search brand or model (e.g. Epson TM-T82, ZQ520, mPOP, TE200)...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Protocol filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = protocolFilter == null,
                onClick = { viewModel.setCatalogProtocolFilter(null) },
                label = { Text("All (${viewModel.catalogProtocolCounts.values.sum()})") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer)
            )
            PrinterProtocol.entries.forEach { proto ->
                val count = viewModel.catalogProtocolCounts[proto] ?: 0
                FilterChip(
                    selected = protocolFilter == proto,
                    onClick = { viewModel.setCatalogProtocolFilter(if (protocolFilter == proto) null else proto) },
                    label = { Text("${proto.displayLabel()} ($count)") }
                )
            }
        }

        // Brand filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            brands.forEach { brand ->
                FilterChip(
                    selected = brandFilter.equals(brand, ignoreCase = true),
                    onClick = { viewModel.setCatalogBrandFilter(brand) },
                    label = { Text(brand) }
                )
            }
        }

        if (printers.isEmpty()) {
            OutlinedCard(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No matching printer models", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Adjust search query or clear filters.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            printers.forEach { spec ->
                val isSelected = selectedSpec == spec
                OutlinedCard(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) spec.protocol.accentColor() else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = spec.brand,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = spec.protocol.accentColor().copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = spec.protocol.displayLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = spec.protocol.accentColor(),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${spec.paperWidthMm}mm · ${spec.dpi}dpi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = spec.model,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (spec.notes.isNotBlank()) {
                                    Text(
                                        text = spec.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    viewModel.applyCatalogPrinterSpec(spec)
                                    if (spec.protocol != PrinterProtocol.ESC_POS) {
                                        onApplied()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Active")
                                } else {
                                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Use Config")
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            spec.supportedConnections.forEach { conn ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Text(
                                        text = conn.value,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseSizeMm(preset: String): Pair<Double, Double> {
    val parts = preset.split("x")
    val w = parts.getOrNull(0)?.toDoubleOrNull() ?: 40.0
    val h = parts.getOrNull(1)?.toDoubleOrNull() ?: 30.0
    return w to h
}

private fun PrinterProtocol.displayLabel(): String = when (this) {
    PrinterProtocol.ESC_POS -> "ESC/POS"
    PrinterProtocol.TSPL -> "TSPL"
    PrinterProtocol.CPCL -> "CPCL"
    PrinterProtocol.STAR_PRNT -> "StarPRNT"
}

private fun PrinterProtocol.accentColor(): Color = when (this) {
    PrinterProtocol.ESC_POS -> Color(0xFF059669)
    PrinterProtocol.TSPL -> Color(0xFF0284C7)
    PrinterProtocol.CPCL -> Color(0xFFD97706)
    PrinterProtocol.STAR_PRNT -> Color(0xFF7C3AED)
}
