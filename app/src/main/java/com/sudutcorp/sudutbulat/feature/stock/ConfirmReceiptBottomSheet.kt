package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.DistributionStatusBadge
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBQuantityStepper
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.feature.outlet.OutletDistributionUi
import com.sudutcorp.sudutbulat.feature.outlet.resolveConfirmationStatus
import com.sudutcorp.sudutbulat.feature.profile.rememberProfilePhotoLauncher

private val QUICK_DISCREPANCY_REASONS = listOf(
    "Jumlah kurang",
    "Barang rusak/pecah",
    "Outlet sudah tutup",
    "Barang tertukar"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmReceiptBottomSheet(
    dist: OutletDistributionUi,
    isActionLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Map<String, Int>, String, ByteArray?) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val qtyMap = remember(dist.id) {
        mutableStateMapOf<String, String>().apply {
            dist.items.forEach { put(it.id, it.quantitySent.toString()) }
        }
    }
    var confirmNote by rememberSaveable(dist.id) { mutableStateOf("") }
    var noteError by rememberSaveable(dist.id) { mutableStateOf<String?>(null) }
    var selectedPhotoBytes by remember(dist.id) { mutableStateOf<ByteArray?>(null) }
    var photoError by rememberSaveable(dist.id) { mutableStateOf<String?>(null) }

    val photoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { jpegBytes ->
            selectedPhotoBytes = jpegBytes
            photoError = null
        },
        onError = { err ->
            photoError = err
        },
        targetSizePx = ProfileImageProcessor.TARGET_RECEIPT_PX
    )
    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = selectedPhotoBytes) {
        value = selectedPhotoBytes?.let { ProfileImageProcessor.decodeJpegBytes(it) }
    }

    val parsedPairs = dist.items.map { item ->
        item.quantitySent to (qtyMap[item.id]?.toIntOrNull() ?: 0)
    }
    val previewStatus = resolveConfirmationStatus(parsedPairs)
    val totalReceivedPreview = parsedPairs.sumOf { it.second }
    val discrepancyCount = parsedPairs.count { (sent, rec) -> sent != rec }
    val needsDiscrepancyNote = previewStatus == DistributionStatus.PARTIALLY_RECEIVED ||
        previewStatus == DistributionStatus.NOT_RECEIVED
    val requiresPhoto = previewStatus != DistributionStatus.NOT_RECEIVED

    val (summaryBg, summaryBorder, summaryTint) = when (previewStatus) {
        DistributionStatus.RECEIVED -> Triple(
            SBColor.Success_100.copy(alpha = 0.65f),
            SBColor.Success_300,
            SBColor.Success_600
        )
        DistributionStatus.PARTIALLY_RECEIVED -> Triple(
            SBColor.Warning_100.copy(alpha = 0.75f),
            SBColor.Secondary_200,
            SBColor.Warning_600
        )
        else -> Triple(
            SBColor.Error_100.copy(alpha = 0.75f),
            SBColor.Primary_200,
            SBColor.Primary_550
        )
    }

    val ctaText = when (previewStatus) {
        DistributionStatus.RECEIVED -> "Konfirmasi terima lengkap (${dist.items.size} bahan)"
        DistributionStatus.PARTIALLY_RECEIVED -> "Konfirmasi sebagian ($discrepancyCount selisih)"
        else -> "Tandai tidak diterima"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Konfirmasi penerimaan",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "${dist.type.label} • ${dist.timeLabel} • ${dist.createdByName.ifBlank { "Gudang" }}",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DistributionStatusBadge(status = previewStatus)
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "confirm_summary_card", contentType = "summary_card") {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = summaryBg),
                        border = BorderStroke(1.dp, summaryBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Total diterima",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = summaryTint
                                    )
                                    Text(
                                        text = "$totalReceivedPreview / ${dist.totalSent} unit",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = SBColor.Grey_700
                                    )
                                }
                                Text(
                                    text = if (discrepancyCount == 0) "Semua sesuai" else "$discrepancyCount bahan selisih",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = summaryTint
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        dist.items.forEach { qtyMap[it.id] = it.quantitySent.toString() }
                                        noteError = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (previewStatus == DistributionStatus.RECEIVED) 1.5.dp else 1.dp,
                                        color = SBColor.Success_400
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "Terima lengkap",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Success_600
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        dist.items.forEach { qtyMap[it.id] = "0" }
                                        noteError = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (previewStatus == DistributionStatus.NOT_RECEIVED) 1.5.dp else 1.dp,
                                        color = SBColor.Primary_300
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "Tidak diterima (0)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Primary_550
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "confirm_items_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cek rincian bahan (${dist.items.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = "Ubah jika ada selisih",
                            fontSize = 12.sp,
                            color = SBColor.Grey_500
                        )
                    }
                }

                items(
                    items = dist.items,
                    key = { it.id },
                    contentType = { "confirm_receipt_item" }
                ) { item ->
                    val currentStr = qtyMap[item.id].orEmpty()
                    val currentQty = currentStr.toIntOrNull() ?: 0
                    val diff = item.quantitySent - currentQty
                    val (badgeBg, badgeColor, badgeText) = when {
                        diff == 0 -> Triple(SBColor.Success_100, SBColor.Success_600, "Sesuai")
                        currentQty == 0 -> Triple(SBColor.Error_100, SBColor.Primary_550, "Kosong")
                        diff > 0 -> Triple(SBColor.Warning_100, SBColor.Warning_600, "Kurang $diff")
                        else -> Triple(SBColor.Secondary_100, SBColor.Secondary_500, "Lebih ${-diff}")
                    }

                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (diff != 0) SBColor.Warning_100.copy(alpha = 0.25f) else Color.White
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (diff != 0) SBColor.Secondary_200 else SBColor.Grey_100
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.materialName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Grey_700,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Dikirim: ${item.quantitySent} ${item.unitLabel}",
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500
                                    )
                                    if (!item.note.isNullOrBlank()) {
                                        Text(
                                            text = "Info: ${item.note}",
                                            fontSize = 11.sp,
                                            color = SBColor.Grey_500
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = badgeText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (diff != 0) {
                                    Surface(
                                        onClick = {
                                            qtyMap[item.id] = item.quantitySent.toString()
                                            noteError = null
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SBColor.Success_100
                                    ) {
                                        Text(
                                            text = "Isi penuh (${item.quantitySent})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Success_600,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        onClick = {
                                            qtyMap[item.id] = "0"
                                            noteError = null
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SBColor.Grey_100
                                    ) {
                                        Text(
                                            text = "Set 0",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SBColor.Grey_600,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                SBQuantityStepper(
                                    value = currentStr,
                                    onValueChange = {
                                        qtyMap[item.id] = it
                                        noteError = null
                                    },
                                    heightDp = 42,
                                    fieldWidthDp = 64
                                )
                            }
                        }
                    }
                }

                item(key = "confirm_note_section", contentType = "note_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (needsDiscrepancyNote) "Catatan selisih (wajib diisi)" else "Catatan penerimaan (opsional)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )

                        if (needsDiscrepancyNote) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QUICK_DISCREPANCY_REASONS.forEach { reason ->
                                    val isChosen = confirmNote.equals(reason, ignoreCase = true)
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = {
                                            confirmNote = reason
                                            noteError = null
                                        },
                                        label = {
                                            Text(reason, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SBColor.Primary_100,
                                            selectedLabelColor = SBColor.Primary_550,
                                            containerColor = SBColor.Grey_100,
                                            labelColor = SBColor.Grey_600
                                        ),
                                        border = null
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = confirmNote,
                            onValueChange = {
                                confirmNote = it
                                noteError = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = if (needsDiscrepancyNote) {
                                        "Jelaskan alasan selisih penerimaan..."
                                    } else {
                                        "Contoh: Stok diterima lengkap dan kondisi baik"
                                    },
                                    fontSize = 14.sp,
                                    color = SBColor.Grey_500
                                )
                            },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SBColor.Primary_550,
                                unfocusedBorderColor = SBColor.Grey_200,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )

                        noteError?.let { err ->
                            SBInlineAlert(message = err)
                        }
                    }
                }

                if (requiresPhoto) {
                    item(key = "confirm_receipt_photo_section", contentType = "photo_section") {
                        ReceiptPhotoUploadSection(
                            previewBitmap = previewBitmap,
                            hasPhotoBytes = selectedPhotoBytes != null,
                            errorMessage = photoError,
                            enabled = !isActionLoading,
                            onPickGalleryClick = {
                                focusManager.clearFocus()
                                photoLauncher.launchGalleryPicker()
                            },
                            onTakePhotoClick = {
                                focusManager.clearFocus()
                                photoLauncher.launchCameraCapture()
                            },
                            onRemovePhotoClick = {
                                selectedPhotoBytes = null
                                photoError = null
                            }
                        )
                    }
                }
            }

            SBBottomCtaBar(
                label = ctaText,
                isLoading = isActionLoading,
                onClick = {
                    if (needsDiscrepancyNote && confirmNote.isBlank()) {
                        noteError = "Isi catatan selisih atau pilih alasan cepat di atas."
                        return@SBBottomCtaBar
                    }
                    if (requiresPhoto && (selectedPhotoBytes == null || selectedPhotoBytes!!.isEmpty())) {
                        photoError = "Wajib unggah foto bukti barang yang diterima (rasio 1:1)."
                        return@SBBottomCtaBar
                    }
                    val parsed = dist.items.associate { item ->
                        item.id to (qtyMap[item.id]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                    }
                    onConfirm(parsed, confirmNote, if (requiresPhoto) selectedPhotoBytes else null)
                }
            )
        }
    }
}

@Composable
private fun ReceiptPhotoUploadSection(
    previewBitmap: ImageBitmap?,
    hasPhotoBytes: Boolean,
    errorMessage: String?,
    enabled: Boolean,
    onPickGalleryClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onRemovePhotoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Foto bukti barang diterima (wajib)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = SBColor.Secondary_100
            ) {
                Text(
                    text = "Rasio 1:1",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Secondary_500,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = if (hasPhotoBytes) Color.White else SBColor.Grey_100.copy(alpha = 0.45f)
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (errorMessage != null) SBColor.Primary_400 else SBColor.Grey_200
            )
        ) {
            if (previewBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Preview foto bukti penerimaan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else if (hasPhotoBytes) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = SBColor.Primary_550
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = SBColor.Primary_100
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_camera),
                                    contentDescription = null,
                                    tint = SBColor.Primary_550,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = "Unggah foto barang yang diterima",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Pilih dari galeri atau tangkap langsung dengan kamera. Foto otomatis dipotong ke rasio 1:1.",
                            fontSize = 12.sp,
                            color = SBColor.Grey_500,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPickGalleryClick,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SBColor.Grey_200),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gallery),
                        contentDescription = null,
                        tint = SBColor.Grey_700,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasPhotoBytes) "Galeri" else "Pilih galeri",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                }
            }
            OutlinedButton(
                onClick = onTakePhotoClick,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SBColor.Primary_200),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SBColor.Primary_100.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_camera),
                        contentDescription = null,
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasPhotoBytes) "Kamera" else "Tangkap gambar",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550
                    )
                }
            }
            if (hasPhotoBytes) {
                OutlinedButton(
                    onClick = onRemovePhotoClick,
                    enabled = enabled,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SBColor.Primary_200),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_trash),
                        contentDescription = "Hapus foto",
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        errorMessage?.let { err ->
            SBInlineAlert(message = err)
        }
    }
}
