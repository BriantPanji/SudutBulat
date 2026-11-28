package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatShortRupiah
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material

private val QUICK_EXPENSE_AMOUNTS = listOf(15_000L, 20_000L, 22_000L, 50_000L)
private val QUICK_DAMAGED_REASONS = listOf(
    "Pecah saat digoreng",
    "Kempes kena hujan",
    "Asam / tidak layak jual"
)

@Composable
internal fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onAdd: (ExpenseCategory, Long, String) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(ExpenseCategory.GAS) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var noteInput by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Catat pengeluaran operasional", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val shortLabel = when (cat) {
                            ExpenseCategory.GAS -> "Gas"
                            ExpenseCategory.PLASTIC_BAG -> "Plastik"
                            ExpenseCategory.OTHER -> "Lainnya"
                        }
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(shortLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            shape = RoundedCornerShape(9.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SBColor.Primary_100,
                                selectedLabelColor = SBColor.Primary_550
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_EXPENSE_AMOUNTS.forEach { amt ->
                        Surface(
                            onClick = { amountInput = amt.toString() },
                            shape = RoundedCornerShape(8.dp),
                            color = SBColor.Grey_100
                        ) {
                            Text(
                                text = formatShortRupiah(amt),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_700,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    placeholder = { Text("22000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Catatan") },
                    placeholder = {
                        Text(
                            when (category) {
                                ExpenseCategory.GAS -> "Beli Gas LPG 3kg"
                                ExpenseCategory.PLASTIC_BAG -> "Plastik kresek & tusuk lidi"
                                ExpenseCategory.OTHER -> "Minyak goreng 2 liter"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amt = amountInput.toLongOrNull() ?: 0L
                    if (amt > 0L) {
                        onAdd(category, amt, noteInput)
                    }
                }
            ) {
                Text("Tambah", fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SBColor.Grey_600)
            }
        }
    )
}

@Composable
internal fun AddDamagedMaterialDialog(
    activeMaterials: List<Material>,
    onDismiss: () -> Unit,
    onAdd: (String, Int, String) -> Unit
) {
    var selectedMatId by rememberSaveable { mutableStateOf(activeMaterials.firstOrNull()?.id.orEmpty()) }
    var qtyInput by rememberSaveable { mutableStateOf("") }
    var noteInput by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Laporkan bahan mentah rusak", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pilih bahan mentah:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_600)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = activeMaterials,
                        key = { it.id },
                        contentType = { "damaged_material_choice" }
                    ) { mat ->
                        val isChosen = selectedMatId == mat.id
                        OutlinedCard(
                            onClick = { selectedMatId = mat.id },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isChosen) SBColor.Primary_100.copy(alpha = 0.4f) else Color.White
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isChosen) SBColor.Primary_400 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = mat.name,
                                    fontSize = 13.sp,
                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isChosen) SBColor.Primary_550 else SBColor.Grey_700
                                )
                                Text(
                                    text = mat.unit.firestoreValue,
                                    fontSize = 11.sp,
                                    color = SBColor.Grey_500
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter(Char::isDigit) },
                    label = { Text("Jumlah rusak") },
                    placeholder = { Text("5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_DAMAGED_REASONS.forEach { reason ->
                        Surface(
                            onClick = { noteInput = reason },
                            shape = RoundedCornerShape(8.dp),
                            color = SBColor.Grey_100
                        ) {
                            Text(
                                text = reason,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SBColor.Grey_700,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Alasan / catatan") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val qty = qtyInput.toIntOrNull() ?: 0
                    if (selectedMatId.isNotBlank() && qty > 0) {
                        onAdd(selectedMatId, qty, noteInput)
                    }
                }
            ) {
                Text("Tambah", fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SBColor.Grey_600)
            }
        }
    )
}
