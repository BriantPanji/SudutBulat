package com.sudutcorp.sudutbulat.feature.profile

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBAvatar
import com.sudutcorp.sudutbulat.core.components.SBConfirmDialog
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBPhotoPreviewDialog
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiState
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState

@Composable
fun ProfileScreen(
    navController: NavHostController,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
    userRole: Role = Role.OWNER,
    userEmail: String? = null,
    ownerUiState: OwnerUiState = OwnerUiState(),
    warehouseUiState: WarehouseUiState = WarehouseUiState(),
    catalogItemsCount: Int = 0,
    outletUiState: OutletUiState = OutletUiState(),
    onOutletEvent: (OutletUiEvent) -> Unit = {},
    profileUiState: ProfileUiState = ProfileUiState(),
    onProfileEvent: (ProfileUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToAddUser: () -> Unit = {},
    onNavigateToOutletList: () -> Unit = {},
    onNavigateToCatalog: () -> Unit = {},
    onNavigateToOwnerReviewReports: () -> Unit = {},
    onNavigateToCreateDistribution: () -> Unit = {},
    onNavigateToWarehouseRequests: () -> Unit = {},
    onNavigateToWarehouseCatalog: () -> Unit = {},
    onNavigateToOutletStockConfirm: () -> Unit = {},
    onNavigateToOutletStockRequest: () -> Unit = {},
    onNavigateToOutletReport: () -> Unit = {}
) {
    val context = LocalContext.current
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showAccountInfoSheet by rememberSaveable { mutableStateOf(false) }
    var showAssignedOutletSheet by rememberSaveable { mutableStateOf(false) }
    var showWarehouseTeamSheet by rememberSaveable { mutableStateOf(false) }
    var showAboutAppSheet by rememberSaveable { mutableStateOf(false) }

    val identity = remember(
        profileUiState.users,
        profileUiState.localPhotoOverrides,
        userRole,
        userEmail,
        ownerUiState.ownerName,
        ownerUiState.ownerEmail
    ) {
        resolveProfileIdentity(
            state = profileUiState,
            userRole = userRole,
            userEmail = userEmail,
            ownerFallbackName = ownerUiState.ownerName,
            ownerFallbackEmail = ownerUiState.ownerEmail
        )
    }

    val assignedOutlet = outletUiState.assignedOutlet
    val assignedOutletDisplayName = remember(assignedOutlet) {
        assignedOutlet?.let { outlet ->
            if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
        }
    }
    val outletTeammates = remember(profileUiState.users, assignedOutlet?.id) {
        val targetId = assignedOutlet?.id ?: return@remember emptyList()
        profileUiState.users.filter { it.role == Role.OUTLET && it.outletId == targetId && it.isActive }
    }
    val warehouseTeam = remember(profileUiState.users) {
        profileUiState.users.filter { it.role == Role.WAREHOUSE && it.isActive }
    }

    val hasProfilePhoto = !identity.photoUrl.isNullOrBlank()
    var showPhotoPreview by rememberSaveable(identity.userId, identity.photoUrl) { mutableStateOf(false) }
    val photoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { jpegBytes ->
            onProfileEvent(
                ProfileUiEvent.UploadProfilePhoto(
                    userId = identity.userId,
                    jpegBytes = jpegBytes
                )
            )
        },
        onError = { errorMsg ->
            onProfileEvent(ProfileUiEvent.PhotoProcessFailed(errorMsg))
        },
        enableCrop = true
    )

    val kpiStats = remember(userRole, ownerUiState, warehouseUiState, catalogItemsCount, outletUiState) {
        when (userRole) {
            Role.OWNER -> listOf(
                ProfileStatItem(
                    value = "${ownerUiState.activeOutletsCount}",
                    label = "Outlet aktif"
                ),
                ProfileStatItem(
                    value = "${ownerUiState.users.size}",
                    label = "Total akun"
                ),
                ProfileStatItem(
                    value = "${ownerUiState.dashboardMetrics.reviewReportsCount}",
                    label = "Perlu tinjau",
                    highlight = ownerUiState.dashboardMetrics.reviewReportsCount > 0
                )
            )
            Role.WAREHOUSE -> listOf(
                ProfileStatItem(
                    value = "${warehouseUiState.outletsCompletedMorningCount}/${warehouseUiState.activeOutlets.size}",
                    label = "Rutin pagi"
                ),
                ProfileStatItem(
                    value = "${warehouseUiState.todayPendingAdditionalCount}",
                    label = "Request baru",
                    highlight = warehouseUiState.todayPendingAdditionalCount > 0
                ),
                ProfileStatItem(
                    value = "$catalogItemsCount",
                    label = "Item katalog"
                )
            )
            Role.OUTLET -> {
                val metrics = outletUiState.dashboardMetrics
                listOf(
                    ProfileStatItem(
                        value = "${metrics.targetPercent}%",
                        label = "Target hari ini"
                    ),
                    ProfileStatItem(
                        value = "${metrics.pendingConfirmCount}",
                        label = "Cek stok",
                        highlight = metrics.pendingConfirmCount > 0
                    ),
                    ProfileStatItem(
                        value = if (metrics.hasTodayReport) "Sudah" else "Belum",
                        label = "Laporan",
                        highlight = !metrics.hasTodayReport
                    )
                )
            }
        }
    }

    val headerEyebrow = if (userRole == Role.OUTLET && !assignedOutletDisplayName.isNullOrBlank()) {
        assignedOutletDisplayName
    } else {
        identity.roleLabel
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SBPageHeader(
            eyebrow = headerEyebrow,
            title = "Profil",
            unreadNotificationCount = unreadNotificationCount,
            onNotificationClick = onNavigateToNotifications
        )

        ProfileHeroCard(
            identity = identity,
            userRole = userRole,
            isPhotoUpdating = profileUiState.isPhotoUpdating,
            stats = kpiStats,
            onAvatarClick = {
                if (!profileUiState.isPhotoUpdating) {
                    if (hasProfilePhoto) {
                        showPhotoPreview = true
                    } else {
                        onProfileEvent(ProfileUiEvent.OpenPhotoOptionsSheet)
                    }
                }
            },
            onCameraClick = {
                if (!profileUiState.isPhotoUpdating) {
                    onProfileEvent(ProfileUiEvent.OpenPhotoOptionsSheet)
                }
            },
            onCopyLoginCode = {
                if (identity.userId.isNotBlank()) {
                    copyTextToClipboard(context, "Kode login", identity.userId)
                    Toast.makeText(context, "Kode login \"${identity.userId}\" disalin", Toast.LENGTH_SHORT).show()
                }
            }
        )

        // Kartu Outlet Penugasan khusus Staf Outlet
        if (userRole == Role.OUTLET && assignedOutlet != null) {
            AssignedOutletSummaryCard(
                outlet = assignedOutlet,
                displayName = assignedOutletDisplayName ?: assignedOutlet.name,
                teammatesCount = outletTeammates.size,
                onClick = { showAssignedOutletSheet = true }
            )
        }

        // Menu Operasional sesuai Role
        when (userRole) {
            Role.OWNER -> {
                ProfileMenuGroup(title = "Manajemen bisnis") {
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_user,
                        title = "Tambah pengguna",
                        subtitle = "Buat akun Admin Gudang atau Staf Outlet",
                        valueText = "${ownerUiState.users.size} akun",
                        iconBgColor = SBColor.Primary_100,
                        iconTint = SBColor.Primary_550,
                        onClick = onNavigateToAddUser
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_store,
                        title = "Daftar outlet & staf",
                        subtitle = "Kelola lokasi, jam buka, dan penugasan",
                        valueText = "${ownerUiState.activeOutletsCount} aktif",
                        iconBgColor = SBColor.Primary_100,
                        iconTint = SBColor.Primary_550,
                        onClick = onNavigateToOutletList
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_box,
                        title = "Katalog barang",
                        subtitle = "Kelola bahan mentah dan produk siap jual",
                        valueText = "${ownerUiState.catalogItems.size} item",
                        iconBgColor = SBColor.Secondary_100,
                        iconTint = SBColor.Secondary_500,
                        onClick = onNavigateToCatalog
                    )
                    ProfileMenuDivider()
                    val reviewCount = ownerUiState.dashboardMetrics.reviewReportsCount
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_bar_chart,
                        title = "Laporan perlu ditinjau",
                        subtitle = "Verifikasi laporan harian dari outlet",
                        badgeText = if (reviewCount > 0) "$reviewCount baru" else null,
                        valueText = if (reviewCount == 0) "Aman" else null,
                        iconBgColor = if (reviewCount > 0) SBColor.Warning_100 else SBColor.Success_100,
                        iconTint = if (reviewCount > 0) SBColor.Warning_600 else SBColor.Success_600,
                        onClick = onNavigateToOwnerReviewReports
                    )
                }
            }

            Role.WAREHOUSE -> {
                val pendingReq = warehouseUiState.todayPendingAdditionalCount
                ProfileMenuGroup(title = "Operasional gudang") {
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_truck,
                        title = "Buat distribusi baru",
                        subtitle = "Kirim stok rutin pagi atau tambahan ke outlet",
                        iconBgColor = SBColor.Primary_100,
                        iconTint = SBColor.Primary_550,
                        onClick = onNavigateToCreateDistribution
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_bell,
                        title = "Request stok outlet",
                        subtitle = "Tinjau permintaan tambahan bahan dari outlet",
                        badgeText = if (pendingReq > 0) "$pendingReq menunggu" else null,
                        valueText = if (pendingReq == 0) "Kosong" else null,
                        iconBgColor = if (pendingReq > 0) SBColor.Warning_100 else SBColor.Secondary_100,
                        iconTint = if (pendingReq > 0) SBColor.Warning_600 else SBColor.Secondary_500,
                        onClick = onNavigateToWarehouseRequests
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_box,
                        title = "Katalog bahan & produk",
                        subtitle = "Daftar master bahan mentah dan harga jual",
                        valueText = "$catalogItemsCount item",
                        iconBgColor = SBColor.Secondary_100,
                        iconTint = SBColor.Secondary_500,
                        onClick = onNavigateToWarehouseCatalog
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_user,
                        title = "Tim Admin Gudang",
                        subtitle = "Daftar pegawai aktif di Gudang Pusat",
                        valueText = "${warehouseTeam.size} orang",
                        iconBgColor = SBColor.Success_100,
                        iconTint = SBColor.Success_600,
                        onClick = { showWarehouseTeamSheet = true }
                    )
                }
            }

            Role.OUTLET -> {
                val metrics = outletUiState.dashboardMetrics
                ProfileMenuGroup(title = "Operasional outlet") {
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_location_pin,
                        title = "Info & lokasi outlet",
                        subtitle = "Peta, jam operasional, status buka & rekan staf",
                        valueText = if (assignedOutlet?.isOpen == true) "Buka" else "Tutup",
                        iconBgColor = SBColor.Primary_100,
                        iconTint = SBColor.Primary_550,
                        onClick = {
                            if (assignedOutlet != null) {
                                showAssignedOutletSheet = true
                            } else {
                                Toast.makeText(context, "Belum ada outlet yang ditugaskan.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_truck,
                        title = "Konfirmasi penerimaan stok",
                        subtitle = "Cek kiriman bahan yang masuk dari Gudang",
                        badgeText = if (metrics.pendingConfirmCount > 0) "${metrics.pendingConfirmCount} perlu cek" else null,
                        valueText = if (metrics.pendingConfirmCount == 0) "Beres" else null,
                        iconBgColor = if (metrics.pendingConfirmCount > 0) SBColor.Warning_100 else SBColor.Success_100,
                        iconTint = if (metrics.pendingConfirmCount > 0) SBColor.Warning_600 else SBColor.Success_600,
                        onClick = onNavigateToOutletStockConfirm
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_box,
                        title = "Ajukan permintaan stok",
                        subtitle = "Minta tambahan bahan jika stok gerobak menipis",
                        valueText = if (metrics.pendingRequestCount > 0) "${metrics.pendingRequestCount} aktif" else null,
                        iconBgColor = SBColor.Secondary_100,
                        iconTint = SBColor.Secondary_500,
                        onClick = onNavigateToOutletStockRequest
                    )
                    ProfileMenuDivider()
                    ProfileMenuItem(
                        iconRes = R.drawable.ic_bar_chart,
                        title = "Laporan harian & riwayat",
                        subtitle = "Catat penjualan, pengeluaran & bahan rusak",
                        badgeText = if (!metrics.hasTodayReport) "Belum lapor" else null,
                        valueText = if (metrics.hasTodayReport) "Sudah lapor" else null,
                        iconBgColor = if (!metrics.hasTodayReport) SBColor.Primary_100 else SBColor.Success_100,
                        iconTint = if (!metrics.hasTodayReport) SBColor.Primary_550 else SBColor.Success_600,
                        onClick = onNavigateToOutletReport
                    )
                }
            }
        }

        // Menu Akun & Keamanan (Semua Role)
        ProfileMenuGroup(title = "Akun & keamanan") {
            ProfileMenuItem(
                iconRes = R.drawable.ic_user,
                title = "Edit profil",
                subtitle = "Ubah nama lengkap, nomor HP & foto profil",
                iconBgColor = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                onClick = {
                    onProfileEvent(
                        ProfileUiEvent.OpenEditProfileSheet(
                            userId = identity.userId,
                            currentName = identity.displayName,
                            currentPhone = identity.phone
                        )
                    )
                }
            )
            ProfileMenuDivider()
            ProfileMenuItem(
                iconRes = R.drawable.ic_info,
                title = "Informasi akun",
                subtitle = "Lihat kode login, email, nomor HP & status akun",
                iconBgColor = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                onClick = { showAccountInfoSheet = true }
            )
            ProfileMenuDivider()
            ProfileMenuItem(
                iconRes = R.drawable.ic_bell,
                title = "Notifikasi",
                subtitle = "Pemberitahuan distribusi, laporan & penugasan",
                badgeText = if (unreadNotificationCount > 0) "$unreadNotificationCount baru" else null,
                iconBgColor = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                onClick = onNavigateToNotifications
            )
            ProfileMenuDivider()
            ProfileMenuItem(
                iconRes = R.drawable.ic_lock,
                title = "Ubah kata sandi",
                subtitle = "Perbarui kata sandi masuk akun Anda",
                iconBgColor = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                onClick = { onProfileEvent(ProfileUiEvent.OpenChangePasswordSheet) }
            )
        }

        // Menu Aplikasi & Sesi (Semua Role)
        ProfileMenuGroup(title = "Aplikasi & sesi") {
            ProfileMenuItem(
                iconRes = R.drawable.ic_info,
                title = "Tentang & panduan peran",
                subtitle = "Ringkasan tugas ${identity.roleLabel} & info aplikasi",
                valueText = "v1.0",
                iconBgColor = SBColor.Grey_100,
                iconTint = SBColor.Grey_600,
                onClick = { showAboutAppSheet = true }
            )
            ProfileMenuDivider()
            ProfileMenuItem(
                iconRes = R.drawable.ic_logout,
                title = "Keluar dari akun",
                subtitle = "Akhiri sesi pada perangkat ini",
                iconBgColor = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                textColor = SBColor.Primary_550,
                chevronTint = SBColor.Primary_550,
                onClick = { showLogoutDialog = true }
            )
        }

        Text(
            text = "SudutBulat · v1.0",
            fontSize = 12.sp,
            color = SBColor.Grey_400,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )
    }

    val previewPhotoUrl = identity.photoUrl?.takeIf { it.isNotBlank() }
    if (showPhotoPreview && previewPhotoUrl != null) {
        SBPhotoPreviewDialog(
            photoUrl = previewPhotoUrl,
            contentDescription = "Foto profil ${identity.displayName}",
            title = identity.displayName,
            onDismiss = { showPhotoPreview = false }
        )
    }

    if (profileUiState.showPhotoOptionsSheet) {
        ProfilePhotoBottomSheet(
            hasExistingPhoto = hasProfilePhoto,
            onDismiss = { onProfileEvent(ProfileUiEvent.DismissPhotoOptionsSheet) },
            onPickFromGalleryClick = {
                onProfileEvent(ProfileUiEvent.DismissPhotoOptionsSheet)
                photoLauncher.launchGalleryPicker()
            },
            onTakePhotoClick = {
                onProfileEvent(ProfileUiEvent.DismissPhotoOptionsSheet)
                photoLauncher.launchCameraCapture()
            },
            onRemovePhotoClick = {
                onProfileEvent(ProfileUiEvent.RequestDeletePhoto)
            }
        )
    }

    if (profileUiState.showDeletePhotoConfirmDialog) {
        SBConfirmDialog(
            title = "Hapus foto profil?",
            description = "Foto profil Anda akan dihapus dan tampilan avatar akan kembali menggunakan inisial (${identity.initials}).",
            confirmText = "Hapus",
            iconRes = R.drawable.ic_trash,
            iconBgColor = SBColor.Error_100,
            iconTint = SBColor.Primary_550,
            onDismiss = { onProfileEvent(ProfileUiEvent.DismissDeletePhotoConfirm) },
            onConfirm = {
                onProfileEvent(ProfileUiEvent.ConfirmDeleteProfilePhoto(identity.userId))
            }
        )
    }

    if (showAccountInfoSheet) {
        AccountInfoBottomSheet(
            identity = identity,
            assignedOutletName = assignedOutletDisplayName,
            onCopied = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
            onEditProfile = {
                showAccountInfoSheet = false
                onProfileEvent(
                    ProfileUiEvent.OpenEditProfileSheet(
                        userId = identity.userId,
                        currentName = identity.displayName,
                        currentPhone = identity.phone
                    )
                )
            },
            onDismiss = { showAccountInfoSheet = false }
        )
    }

    if (profileUiState.editProfile.isSheetVisible) {
        EditProfileBottomSheet(
            state = profileUiState.editProfile,
            identity = identity,
            assignedOutletName = assignedOutletDisplayName,
            isPhotoUpdating = profileUiState.isPhotoUpdating,
            onNameChange = { onProfileEvent(ProfileUiEvent.EditProfileNameChanged(it)) },
            onPhoneChange = { onProfileEvent(ProfileUiEvent.EditProfilePhoneChanged(it)) },
            onChangePhotoClick = { onProfileEvent(ProfileUiEvent.OpenPhotoOptionsSheet) },
            onSubmit = { onProfileEvent(ProfileUiEvent.SubmitEditProfile) },
            onDismiss = { onProfileEvent(ProfileUiEvent.DismissEditProfileSheet) }
        )
    }

    if (showAssignedOutletSheet && assignedOutlet != null) {
        AssignedOutletInfoBottomSheet(
            outlet = assignedOutlet,
            teammates = outletTeammates,
            currentUserId = identity.userId,
            isToggleLoading = outletUiState.isActionLoading,
            onToggleOpen = { onOutletEvent(OutletUiEvent.ToggleAssignedOutletOpen) },
            onDismiss = { showAssignedOutletSheet = false }
        )
    }

    if (showWarehouseTeamSheet) {
        WarehouseTeamBottomSheet(
            members = warehouseTeam,
            currentUserId = identity.userId,
            onDismiss = { showWarehouseTeamSheet = false }
        )
    }

    if (showAboutAppSheet) {
        AboutAppBottomSheet(
            userRole = userRole,
            onDismiss = { showAboutAppSheet = false }
        )
    }

    if (showLogoutDialog) {
        SBConfirmDialog(
            title = "Keluar dari akun?",
            description = "Anda perlu masuk kembali untuk mengakses data operasional.",
            confirmText = "Keluar",
            iconRes = R.drawable.ic_logout,
            iconBgColor = SBColor.Primary_100,
            iconTint = SBColor.Primary_550,
            onDismiss = { showLogoutDialog = false },
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            }
        )
    }

    if (profileUiState.changePassword.isSheetVisible) {
        ChangePasswordBottomSheet(
            state = profileUiState.changePassword,
            onCurrentPasswordChange = { onProfileEvent(ProfileUiEvent.CurrentPasswordChanged(it)) },
            onNewPasswordChange = { onProfileEvent(ProfileUiEvent.NewPasswordChanged(it)) },
            onConfirmPasswordChange = { onProfileEvent(ProfileUiEvent.ConfirmPasswordChanged(it)) },
            onSubmit = { onProfileEvent(ProfileUiEvent.SubmitChangePassword) },
            onDismiss = { onProfileEvent(ProfileUiEvent.DismissChangePasswordSheet) }
        )
    }
}

private data class ProfileStatItem(
    val value: String,
    val label: String,
    val highlight: Boolean = false
)

@Composable
private fun ProfileHeroCard(
    identity: ProfileIdentityUi,
    userRole: Role,
    isPhotoUpdating: Boolean,
    stats: List<ProfileStatItem>,
    onAvatarClick: () -> Unit,
    onCameraClick: () -> Unit,
    onCopyLoginCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bannerColors = when (userRole) {
        Role.OWNER -> listOf(SBColor.Primary_100, SBColor.Secondary_100)
        Role.WAREHOUSE -> listOf(SBColor.Secondary_100, SBColor.Warning_100)
        Role.OUTLET -> listOf(SBColor.Primary_100, SBColor.Success_100)
    }
    val roleBadgeBg = when (userRole) {
        Role.OWNER -> SBColor.Primary_100
        Role.WAREHOUSE -> SBColor.Secondary_100
        Role.OUTLET -> SBColor.Success_100
    }
    val roleBadgeText = when (userRole) {
        Role.OWNER -> SBColor.Primary_550
        Role.WAREHOUSE -> SBColor.Secondary_500
        Role.OUTLET -> SBColor.Success_600
    }

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SBColor.Grey_100)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(Brush.horizontalGradient(bannerColors))
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp, start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            modifier = Modifier
                                .border(3.dp, Color.White, CircleShape)
                                .padding(2.dp)
                        ) {
                            SBAvatar(
                                initials = identity.initials,
                                photoUrl = identity.photoUrl,
                                size = 82.dp,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                isLoading = isPhotoUpdating,
                                contentDescription = "Foto profil ${identity.displayName}",
                                onClick = onAvatarClick
                            )
                        }

                        Surface(
                            onClick = onCameraClick,
                            modifier = Modifier
                                .size(30.dp)
                                .border(2.dp, Color.White, CircleShape),
                            shape = CircleShape,
                            color = SBColor.Primary_550
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_camera),
                                    contentDescription = "Ubah foto profil",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = identity.displayName,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = roleBadgeBg
                        ) {
                            Text(
                                text = identity.roleLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = roleBadgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (identity.userId.isNotBlank()) {
                            Surface(
                                onClick = onCopyLoginCode,
                                shape = RoundedCornerShape(99.dp),
                                color = SBColor.Grey_100
                            ) {
                                Text(
                                    text = "@${identity.userId}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SBColor.Grey_600,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (identity.email.isNotBlank()) {
                        Text(
                            text = identity.email,
                            fontSize = 13.sp,
                            color = SBColor.Grey_500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (stats.isNotEmpty()) {
                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    stats.forEachIndexed { index, stat ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(28.dp)
                                    .background(SBColor.Grey_100)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stat.value,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (stat.highlight) SBColor.Primary_550 else SBColor.Grey_700,
                                maxLines = 1
                            )
                            Text(
                                text = stat.label,
                                fontSize = 11.sp,
                                color = SBColor.Grey_500,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignedOutletSummaryCard(
    outlet: Outlet,
    displayName: String,
    teammatesCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SBColor.Primary_200)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = SBColor.Primary_100
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_store),
                        contentDescription = null,
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    SBStatusBadge(
                        text = if (outlet.isOpen) "Buka" else "Tutup",
                        containerColor = if (outlet.isOpen) SBColor.Success_100 else SBColor.Grey_100,
                        contentColor = if (outlet.isOpen) SBColor.Success_600 else SBColor.Grey_600
                    )
                }
                Text(
                    text = "${outlet.openTime.ifBlank { "08.00" }}–${outlet.closeTime.ifBlank { "21.00" }} WIB · $teammatesCount staf aktif",
                    fontSize = 12.sp,
                    color = SBColor.Grey_500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = "Lihat detail outlet",
                tint = SBColor.Grey_400,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ProfileMenuGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SBColor.Grey_500,
            modifier = Modifier.padding(start = 2.dp)
        )
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SBColor.Grey_100)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun ProfileMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 1.dp,
        color = SBColor.Grey_100
    )
}

@Composable
private fun ProfileMenuItem(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueText: String? = null,
    badgeText: String? = null,
    iconBgColor: Color = SBColor.Secondary_100,
    iconTint: Color = SBColor.Secondary_500,
    textColor: Color = SBColor.Grey_700,
    chevronTint: Color = SBColor.Grey_400
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(11.dp),
            color = iconBgColor
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = SBColor.Grey_500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = SBColor.Primary_100
            ) {
                Text(
                    text = badgeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        } else if (!valueText.isNullOrBlank()) {
            Text(
                text = valueText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = SBColor.Grey_500
            )
        }

        Icon(
            painter = painterResource(id = R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = chevronTint
        )
    }
}
