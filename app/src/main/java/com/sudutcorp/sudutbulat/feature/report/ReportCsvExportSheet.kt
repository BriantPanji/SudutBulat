package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBDatePickerDialog
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBOutletFilterBottomSheet
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.export.CsvDelimiter
import com.sudutcorp.sudutbulat.core.export.CsvExportDataset
import com.sudutcorp.sudutbulat.core.export.CsvExportFormat
import com.sudutcorp.sudutbulat.core.export.CsvExportRequest
import com.sudutcorp.sudutbulat.core.export.CsvExportResult
import com.sudutcorp.sudutbulat.core.export.CsvPeriodPreset
import com.sudutcorp.sudutbulat.core.export.ReportCsvFileSaver
import com.sudutcorp.sudutbulat.core.export.buildCsvFilePreviewPath
import com.sudutcorp.sudutbulat.core.export.buildReportCsv
import com.sudutcorp.sudutbulat.core.export.filterReportsForExport
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ID_PICKER_DATE_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))

/**
 * Circular 44dp Export CSV button matching SBNotificationBellButton / SBSubHeader icon style.
 */
@Composable
fun SBCsvExportIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Export CSV"
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = SBColor.Primary_100
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = R.drawable.ic_download),
                contentDescription = contentDescription,
                tint = SBColor.Primary_550,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Reusable CSV export bottom sheet for both Owner (all/specific outlet, period, review filter, formats)
 * and Staff Outlet (locked to assigned outlet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportCsvExportSheet(
    dataset: CsvExportDataset,
    isOwner: Boolean,
    exportedByName: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialOutletId: String? = null,
    initialPeriodPreset: CsvPeriodPreset = CsvPeriodPreset.DAYS_30,
    initialCustomStartMillis: Long? = null,
    initialCustomEndMillis: Long? = null,
    initialReviewFilter: ReportReviewFilter = ReportReviewFilter.ALL,
    singleReportId: String? = null,
    lockedOutletName: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saver = remember(context) { ReportCsvFileSaver(context.applicationContext) }
    val isSingleReport = !singleReportId.isNullOrBlank()

    var selectedOutletId by rememberSaveable(initialOutletId) { mutableStateOf(initialOutletId) }
    var periodPresetName by rememberSaveable(initialPeriodPreset) { mutableStateOf(initialPeriodPreset.name) }
    var customStartMillis by rememberSaveable(initialCustomStartMillis) { mutableStateOf(initialCustomStartMillis) }
    var customEndMillis by rememberSaveable(initialCustomEndMillis) { mutableStateOf(initialCustomEndMillis) }
    var reviewFilterName by rememberSaveable(initialReviewFilter) { mutableStateOf(initialReviewFilter.name) }
    var formatName by rememberSaveable { mutableStateOf(CsvExportFormat.COMPLETE.name) }
    var delimiterName by rememberSaveable { mutableStateOf(CsvDelimiter.COMMA.name) }

    var showOutletPicker by rememberSaveable { mutableStateOf(false) }
    var activeDatePickerTarget by rememberSaveable { mutableStateOf<String?>(null) } // "START" | "END"
    var isExporting by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var exportSuccessResult by remember { mutableStateOf<CsvExportResult?>(null) }

    val selectedPreset = remember(periodPresetName) {
        CsvPeriodPreset.entries.firstOrNull { it.name == periodPresetName } ?: CsvPeriodPreset.DAYS_30
    }
    val selectedReviewFilter = remember(reviewFilterName) {
        ReportReviewFilter.entries.firstOrNull { it.name == reviewFilterName } ?: ReportReviewFilter.ALL
    }
    val selectedDelimiter = remember(delimiterName) {
        CsvDelimiter.entries.firstOrNull { it.name == delimiterName } ?: CsvDelimiter.COMMA
    }
    val availableFormats = remember(isOwner, selectedOutletId) {
        if (isOwner && selectedOutletId.isNullOrBlank()) {
            CsvExportFormat.entries
        } else {
            listOf(CsvExportFormat.COMPLETE, CsvExportFormat.FLAT_TABLE)
        }
    }
    val selectedFormat = remember(formatName, availableFormats) {
        availableFormats.firstOrNull { it.name == formatName } ?: CsvExportFormat.COMPLETE
    }

    val effectiveRequest = remember(
        selectedOutletId,
        selectedPreset,
        customStartMillis,
        customEndMillis,
        selectedReviewFilter,
        selectedFormat,
        selectedDelimiter,
        singleReportId,
        exportedByName,
        isOwner
    ) {
        CsvExportRequest(
            outletId = selectedOutletId,
            periodPreset = selectedPreset,
            customStartDateMillis = customStartMillis,
            customEndDateMillis = customEndMillis,
            reviewFilter = if (isOwner) selectedReviewFilter else ReportReviewFilter.ALL,
            format = selectedFormat,
            delimiter = selectedDelimiter,
            singleReportId = singleReportId,
            exportedByName = exportedByName
        )
    }

    val matchingCount = remember(dataset, effectiveRequest) {
        filterReportsForExport(dataset, effectiveRequest).size
    }

    val previewPath = remember(dataset, effectiveRequest) {
        val (folder, file) = buildCsvFilePreviewPath(dataset, effectiveRequest)
        "Documents/SudutBulat/laporan/$folder/$file"
    }

    val selectedOutletLabel = remember(selectedOutletId, dataset.outlets, lockedOutletName) {
        if (!isOwner && !lockedOutletName.isNullOrBlank()) {
            lockedOutletName
        } else if (selectedOutletId.isNullOrBlank()) {
            "Semua Outlet (${dataset.outlets.size})"
        } else {
            dataset.outlets.firstOrNull { it.id == selectedOutletId }?.let { outlet ->
                if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
            } ?: selectedOutletId.orEmpty()
        }
    }

    val periodChipOptions = remember {
        CsvPeriodPreset.entries.map { it.name to it.shortLabel }
    }
    val reviewChipOptions = remember {
        ReportReviewFilter.entries.map { it.name to it.label }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (isSingleReport) 0.56f else 0.86f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isSingleReport) "Export Laporan ke CSV" else "Export Laporan CSV",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = if (isSingleReport) {
                            "Unduh rincian lengkap 1 laporan harian"
                        } else {
                            "Pilih cakupan outlet, kurun waktu, dan format CSV"
                        },
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
                SBStatusBadge(
                    text = "$matchingCount laporan",
                    containerColor = if (matchingCount > 0) SBColor.Primary_100 else SBColor.Grey_100,
                    contentColor = if (matchingCount > 0) SBColor.Primary_550 else SBColor.Grey_500
                )
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            // Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!isSingleReport) {
                    // 1. Outlet Scope
                    ExportSectionLabel(title = "Cakupan Outlet")
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (isOwner) Modifier.clickable { showOutletPicker = true } else Modifier
                            ),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isOwner) Color.White else SBColor.Grey_100.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, SBColor.Grey_100)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_store),
                                    contentDescription = null,
                                    tint = SBColor.Primary_550,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = selectedOutletLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SBColor.Grey_700,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isOwner) {
                                Text(
                                    text = "Ubah",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Primary_550
                                )
                            }
                        }
                    }

                    // 2. Period Preset
                    ExportSectionLabel(title = "Kurun Waktu")
                    SBFilterChipRow(
                        options = periodChipOptions,
                        selectedKey = selectedPreset.name,
                        onSelected = { periodPresetName = it }
                    )

                    if (selectedPreset == CsvPeriodPreset.CUSTOM_RANGE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DateSelectorBox(
                                label = "Dari tanggal",
                                dateMillis = customStartMillis,
                                onClick = { activeDatePickerTarget = "START" },
                                modifier = Modifier.weight(1f)
                            )
                            DateSelectorBox(
                                label = "Sampai tanggal",
                                dateMillis = customEndMillis,
                                onClick = { activeDatePickerTarget = "END" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 3. Review Status Filter (Owner only)
                    if (isOwner) {
                        ExportSectionLabel(title = "Status Review")
                        SBFilterChipRow(
                            options = reviewChipOptions,
                            selectedKey = selectedReviewFilter.name,
                            onSelected = { reviewFilterName = it }
                        )
                    }

                    // 4. CSV Format
                    ExportSectionLabel(title = "Format Konten CSV")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableFormats.forEach { fmt ->
                            val isSelected = fmt == selectedFormat
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { formatName = fmt.name },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.45f) else Color.White
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) SBColor.Primary_550 else SBColor.Grey_100
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = fmt.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) SBColor.Primary_550 else SBColor.Grey_700
                                    )
                                    Text(
                                        text = fmt.description,
                                        fontSize = 11.sp,
                                        color = SBColor.Grey_500
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Delimiter Toggle
                ExportSectionLabel(title = "Pemisah Kolom (Excel / Sheets)")
                SBSegmentedTabs(
                    options = CsvDelimiter.entries,
                    selected = selectedDelimiter,
                    labelOf = { it.label },
                    onSelected = { delimiterName = it.name }
                )

                // 6. Destination Preview
                ExportSectionLabel(title = "Lokasi Penyimpanan")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SBColor.Grey_100
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = previewPath,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = "Tersimpan otomatis di penyimpanan internal (MediaStore Documents)",
                            fontSize = 11.sp,
                            color = SBColor.Grey_500
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SBColor.Primary_550
                    )
                }
            }

            // Bottom CTA Bar
            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isExporting,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SBColor.Grey_200)
                ) {
                    Text("Batal", color = SBColor.Grey_600, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        errorMessage = null
                        isExporting = true
                        scope.launch {
                            val payload = withContext(Dispatchers.Default) {
                                buildReportCsv(dataset = dataset, request = effectiveRequest)
                            }
                            val result = saver.save(payload)
                            isExporting = false
                            result.onSuccess { saved ->
                                exportSuccessResult = saved
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Gagal menyimpan file CSV."
                            }
                        }
                    },
                    enabled = !isExporting && matchingCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Primary_550,
                        contentColor = Color.White
                    )
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (matchingCount == 0) "Tidak Ada Laporan" else "Download CSV ($matchingCount)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }

    if (showOutletPicker && isOwner) {
        SBOutletFilterBottomSheet(
            title = "Pilih Outlet untuk Export",
            subtitle = "Export semua outlet atau spesifik satu outlet",
            outlets = dataset.outlets,
            selectedOutletId = selectedOutletId,
            showAllOption = true,
            onDismiss = { showOutletPicker = false },
            onSelectOutlet = { chosenId ->
                selectedOutletId = chosenId
                showOutletPicker = false
            }
        )
    }

    if (activeDatePickerTarget != null) {
        val isStart = activeDatePickerTarget == "START"
        SBDatePickerDialog(
            initialSelectedDateMillis = if (isStart) customStartMillis else customEndMillis,
            onDismiss = { activeDatePickerTarget = null },
            onConfirm = { millis ->
                if (isStart) customStartMillis = millis else customEndMillis = millis
                activeDatePickerTarget = null
            },
            onReset = {
                if (isStart) customStartMillis = null else customEndMillis = null
                activeDatePickerTarget = null
            }
        )
    }

    exportSuccessResult?.let { saved ->
        AlertDialog(
            onDismissRequest = {
                exportSuccessResult = null
                onDismiss()
            },
            containerColor = Color.White,
            title = {
                Text(
                    text = "CSV Berhasil Disimpan",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SBColor.Grey_700
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${saved.reportCount} laporan berhasil diekspor ke:",
                        fontSize = 13.sp,
                        color = SBColor.Grey_600
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SBColor.Grey_100,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = saved.displayPath,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_700,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            saver.shareCsvFile(saved.uriString, saved.fileName)
                        }
                    ) {
                        Text("Bagikan", fontWeight = FontWeight.Bold, color = SBColor.Grey_600)
                    }
                    TextButton(
                        onClick = {
                            saver.openCsvFile(saved.uriString)
                            exportSuccessResult = null
                            onDismiss()
                        }
                    ) {
                        Text("Buka File", fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        exportSuccessResult = null
                        onDismiss()
                    }
                ) {
                    Text("Tutup", color = SBColor.Grey_500)
                }
            }
        )
    }
}

@Composable
private fun ExportSectionLabel(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = SBColor.Grey_700
    )
}

@Composable
private fun DateSelectorBox(
    label: String,
    dateMillis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val valueText = remember(dateMillis) {
        dateMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().format(ID_PICKER_DATE_FMT)
        } ?: "Pilih tanggal"
    }
    OutlinedCard(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, if (dateMillis != null) SBColor.Primary_550 else SBColor.Grey_100)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, fontSize = 11.sp, color = SBColor.Grey_500)
            Text(
                text = valueText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (dateMillis != null) SBColor.Grey_700 else SBColor.Grey_400
            )
        }
    }
}

fun mapOwnerPeriodLabelToCsvPreset(period: String): CsvPeriodPreset = when {
    period.equals("7 Hari", ignoreCase = true) -> CsvPeriodPreset.DAYS_7
    period.equals("3 Bulan", ignoreCase = true) -> CsvPeriodPreset.MONTHS_3
    period.equals("6 Bulan", ignoreCase = true) -> CsvPeriodPreset.MONTHS_6
    period.equals("1 Tahun", ignoreCase = true) -> CsvPeriodPreset.YEAR_1
    period.equals("Custom", ignoreCase = true) -> CsvPeriodPreset.CUSTOM_RANGE
    else -> CsvPeriodPreset.DAYS_30
}
