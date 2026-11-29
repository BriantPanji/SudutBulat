package com.sudutcorp.sudutbulat.feature.outlet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.navigation.popBackStackSafe
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.feature.profile.rememberProfilePhotoLauncher
import com.sudutcorp.sudutbulat.core.components.OutletLocationPickerDialog
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBLabeledTextField
import com.sudutcorp.sudutbulat.core.components.SBOutletMapPreview
import com.sudutcorp.sudutbulat.core.components.SBSelectField
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.util.formatCoordinate
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ThousandSeparatorVisualTransformation
import com.sudutcorp.sudutbulat.core.util.TimeVisualTransformation
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEffect
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOutletScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OwnerUiState = OwnerUiState(),
    effects: Flow<OwnerUiEffect> = emptyFlow(),
    onEvent: (OwnerUiEvent) -> Unit = {},
    onAddNewUserClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var showStaffSheet by rememberSaveable { mutableStateOf(false) }
    var showMapPicker by rememberSaveable { mutableStateOf(false) }
    val staffSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val thousandTransformation = remember { ThousandSeparatorVisualTransformation() }
    val timeTransformation = remember { TimeVisualTransformation() }

    val form = uiState.addOutletForm
    val isEditing = form.editingOutletId != null
    val photoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { bytes -> onEvent(OwnerUiEvent.AddOutletPhotoSelected(bytes)) },
        onError = { msg -> onEvent(OwnerUiEvent.AddOutletPhotoError(msg)) },
        targetSizePx = ProfileImageProcessor.TARGET_CATALOG_PX,
        enableCrop = true
    )
    val activeExistingPhotoUrl = if (form.removeExistingPhoto) null else form.existingPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
    val photoModel = remember(form.pendingPhotoBytes, activeExistingPhotoUrl) {
        form.pendingPhotoBytes ?: ProfileImageProcessor.toCoilModel(activeExistingPhotoUrl)
    }
    val hasOutletPhoto = photoModel != null
    var photoState by remember(photoModel) {
        mutableStateOf<AsyncImagePainter.State>(
            if (photoModel != null) AsyncImagePainter.State.Loading(null) else AsyncImagePainter.State.Empty
        )
    }
    val isPhotoLoaded = photoState is AsyncImagePainter.State.Success
    val isPhotoLoading = photoModel != null && photoState is AsyncImagePainter.State.Loading
    val availableStaff = remember(uiState.users) {
        uiState.users.filter {
            it.isActive && it.role == Role.OUTLET
        }
    }
    val selectedStaffNames = remember(availableStaff, form.selectedStaffIds) {
        availableStaff
            .filter { it.id in form.selectedStaffIds }
            .joinToString(", ") { it.name }
    }

    LaunchedEffect(Unit) {
        effects.collect { effect ->
            if (effect is OwnerUiEffect.NavigateBack) {
                navController.popBackStackSafe()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.White,
        bottomBar = {
            SBBottomCtaBar(
                label = if (isEditing) "Simpan perubahan" else "Simpan outlet",
                isLoading = form.isSaving,
                onClick = { onEvent(OwnerUiEvent.SubmitNewOutlet) }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SBSubHeader(
                eyebrow = "Owner",
                title = if (isEditing) "Edit outlet" else "Tambah outlet",
                onBackClick = { navController.popBackStackSafe() }
            )

            Spacer(modifier = Modifier.height(4.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Foto profil outlet (opsional)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SBColor.Grey_700
                )
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SBColor.Primary_100),
                                contentAlignment = Alignment.Center
                            ) {
                                if (photoModel != null) {
                                    AsyncImage(
                                        model = photoModel,
                                        contentDescription = "Preview foto outlet",
                                        contentScale = ContentScale.Crop,
                                        onState = { photoState = it },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                when {
                                    isPhotoLoaded -> Unit
                                    isPhotoLoading -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = SBColor.Primary_550
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_store),
                                            contentDescription = null,
                                            tint = SBColor.Tertiary_400,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (hasOutletPhoto) "Foto siap digunakan" else "Belum ada foto",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Grey_700
                                )
                                Text(
                                    text = if (hasOutletPhoto) {
                                        "Foto akan tampil pada kartu dan detail outlet."
                                    } else {
                                        "Tambahkan foto outlet agar mudah dikenali, atau biarkan ikon default."
                                    },
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = SBColor.Grey_500
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    photoLauncher.launchGalleryPicker()
                                },
                                enabled = !form.isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SBColor.Grey_200),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_gallery),
                                        contentDescription = null,
                                        tint = SBColor.Grey_700,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Galeri",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Grey_700,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    photoLauncher.launchCameraCapture()
                                },
                                enabled = !form.isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SBColor.Primary_200),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SBColor.Primary_100.copy(alpha = 0.35f)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_camera),
                                        contentDescription = null,
                                        tint = SBColor.Primary_550,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Kamera",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Primary_550,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            if (hasOutletPhoto) {
                                OutlinedButton(
                                    onClick = {
                                        focusManager.clearFocus()
                                        onEvent(OwnerUiEvent.AddOutletPhotoRemoved)
                                    },
                                    enabled = !form.isSaving,
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(38.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SBColor.Primary_200),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_trash),
                                        contentDescription = "Hapus foto outlet",
                                        tint = SBColor.Primary_550,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SBLabeledTextField(
                label = "Nama outlet",
                value = form.name,
                placeholder = "Outlet Kemang",
                leadingIconRes = R.drawable.ic_store,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                onValueChange = { onEvent(OwnerUiEvent.AddOutletNameChanged(it)) }
            )

            SBLabeledTextField(
                label = "Alamat lengkap",
                value = form.address,
                placeholder = "Jl. Jenderal Sudirman No. 28, Medan",
                leadingIconRes = R.drawable.ic_store,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                onValueChange = { onEvent(OwnerUiEvent.AddOutletAddressChanged(it)) }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Titik lokasi di peta",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = formatCoordinate(form.latitude, form.longitude),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SBColor.Grey_500
                    )
                }

                SBOutletMapPreview(
                    latitude = form.latitude,
                    longitude = form.longitude,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    onClick = {
                        focusManager.clearFocus()
                        showMapPicker = true
                    }
                )

                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        showMapPicker = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SBColor.Primary_300),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SBColor.Primary_550)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_location_pin),
                        contentDescription = null,
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (form.hasCustomCoordinate) "Ubah titik lokasi di peta" else "Pilih titik lokasi di peta",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SBLabeledTextField(
                    modifier = Modifier.weight(1f),
                    label = "Jam buka",
                    value = form.openTime,
                    placeholder = "08.00",
                    leadingIconRes = R.drawable.calendar,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                    visualTransformation = timeTransformation,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                    onValueChange = { onEvent(OwnerUiEvent.AddOutletOpenTimeChanged(it)) }
                )
                SBLabeledTextField(
                    modifier = Modifier.weight(1f),
                    label = "Jam tutup",
                    value = form.closeTime,
                    placeholder = "21.00",
                    leadingIconRes = R.drawable.calendar,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                    visualTransformation = timeTransformation,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                    onValueChange = { onEvent(OwnerUiEvent.AddOutletCloseTimeChanged(it)) }
                )
            }

            SBLabeledTextField(
                label = "Target penjualan harian",
                value = form.dailyTargetInput,
                placeholder = "2.000.000",
                leadingIconRes = R.drawable.ic_wallet,
                prefixText = "Rp",
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                visualTransformation = thousandTransformation,
                onImeAction = { focusManager.clearFocus() },
                onValueChange = { onEvent(OwnerUiEvent.AddOutletTargetChanged(it)) }
            )

            if (isEditing) {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_200)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Status outlet aktif",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SBColor.Grey_700
                            )
                            Text(
                                text = if (form.isActive) {
                                    "Outlet aktif dan masuk ringkasan operasional harian."
                                } else {
                                    "Outlet dinonaktifkan sementara dari target operasional."
                                },
                                fontSize = 12.sp,
                                color = SBColor.Grey_500
                            )
                        }
                        Switch(
                            checked = form.isActive,
                            onCheckedChange = { onEvent(OwnerUiEvent.AddOutletActiveChanged(it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = SBColor.Primary_550
                            )
                        )
                    }
                }
            } else {
                SBSelectField(
                    label = "Staf outlet (min. 1)",
                    valueText = selectedStaffNames.ifBlank { "Pilih staf yang ditugaskan" },
                    isPlaceholder = selectedStaffNames.isBlank(),
                    onClick = {
                        focusManager.clearFocus()
                        showStaffSheet = true
                    }
                )

                SBInlineAlert(
                    message = "Staf ditugaskan permanen ke outlet ini dan tidak berpindah lokasi."
                )
            }

            form.errorMessage?.let { errorMsg ->
                Text(
                    text = errorMsg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SBColor.Primary_550
                )
            }
        }
    }

    if (showMapPicker) {
        OutletLocationPickerDialog(
            initialLatitude = form.latitude,
            initialLongitude = form.longitude,
            useDeviceLocationOnStart = !isEditing && !form.hasCustomCoordinate,
            onDismiss = { showMapPicker = false },
            onConfirm = { lat, lng ->
                onEvent(OwnerUiEvent.AddOutletCoordinateChanged(lat, lng))
                showMapPicker = false
            }
        )
    }

    if (showStaffSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStaffSheet = false },
            sheetState = staffSheetState,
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
                    Text("Pilih staf outlet", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                    TextButton(
                        onClick = {
                            showStaffSheet = false
                            onAddNewUserClick()
                        }
                    ) {
                        Text("+ Buat staf baru", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = availableStaff,
                        key = { it.id },
                        contentType = { "staff_option" }
                    ) { staff ->
                        val isChecked = staff.id in form.selectedStaffIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEvent(OwnerUiEvent.ToggleAddOutletStaff(staff.id)) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(staff.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_700)
                                Text(staff.email, fontSize = 12.sp, color = SBColor.Grey_500)
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { onEvent(OwnerUiEvent.ToggleAddOutletStaff(staff.id)) },
                                colors = CheckboxDefaults.colors(checkedColor = SBColor.Primary_550)
                            )
                        }
                    }
                }

                Button(
                    onClick = { showStaffSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                ) {
                    Text("Selesai", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
