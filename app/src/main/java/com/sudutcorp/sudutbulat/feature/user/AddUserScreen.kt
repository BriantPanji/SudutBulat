package com.sudutcorp.sudutbulat.feature.user

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBLabeledTextField
import com.sudutcorp.sudutbulat.core.components.SBPasswordTextField
import com.sudutcorp.sudutbulat.core.components.SBSectionCard
import com.sudutcorp.sudutbulat.core.components.SBSelectField
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.owner.OutletPerformanceUi
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEffect
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState
import com.sudutcorp.sudutbulat.feature.profile.rememberProfilePhotoLauncher
import com.sudutcorp.sudutbulat.navigation.popBackStackSafe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddUserScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    preselectedOutletId: String? = null,
    uiState: OwnerUiState = OwnerUiState(),
    effects: Flow<OwnerUiEffect> = emptyFlow(),
    onEvent: (OwnerUiEvent) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var showOutletSheet by rememberSaveable { mutableStateOf(false) }
    val form = uiState.addUserForm
    val activeOutlets = remember(uiState.outletItems) {
        uiState.outletItems.filter { it.isActive }
    }
    val selectedOutlet = remember(activeOutlets, form.selectedOutletId) {
        activeOutlets.firstOrNull { it.id == form.selectedOutletId }
            ?: activeOutlets.firstOrNull()
    }
    val photoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { bytes -> onEvent(OwnerUiEvent.AddUserPhotoSelected(bytes)) },
        onError = { msg -> onEvent(OwnerUiEvent.AddUserPhotoError(msg)) },
        enableCrop = true
    )

    LaunchedEffect(preselectedOutletId) {
        if (!preselectedOutletId.isNullOrBlank()) {
            onEvent(OwnerUiEvent.InitAddUserForm(preselectedOutletId))
        }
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
                label = "Buat akun pengguna",
                isLoading = form.isSaving,
                onClick = {
                    focusManager.clearFocus()
                    onEvent(OwnerUiEvent.SubmitNewUser)
                }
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SBSubHeader(
                eyebrow = "Owner",
                title = "Tambah pengguna",
                onBackClick = { navController.popBackStackSafe() }
            )

            // 1. Peran & Penugasan
            SBSectionCard(title = "Peran & penugasan") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RoleOptionCard(
                        title = "Staf Outlet",
                        subtitle = "Operasional & laporan harian",
                        iconRes = R.drawable.ic_store,
                        isSelected = form.selectedRole == Role.OUTLET,
                        onClick = { onEvent(OwnerUiEvent.AddUserRoleSelected(Role.OUTLET)) },
                        modifier = Modifier.weight(1f)
                    )
                    RoleOptionCard(
                        title = "Admin Gudang",
                        subtitle = "Distribusi stok & katalog",
                        iconRes = R.drawable.ic_box,
                        isSelected = form.selectedRole == Role.WAREHOUSE,
                        onClick = { onEvent(OwnerUiEvent.AddUserRoleSelected(Role.WAREHOUSE)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = form.selectedRole == Role.OUTLET) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SBSelectField(
                            label = "Tugaskan ke outlet",
                            valueText = selectedOutlet?.displayName ?: "Pilih outlet aktif",
                            isPlaceholder = selectedOutlet == null,
                            onClick = {
                                focusManager.clearFocus()
                                showOutletSheet = true
                            }
                        )
                        selectedOutlet?.address?.takeIf { it.isNotBlank() }?.let { addr ->
                            Text(
                                text = "$addr · ${selectedOutlet.activeStaffCount} staf aktif",
                                fontSize = 12.sp,
                                color = SBColor.Grey_500,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                SBInlineAlert(
                    message = if (form.selectedRole == Role.OUTLET) {
                        "Staf outlet bertugas tetap pada satu outlet untuk menerima stok dan mengirim laporan harian."
                    } else {
                        "Admin gudang mengelola katalog bahan mentah dan distribusi stok dari Gudang Pusat."
                    }
                )
            }

            // 2. Identitas & Foto Profil
            SBSectionCard(title = "Identitas pengguna") {
                AddUserPhotoPickerRow(
                    fullName = form.fullName,
                    pendingPhotoBytes = form.pendingPhotoBytes,
                    isSaving = form.isSaving,
                    onGalleryClick = {
                        focusManager.clearFocus()
                        photoLauncher.launchGalleryPicker()
                    },
                    onCameraClick = {
                        focusManager.clearFocus()
                        photoLauncher.launchCameraCapture()
                    },
                    onRemoveClick = {
                        focusManager.clearFocus()
                        onEvent(OwnerUiEvent.AddUserPhotoRemoved)
                    }
                )

                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                SBLabeledTextField(
                    label = "Nama lengkap",
                    value = form.fullName,
                    placeholder = "Dimas Prasetyo",
                    leadingIconRes = R.drawable.ic_user,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                    onValueChange = { onEvent(OwnerUiEvent.AddUserNameChanged(it)) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SBLabeledTextField(
                        label = "Kode login",
                        value = form.loginCode,
                        placeholder = if (form.selectedRole == Role.WAREHOUSE) "gudang_budi" else "staff_dimas",
                        leadingIconRes = R.drawable.ic_info,
                        prefixText = "@",
                        imeAction = ImeAction.Next,
                        onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                        onValueChange = { onEvent(OwnerUiEvent.AddUserLoginCodeChanged(it)) }
                    )
                    Text(
                        text = "Otomatis dibuat dari nama, boleh diubah (huruf kecil, angka, _). Dipakai sebagai kode login.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = SBColor.Grey_500
                    )
                }
            }

            // 3. Kredensial Masuk
            SBSectionCard(title = "Kredensial masuk") {
                SBLabeledTextField(
                    label = "Email akun",
                    value = form.email,
                    placeholder = "dimas@gmail.com",
                    leadingIconRes = R.drawable.ic_info,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                    onValueChange = { onEvent(OwnerUiEvent.AddUserEmailChanged(it)) }
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SBPasswordTextField(
                        label = "Kata sandi sementara",
                        value = form.password,
                        placeholder = "Minimal 6 karakter",
                        enabled = !form.isSaving,
                        imeAction = ImeAction.Next,
                        onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                        onValueChange = { onEvent(OwnerUiEvent.AddUserPasswordChanged(it)) }
                    )
                    Text(
                        text = "Pengguna dapat mengganti kata sandi ini sendiri dari halaman Profil.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = SBColor.Grey_500
                    )
                }

                SBPasswordTextField(
                    label = "Konfirmasi kata sandi",
                    value = form.confirmPassword,
                    placeholder = "Ulangi kata sandi sementara",
                    enabled = !form.isSaving,
                    isError = form.confirmPassword.isNotEmpty() && form.confirmPassword != form.password,
                    imeAction = ImeAction.Done,
                    onImeAction = { focusManager.clearFocus() },
                    onValueChange = { onEvent(OwnerUiEvent.AddUserConfirmPasswordChanged(it)) }
                )
            }

            form.errorMessage?.let { errorMsg ->
                SBInlineAlert(
                    message = errorMsg,
                    isError = true
                )
            }
        }
    }

    if (showOutletSheet) {
        AddUserOutletPickerSheet(
            outlets = activeOutlets,
            selectedOutletId = selectedOutlet?.id.orEmpty(),
            onDismiss = { showOutletSheet = false },
            onSelectOutlet = { outletId ->
                onEvent(OwnerUiEvent.AddUserOutletSelected(outletId))
                showOutletSheet = false
            }
        )
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.7f) else Color.White
    val borderColor = if (isSelected) SBColor.Primary_550 else SBColor.Grey_200
    val iconBg = if (isSelected) SBColor.Primary_550 else SBColor.Grey_100
    val iconTint = if (isSelected) Color.White else SBColor.Grey_600
    val titleColor = if (isSelected) SBColor.Primary_600 else SBColor.Grey_700

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = RoundedCornerShape(10.dp),
                color = iconBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (isSelected) {
                Surface(
                    modifier = Modifier.size(20.dp),
                    shape = CircleShape,
                    color = SBColor.Primary_550
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check),
                            contentDescription = "Terpilih",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = if (isSelected) SBColor.Primary_500 else SBColor.Grey_500,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddUserPhotoPickerRow(
    fullName: String,
    pendingPhotoBytes: ByteArray?,
    isSaving: Boolean,
    onGalleryClick: () -> Unit,
    onCameraClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = pendingPhotoBytes
    ) {
        value = pendingPhotoBytes?.let { ProfileImageProcessor.decodeJpegBytes(it) }
    }
    val initials = remember(fullName) {
        if (fullName.isBlank()) "?" else buildInitials(fullName)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(SBColor.Primary_100)
                    .border(1.5.dp, SBColor.Primary_200, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap!!,
                        contentDescription = "Preview foto profil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = initials,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Primary_550
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (pendingPhotoBytes != null) "Foto profil siap diunggah" else "Foto profil (opsional)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = if (pendingPhotoBytes != null) {
                        "Foto akan otomatis tersimpan saat akun dibuat."
                    } else {
                        "Jika dikosongkan, avatar menampilkan inisial nama."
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
                onClick = onGalleryClick,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SBColor.Grey_200),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gallery),
                    contentDescription = null,
                    tint = SBColor.Grey_700,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Galeri",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onCameraClick,
                enabled = !isSaving,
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
                Icon(
                    painter = painterResource(R.drawable.ic_camera),
                    contentDescription = null,
                    tint = SBColor.Primary_550,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kamera",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550,
                    maxLines = 1
                )
            }

            if (pendingPhotoBytes != null) {
                OutlinedButton(
                    onClick = onRemoveClick,
                    enabled = !isSaving,
                    modifier = Modifier
                        .width(42.dp)
                        .height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SBColor.Primary_200),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_trash),
                        contentDescription = "Hapus foto",
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddUserOutletPickerSheet(
    outlets: List<OutletPerformanceUi>,
    selectedOutletId: String,
    onDismiss: () -> Unit,
    onSelectOutlet: (String) -> Unit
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
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Pilih outlet penugasan",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = "Hanya menampilkan outlet aktif.",
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }

            if (outlets.isEmpty()) {
                SBInlineAlert(
                    message = "Belum ada outlet aktif. Tambahkan atau aktifkan outlet terlebih dahulu."
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = outlets,
                        key = { it.id },
                        contentType = { "outlet_option" }
                    ) { outlet ->
                        val isSelected = outlet.id == selectedOutletId
                        OutlinedCard(
                            onClick = { onSelectOutlet(outlet.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = if (isSelected) SBColor.Primary_100.copy(alpha = 0.4f) else Color.White
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) SBColor.Primary_300 else SBColor.Grey_100
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = outlet.displayName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SBColor.Grey_700
                                    )
                                    Text(
                                        text = outlet.address,
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${outlet.activeStaffCount} staf aktif · ${outlet.openTime}–${outlet.closeTime}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SBColor.Secondary_500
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
