package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.Outlet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SBOutletFilterBottomSheet(
    title: String,
    subtitle: String,
    outlets: List<Outlet>,
    selectedOutletId: String?,
    showAllOption: Boolean,
    onDismiss: () -> Unit,
    onSelectOutlet: (String?) -> Unit,
    modifier: Modifier = Modifier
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
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier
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
