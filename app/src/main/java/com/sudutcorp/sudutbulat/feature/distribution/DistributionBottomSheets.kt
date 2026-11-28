package com.sudutcorp.sudutbulat.feature.distribution

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.components.DistributionStatusBadge
import com.sudutcorp.sudutbulat.core.components.SBDistributionReceiptPhotoCard
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.Outlet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutletFilterBottomSheet(
    title: String,
    subtitle: String,
    outlets: List<Outlet>,
    selectedOutletId: String?,
    showAllOption: Boolean,
    onDismiss: () -> Unit,
    onSelectOutlet: (String?) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredOutlets = remember(outlets, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            outlets
        } else {
            outlets.filter { outlet ->
                outlet.name.lowercase().contains(q) ||
                    "outlet ${outlet.name}".lowercase().contains(q) ||
                    outlet.address.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }

            SBSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Cari nama atau alamat outlet..."
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showAllOption && searchQuery.isBlank()) {
                    item(key = "outlet_filter_all", contentType = "outlet_filter_all") {
                        val isAllSelected = selectedOutletId == null
                        OutlinedCard(
                            onClick = { onSelectOutlet(null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isAllSelected) SBColor.Primary_100.copy(alpha = 0.45f) else Color.White
                            ),
                            border = BorderStroke(
                                width = if (isAllSelected) 1.5.dp else 1.dp,
                                color = if (isAllSelected) SBColor.Primary_400 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Semua outlet",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAllSelected) SBColor.Primary_550 else SBColor.Grey_700
                                    )
                                    Text(
                                        text = "Tampilkan dari seluruh outlet (${outlets.size} outlet)",
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500
                                    )
                                }
                                RadioButton(
                                    selected = isAllSelected,
                                    onClick = { onSelectOutlet(null) },
                                    colors = RadioButtonDefaults.colors(selectedColor = SBColor.Primary_550)
                                )
                            }
                        }
                    }
                }

                if (filteredOutlets.isEmpty()) {
                    item(key = "outlet_filter_empty", contentType = "outlet_filter_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada outlet yang cocok dengan pencarian.",
                                fontSize = 13.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredOutlets,
                        key = { it.id },
                        contentType = { "outlet_filter_item" }
                    ) { outlet ->
                        val isSelected = outlet.id == selectedOutletId
                        val displayName = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
                            outlet.name
                        } else {
                            "Outlet ${outlet.name}"
                        }
                        OutlinedCard(
                            onClick = { onSelectOutlet(outlet.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.45f) else Color.White
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) SBColor.Primary_400 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = displayName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) SBColor.Primary_550 else SBColor.Grey_700
                                    )
                                    Text(
                                        text = outlet.address.ifBlank { if (outlet.isOpen) "Buka" else "Tutup" },
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectOutlet(outlet.id) },
                                    colors = RadioButtonDefaults.colors(selectedColor = SBColor.Primary_550)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutletPresetListBottomSheet(
    outlets: List<Outlet>,
    onDismiss: () -> Unit,
    onSelectOutlet: (String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredOutlets = remember(outlets, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            outlets
        } else {
            outlets.filter { outlet ->
                outlet.name.lowercase().contains(q) ||
                    "outlet ${outlet.name}".lowercase().contains(q) ||
                    outlet.address.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Preset distribusi rutin",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = "Pilih outlet untuk mengatur jumlah bahan default pengiriman rutin.",
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }

            SBSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Cari nama atau alamat outlet..."
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = filteredOutlets,
                    key = { it.id },
                    contentType = { "preset_outlet_item" }
                ) { outlet ->
                    val count = outlet.routinePreset.count { it.quantity > 0 }
                    val total = outlet.routinePreset.sumOf { it.quantity }
                    val title = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
                        outlet.name
                    } else {
                        "Outlet ${outlet.name}"
                    }
                    OutlinedCard(
                        onClick = { onSelectOutlet(outlet.id) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, SBColor.Grey_100)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                                Text(
                                    text = if (count > 0) "$count bahan • $total unit" else "Belum diatur",
                                    fontSize = 12.sp,
                                    color = if (count > 0) SBColor.Grey_500 else SBColor.Warning_600
                                )
                            }
                            Text(
                                text = "Atur",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DistributionDetailBottomSheet(
    card: DistributionCardUi,
    isActionLoading: Boolean,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onMarkArrived: () -> Unit = {}
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = card.outletName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "Distribusi ${card.type.label} • ${card.timeLabel}",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
                DistributionStatusBadge(status = card.status)
            }

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SBKeyValueRow(label = "Dibuat oleh", value = card.createdByName)
                    if (card.status != DistributionStatus.DRAFT) {
                        SBKeyValueRow(label = "Metode pengiriman", value = card.deliveryMethod.label)
                    }
                    card.sentTimeLabel?.let { SBKeyValueRow(label = "Waktu dikirim", value = it) }
                    card.arrivedTimeLabel?.let { SBKeyValueRow(label = "Tiba di outlet", value = it) }
                    card.confirmedTimeLabel?.let { SBKeyValueRow(label = "Waktu dikonfirmasi", value = it) }
                    card.confirmedByName?.let { SBKeyValueRow(label = "Dikonfirmasi oleh", value = it) }
                }
            }

            Text(
                text = "Rincian bahan (${card.items.size} item • ${card.totalQuantity} unit)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (card.items.isEmpty()) {
                        Text("Belum ada rincian item.", fontSize = 13.sp, color = SBColor.Grey_500)
                    } else {
                        card.items.forEachIndexed { idx, item ->
                            val diff = item.quantityReceived?.let { item.quantitySent - it }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = item.materialName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Grey_700
                                    )
                                    if (!item.note.isNullOrBlank()) {
                                        Text(item.note, fontSize = 11.sp, color = SBColor.Grey_500)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (item.quantityReceived != null) {
                                            "${item.quantityReceived}/${item.quantitySent} ${item.unitLabel}"
                                        } else {
                                            "${item.quantitySent} ${item.unitLabel}"
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (diff != null && diff > 0) SBColor.Primary_550 else SBColor.Grey_700
                                    )
                                    if (diff != null && diff != 0) {
                                        Text(
                                            text = if (diff > 0) "Kurang $diff ${item.unitLabel}" else "Lebih ${-diff} ${item.unitLabel}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SBColor.Warning_600
                                        )
                                    }
                                }
                            }
                            if (idx < card.items.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            }
                        }
                    }
                }
            }

            if (!card.note.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SBColor.Grey_100
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Catatan pengiriman", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_500)
                        Text(card.note, fontSize = 13.sp, color = SBColor.Grey_700)
                    }
                }
            }

            if (!card.confirmationNote.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (card.status == DistributionStatus.CANCELLED || card.status == DistributionStatus.NOT_RECEIVED) {
                        SBColor.Error_100
                    } else {
                        SBColor.Secondary_100
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (card.status == DistributionStatus.CANCELLED) "Alasan pembatalan" else "Catatan konfirmasi",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_600
                        )
                        Text(card.confirmationNote, fontSize = 13.sp, color = SBColor.Grey_700)
                    }
                }
            }

            if (!card.receiptPhotoUrl.isNullOrBlank()) {
                SBDistributionReceiptPhotoCard(photoUrl = card.receiptPhotoUrl)
            }

            if (card.status == DistributionStatus.DRAFT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Tolak", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                    ) {
                        Text("Setujui & Kirim", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (card.status == DistributionStatus.SENT) {
                Button(
                    onClick = onMarkArrived,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                ) {
                    Text("Tandai tiba di outlet", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
