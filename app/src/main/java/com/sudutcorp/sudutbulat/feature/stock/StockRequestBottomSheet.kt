package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBQuantityStepper
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.feature.outlet.StockRequestFormState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockRequestBottomSheet(
    activeMaterials: List<Material>,
    form: StockRequestFormState,
    onDismiss: () -> Unit,
    onUpdateQty: (String, String) -> Unit,
    onUpdateNote: (String) -> Unit,
    onResetForm: () -> Unit,
    onSubmit: () -> Unit
) {
    var materialQuery by rememberSaveable { mutableStateOf("") }

    val filteredMaterials = remember(activeMaterials, materialQuery) {
        val q = materialQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) {
            activeMaterials
        } else {
            activeMaterials.filter { mat ->
                mat.name.lowercase(Locale.ROOT).contains(q) ||
                    mat.unit.firestoreValue.lowercase(Locale.ROOT).contains(q)
            }
        }
    }
    val selectedItemCount = remember(form.itemQuantities) {
        form.itemQuantities.values.count { (it.toIntOrNull() ?: 0) > 0 }
    }
    val totalRequestedUnits = remember(form.itemQuantities) {
        form.itemQuantities.values.sumOf { it.toIntOrNull() ?: 0 }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Request tambahan stok",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = if (selectedItemCount > 0) {
                            "$selectedItemCount bahan dipilih • Total $totalRequestedUnits unit"
                        } else {
                            "Pilih bahan mentah dan jumlah yang dibutuhkan"
                        },
                        fontSize = 12.sp,
                        fontWeight = if (selectedItemCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedItemCount > 0) SBColor.Primary_550 else SBColor.Grey_500
                    )
                }
                if (selectedItemCount > 0) {
                    Text(
                        text = "Reset",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !form.isSaving, onClick = onResetForm)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            SBSearchBar(
                query = materialQuery,
                onQueryChange = { materialQuery = it },
                placeholder = "Cari nama bahan mentah..."
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredMaterials.isEmpty()) {
                    item(key = "req_empty_materials", contentType = "empty_materials") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Bahan tidak ditemukan.",
                                fontSize = 13.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredMaterials,
                        key = { it.id },
                        contentType = { "req_material_item" }
                    ) { mat ->
                        val qtyStr = form.itemQuantities[mat.id].orEmpty()
                        val isSelected = (qtyStr.toIntOrNull() ?: 0) > 0
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.35f) else Color.White
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) SBColor.Primary_200 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = mat.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Grey_700,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Satuan: ${mat.unit.firestoreValue}",
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500
                                    )
                                }
                                SBQuantityStepper(
                                    value = qtyStr,
                                    onValueChange = { onUpdateQty(mat.id, it) }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = form.note,
                onValueChange = onUpdateNote,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Alasan permintaan (opsional)") },
                placeholder = { Text("Stok menipis karena pesanan ramai") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SBColor.Primary_550,
                    unfocusedBorderColor = SBColor.Grey_200
                )
            )

            form.errorMessage?.let { err ->
                SBInlineAlert(message = err)
            }

            val ctaLabel = if (selectedItemCount > 0) {
                "Kirim permintaan ($selectedItemCount bahan)"
            } else {
                "Kirim permintaan ke Gudang"
            }

            Button(
                onClick = onSubmit,
                enabled = !form.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
            ) {
                if (form.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text(ctaLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
