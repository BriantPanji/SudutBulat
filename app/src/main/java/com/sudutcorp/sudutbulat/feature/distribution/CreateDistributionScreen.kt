package com.sudutcorp.sudutbulat.feature.distribution

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBOutletFilterBottomSheet
import com.sudutcorp.sudutbulat.core.components.SBSelectField
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.navigation.popBackStackSafe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun CreateDistributionScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: WarehouseUiState = WarehouseUiState(),
    effects: Flow<WarehouseUiEffect> = emptyFlow(),
    onEvent: (WarehouseUiEvent) -> Unit = {}
) {
    val form = uiState.createForm
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    var showOutletPicker by rememberSaveable { mutableStateOf(false) }
    val selectedOutlet = uiState.activeOutlets.firstOrNull { it.id == form.selectedOutletId }
    val selectedItemCount = remember(form.itemQuantities) {
        form.itemQuantities.values.count { (it.toIntOrNull() ?: 0) > 0 }
    }
    val ctaLabel = if (selectedItemCount > 0) {
        "Kirim ${form.distributionType.label.lowercase()} ($selectedItemCount bahan)"
    } else {
        "Kirim distribusi sekarang"
    }

    BackHandler(enabled = form.isSaving) {
        // Prevent accidental back navigation while network save is in progress
    }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            if (effect is WarehouseUiEffect.DistributionSaved) {
                navController.popBackStackSafe()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.White,
        bottomBar = {
            SBBottomCtaBar(
                label = ctaLabel,
                isLoading = form.isSaving,
                onClick = { onEvent(WarehouseUiEvent.SubmitCreateDistribution) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(innerPadding)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        ) {
            SBSubHeader(
                eyebrow = "Admin Gudang",
                title = "Buat distribusi ${form.distributionType.label.lowercase()}",
                onBackClick = { if (!form.isSaving) navController.popBackStackSafe() },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            )

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "create_outlet", contentType = "outlet") {
                    SBSelectField(
                        label = "Outlet tujuan",
                        valueText = selectedOutlet?.let {
                            if (it.name.startsWith("Outlet", ignoreCase = true)) it.name else "Outlet ${it.name}"
                        } ?: "Pilih outlet tujuan",
                        isPlaceholder = selectedOutlet == null,
                        onClick = { showOutletPicker = true }
                    )
                }

                item(key = "create_delivery_method", contentType = "delivery_method") {
                    DeliveryMethodSelector(
                        selected = form.deliveryMethod,
                        onSelected = { onEvent(WarehouseUiEvent.SelectDeliveryMethod(it)) }
                    )
                }

                if (form.distributionType == DistributionType.ROUTINE && selectedOutlet != null) {
                    item(key = "create_preset_banner", contentType = "preset_banner") {
                        val hasPreset = selectedOutlet.routinePreset.any { it.quantity > 0 }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasPreset) SBColor.Success_100.copy(alpha = 0.7f) else SBColor.Warning_100
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (hasPreset) {
                                        "Terisi otomatis dari preset (dapat disesuaikan)"
                                    } else {
                                        "Preset rutin outlet ini belum diatur"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (hasPreset) SBColor.Success_600 else SBColor.Warning_600,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasPreset) {
                                    Text(
                                        text = "Reset",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Primary_550,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onEvent(WarehouseUiEvent.ApplyOutletPresetToForm) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "create_materials_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Jumlah bahan mentah",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_700
                        )
                        if (selectedItemCount > 0) {
                            Text(
                                text = "$selectedItemCount bahan dipilih",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }

                items(
                    items = uiState.activeMaterials,
                    key = { it.id },
                    contentType = { "dist_material_input" }
                ) { mat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(mat.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_700)
                            Text("Satuan: ${mat.unit.firestoreValue}", fontSize = 12.sp, color = SBColor.Grey_500)
                        }
                        OutlinedTextField(
                            value = form.itemQuantities[mat.id].orEmpty(),
                            onValueChange = { onEvent(WarehouseUiEvent.UpdateItemQuantity(mat.id, it)) },
                            modifier = Modifier.width(108.dp),
                            placeholder = { Text("0", fontSize = 13.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SBColor.Primary_550,
                                unfocusedBorderColor = SBColor.Grey_200
                            )
                        )
                    }
                }

                item(key = "create_note", contentType = "note") {
                    OutlinedTextField(
                        value = form.note,
                        onValueChange = { onEvent(WarehouseUiEvent.UpdateNote(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Catatan pengiriman (opsional)") },
                        placeholder = {
                            Text(
                                if (form.distributionType == DistributionType.ROUTINE) {
                                    "Distribusi rutin pagi hari"
                                } else {
                                    "Tambahan stok siang hari"
                                }
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SBColor.Primary_550,
                            unfocusedBorderColor = SBColor.Grey_200
                        )
                    )
                }

                form.errorMessage?.let { err ->
                    item(key = "create_error", contentType = "error") {
                        Text(text = err, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Primary_550)
                    }
                }
            }
        }
    }

    if (showOutletPicker) {
        SBOutletFilterBottomSheet(
            title = "Pilih outlet tujuan",
            subtitle = "Cari nama atau alamat outlet tujuan pengiriman.",
            outlets = uiState.activeOutlets,
            selectedOutletId = form.selectedOutletId,
            showAllOption = false,
            onDismiss = { showOutletPicker = false },
            onSelectOutlet = { chosenId ->
                if (!chosenId.isNullOrBlank()) {
                    onEvent(WarehouseUiEvent.SelectOutlet(chosenId))
                }
                showOutletPicker = false
            }
        )
    }
}
