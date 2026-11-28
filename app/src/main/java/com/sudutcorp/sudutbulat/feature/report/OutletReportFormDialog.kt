package com.sudutcorp.sudutbulat.feature.report

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBDottedDivider
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBQuantityStepper
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.core.util.formatShortRupiah
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ProductSaleType
import com.sudutcorp.sudutbulat.feature.outlet.DailyReportFormState
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.ReportDateCandidateUi
import com.sudutcorp.sudutbulat.feature.outlet.isSameCalendarDay
import java.text.SimpleDateFormat
import java.util.Locale

internal fun ExpenseCategory.displayLabel(): String = when (this) {
    ExpenseCategory.GAS -> "Gas & bahan bakar"
    ExpenseCategory.PLASTIC_BAG -> "Plastik & tusuk"
    ExpenseCategory.OTHER -> "Lainnya"
}

@Composable
internal fun OutletReportFormDialog(
    outletName: String,
    form: DailyReportFormState,
    dateCandidates: List<ReportDateCandidateUi>,
    activeProducts: List<Product>,
    activeMaterials: List<Material>,
    onEvent: (OutletUiEvent) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    var showAddExpenseDialog by rememberSaveable { mutableStateOf(false) }
    var showAddDamagedDialog by rememberSaveable { mutableStateOf(false) }

    val isEditing = !form.editingReportId.isNullOrBlank()
    val fullDateFmt = remember { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID")) }

    val totalSold = remember(form.productQuantities) {
        form.productQuantities.values.sumOf { it.toIntOrNull() ?: 0 }
    }
    val selectedProductCount = remember(form.productQuantities) {
        form.productQuantities.values.count { (it.toIntOrNull() ?: 0) > 0 }
    }
    val autoSubtotal = remember(form.productQuantities, activeProducts) {
        activeProducts.sumOf { prod ->
            (form.productQuantities[prod.id]?.toIntOrNull() ?: 0).toLong() * prod.price
        }
    }
    val cashVal = form.cashRevenueInput.toLongOrNull() ?: autoSubtotal
    val qrisVal = form.qrisRevenueInput.toLongOrNull() ?: 0L
    val grossRevenue = cashVal + qrisVal
    val totalExpense = form.expenses.sumOf { it.amount }
    val netDeposit = (grossRevenue - totalExpense).coerceAtLeast(0L)

    BackHandler(enabled = form.isSaving) {
        // Prevent dismissing while save is in flight
    }

    Dialog(
        onDismissRequest = {
            if (!form.isSaving) {
                onEvent(OutletUiEvent.CloseDailyReportForm)
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            ) {
                SBSubHeader(
                    eyebrow = outletName,
                    title = if (isEditing) "Edit laporan harian" else "Buat laporan harian",
                    onBackClick = {
                        if (!form.isSaving) {
                            onEvent(OutletUiEvent.CloseDailyReportForm)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )

                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 0. Pilih Tanggal (7 Hari ke Belakang & Hanya Hari Kosong) atau Banner Edit
                    item(key = "form_date_section", contentType = "date_section") {
                        if (isEditing) {
                            val editDateLabel = form.editingReportDate?.let {
                                fullDateFmt.format(it.toDate())
                            } ?: "Hari ini"
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.outlinedCardColors(containerColor = SBColor.Primary_100),
                                border = BorderStroke(1.dp, SBColor.Primary_200)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Mengedit laporan: $editDateLabel",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Primary_550
                                    )
                                    Text(
                                        text = "Laporan hanya dapat diubah dalam batas 3 hari terakhir.",
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_700
                                    )
                                }
                            }
                        } else {
                            ReportDatePickerCard(
                                candidates = dateCandidates,
                                selectedDate = form.selectedCreateDate,
                                onSelectDate = { onEvent(OutletUiEvent.SelectCreateReportDate(it)) }
                            )
                        }
                    }

                    // 1. Produk Terjual
                    item(key = "form_products_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "1. Produk terjual",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Grey_700
                                )
                                Text(
                                    text = "$selectedProductCount jenis • ${formatDecimal(totalSold)} pcs • ${formatRupiah(autoSubtotal)}",
                                    fontSize = 12.sp,
                                    fontWeight = if (totalSold > 0) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (totalSold > 0) SBColor.Primary_550 else SBColor.Grey_500
                                )
                            }
                        }
                    }

                    items(
                        items = activeProducts,
                        key = { it.id },
                        contentType = { "form_product_item" }
                    ) { prod ->
                        val qtyStr = form.productQuantities[prod.id].orEmpty()
                        val qty = qtyStr.toIntOrNull() ?: 0
                        val isSelected = qty > 0
                        val subtotal = qty.toLong() * prod.price
                        val saleLabel = if (prod.saleType == ProductSaleType.BUNGKUS) {
                            "Bungkus (${prod.pcsPerPack} pcs)"
                        } else {
                            "Satuan"
                        }

                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.28f) else Color.White
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) SBColor.Primary_200 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = prod.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Grey_700
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = SBColor.Grey_100
                                        ) {
                                            Text(
                                                text = saleLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SBColor.Grey_600,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = formatRupiah(prod.price),
                                            fontSize = 12.sp,
                                            color = SBColor.Grey_500
                                        )
                                    }
                                    if (isSelected) {
                                        Text(
                                            text = "Subtotal: ${formatRupiah(subtotal)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Primary_550
                                        )
                                    }
                                }
                                SBQuantityStepper(
                                    heightDp = 40,
                                    fieldWidthDp = 56,
                                    value = qtyStr,
                                    onValueChange = { onEvent(OutletUiEvent.UpdateProductQty(prod.id, it)) }
                                )
                            }
                        }
                    }

                    // 2. Rincian Pembayaran (Tunai & QRIS)
                    item(key = "form_payment_section", contentType = "payment_section") {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SBColor.Grey_100)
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
                                    Text(
                                        text = "2. Rincian Tunai & QRIS",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Grey_700,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "Omzet: ${formatRupiah(autoSubtotal)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Primary_550
                                    )
                                }

                                if (autoSubtotal > 0L) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            onClick = {
                                                onEvent(OutletUiEvent.UpdateCashRevenue(autoSubtotal.toString()))
                                                onEvent(OutletUiEvent.UpdateQrisRevenue("0"))
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = SBColor.Grey_100
                                        ) {
                                            Text(
                                                text = "100% Tunai",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SBColor.Grey_700,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                val rem = (autoSubtotal - qrisVal).coerceAtLeast(0L)
                                                onEvent(OutletUiEvent.UpdateCashRevenue(rem.toString()))
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = SBColor.Primary_100
                                        ) {
                                            Text(
                                                text = "Hitung Tunai (Omzet − QRIS)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SBColor.Primary_550,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                val rem = (autoSubtotal - cashVal).coerceAtLeast(0L)
                                                onEvent(OutletUiEvent.UpdateQrisRevenue(rem.toString()))
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = SBColor.Secondary_100
                                        ) {
                                            Text(
                                                text = "Hitung QRIS (Omzet − Tunai)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SBColor.Secondary_500,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = form.cashRevenueInput,
                                        onValueChange = { onEvent(OutletUiEvent.UpdateCashRevenue(it)) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Tunai (Rp)", fontSize = 12.sp) },
                                        placeholder = { Text(autoSubtotal.toString()) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SBColor.Primary_550,
                                            unfocusedBorderColor = SBColor.Grey_200
                                        )
                                    )
                                    OutlinedTextField(
                                        value = form.qrisRevenueInput,
                                        onValueChange = { onEvent(OutletUiEvent.UpdateQrisRevenue(it)) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("QRIS (Rp)", fontSize = 12.sp) },
                                        placeholder = { Text("0") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SBColor.Primary_550,
                                            unfocusedBorderColor = SBColor.Grey_200
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 3. Pengeluaran Operasional
                    item(key = "form_expenses_section", contentType = "expenses_section") {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SBColor.Grey_100)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "3. Pengeluaran operasional",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Grey_700
                                        )
                                        Text(
                                            text = if (form.expenses.isEmpty()) {
                                                "Gas LPG, plastik, minyak goreng, dll."
                                            } else {
                                                "${form.expenses.size} item • Total ${formatRupiah(totalExpense)}"
                                            },
                                            fontSize = 12.sp,
                                            color = SBColor.Grey_500
                                        )
                                    }
                                    Surface(
                                        onClick = { showAddExpenseDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SBColor.Primary_100
                                    ) {
                                        Text(
                                            text = "+ Tambah",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Primary_550,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                if (form.expenses.isNotEmpty()) {
                                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                                    form.expenses.forEach { exp ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = exp.category.displayLabel(),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = SBColor.Grey_700
                                                )
                                                if (exp.note.isNotBlank()) {
                                                    Text(exp.note, fontSize = 12.sp, color = SBColor.Grey_500)
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = formatRupiah(exp.amount),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SBColor.Grey_700
                                                )
                                                Text(
                                                    text = "Hapus",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SBColor.Primary_550,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { onEvent(OutletUiEvent.RemoveDraftExpense(exp.id)) }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Bahan Mentah Rusak
                    item(key = "form_damaged_section", contentType = "damaged_section") {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SBColor.Grey_100)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "4. Bahan mentah rusak",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Grey_700
                                        )
                                        Text(
                                            text = if (form.damagedMaterials.isEmpty()) {
                                                "Opsional jika ada bahan rusak / gagal goreng"
                                            } else {
                                                "${form.damagedMaterials.size} jenis • ${form.damagedMaterials.sumOf { it.quantity }} unit"
                                            },
                                            fontSize = 12.sp,
                                            color = SBColor.Grey_500
                                        )
                                    }
                                    Surface(
                                        onClick = { showAddDamagedDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SBColor.Secondary_100
                                    ) {
                                        Text(
                                            text = "+ Tambah",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SBColor.Secondary_500,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                if (form.damagedMaterials.isNotEmpty()) {
                                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                                    form.damagedMaterials.forEach { dmg ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "${dmg.materialName} (${dmg.quantity} unit)",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = SBColor.Grey_700
                                                )
                                                if (dmg.note.isNotBlank()) {
                                                    Text(dmg.note, fontSize = 12.sp, color = SBColor.Grey_500)
                                                }
                                            }
                                            Text(
                                                text = "Hapus",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = SBColor.Primary_550,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { onEvent(OutletUiEvent.RemoveDraftDamaged(dmg.id)) }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Ringkasan Setoran
                    item(key = "form_summary_card", contentType = "summary_card") {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SBColor.Grey_100)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Ringkasan setoran",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Grey_700
                                )
                                SBKeyValueRow(label = "Penjualan tunai", value = formatRupiah(cashVal))
                                SBKeyValueRow(label = "Penjualan QRIS", value = formatRupiah(qrisVal))
                                SBKeyValueRow(label = "Total produk terjual", value = "${formatDecimal(totalSold)} pcs")
                                SBKeyValueRow(label = "Pengeluaran operasional", value = "- ${formatRupiah(totalExpense)}")
                                SBDottedDivider(modifier = Modifier.padding(vertical = 2.dp))
                                SBKeyValueRow(
                                    label = "Estimasi setoran bersih",
                                    value = formatRupiah(netDeposit),
                                    isBold = true,
                                    valueColor = SBColor.Success_600,
                                    valueFontSize = 16.sp
                                )
                            }
                        }
                    }

                    form.errorMessage?.let { err ->
                        item(key = "form_error_alert", contentType = "error_alert") {
                            SBInlineAlert(message = err)
                        }
                    }
                }

                val ctaLabel = if (isEditing) {
                    "Simpan pembaruan • ${formatShortRupiah(netDeposit)}"
                } else {
                    "Kirim laporan • ${formatShortRupiah(netDeposit)}"
                }
                SBBottomCtaBar(
                    label = ctaLabel,
                    isLoading = form.isSaving || form.isLoadingExisting,
                    onClick = { onEvent(OutletUiEvent.SubmitDailyReport) }
                )
            }
        }
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showAddExpenseDialog = false },
            onAdd = { cat, amt, note ->
                onEvent(OutletUiEvent.AddDraftExpense(cat, amt, note))
                showAddExpenseDialog = false
            }
        )
    }

    if (showAddDamagedDialog) {
        AddDamagedMaterialDialog(
            activeMaterials = activeMaterials,
            onDismiss = { showAddDamagedDialog = false },
            onAdd = { matId, qty, note ->
                onEvent(OutletUiEvent.AddDraftDamaged(matId, qty, note))
                showAddDamagedDialog = false
            }
        )
    }
}

@Composable
private fun ReportDatePickerCard(
    candidates: List<ReportDateCandidateUi>,
    selectedDate: com.google.firebase.Timestamp?,
    onSelectDate: (com.google.firebase.Timestamp) -> Unit
) {
    val activeSelected = selectedDate ?: candidates.firstOrNull { !it.hasExistingReport }?.timestamp

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SBColor.Grey_100)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tanggal laporan",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = "Maks. 7 hari ke belakang (hanya tanggal yang belum melapor)",
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                candidates.forEach { candidate ->
                    val isSelected = activeSelected != null &&
                        isSameCalendarDay(candidate.timestamp, activeSelected)
                    val isAvailable = !candidate.hasExistingReport

                    val containerColor = when {
                        isSelected -> SBColor.Primary_550
                        !isAvailable -> SBColor.Grey_100
                        else -> Color.White
                    }
                    val borderColor = when {
                        isSelected -> SBColor.Primary_550
                        !isAvailable -> SBColor.Grey_100
                        else -> SBColor.Grey_200
                    }
                    val titleColor = when {
                        isSelected -> Color.White
                        !isAvailable -> SBColor.Grey_400
                        else -> SBColor.Grey_700
                    }
                    val subColor = when {
                        isSelected -> Color.White.copy(alpha = 0.9f)
                        !isAvailable -> SBColor.Grey_400
                        else -> SBColor.Success_600
                    }

                    Surface(
                        onClick = { if (isAvailable) onSelectDate(candidate.timestamp) },
                        enabled = isAvailable,
                        shape = RoundedCornerShape(12.dp),
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = candidate.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = if (candidate.hasExistingReport) "✓ Sudah ada" else "Belum lapor",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = subColor
                            )
                        }
                    }
                }
            }
        }
    }
}
