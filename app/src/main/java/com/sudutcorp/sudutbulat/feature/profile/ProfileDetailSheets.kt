package com.sudutcorp.sudutbulat.feature.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBAvatar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBOutletMapPreview
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.core.util.formatCoordinate
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.core.util.orDefaultMedan
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User

internal fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountInfoBottomSheet(
    identity: ProfileIdentityUi,
    assignedOutletName: String?,
    onCopied: (String) -> Unit,
    onEditProfile: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Informasi akun",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                SBStatusBadge(
                    text = if (identity.isActive) "Aktif" else "Nonaktif",
                    containerColor = if (identity.isActive) SBColor.Success_100 else SBColor.Grey_100,
                    contentColor = if (identity.isActive) SBColor.Success_600 else SBColor.Grey_600
                )
            }

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SBKeyValueRow("Nama lengkap", identity.displayName, labelColor = SBColor.Grey_500)
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                    CopyableInfoRow(
                        label = "Kode login",
                        value = identity.userId.ifBlank { "-" },
                        canCopy = identity.userId.isNotBlank(),
                        onCopyClick = {
                            copyTextToClipboard(context, "Kode login", identity.userId)
                            onCopied("Kode login \"${identity.userId}\" disalin.")
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                    CopyableInfoRow(
                        label = "Email",
                        value = identity.email.ifBlank { "-" },
                        canCopy = identity.email.isNotBlank(),
                        onCopyClick = {
                            copyTextToClipboard(context, "Email", identity.email)
                            onCopied("Email \"${identity.email}\" disalin.")
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                    val phoneValue = identity.phone.orEmpty()
                    CopyableInfoRow(
                        label = "Nomor HP",
                        value = phoneValue.ifBlank { "-" },
                        canCopy = phoneValue.isNotBlank(),
                        onCopyClick = {
                            copyTextToClipboard(context, "Nomor HP", phoneValue)
                            onCopied("Nomor HP \"$phoneValue\" disalin.")
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                    SBKeyValueRow("Peran", identity.roleLabel, labelColor = SBColor.Grey_500)

                    if (!assignedOutletName.isNullOrBlank()) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                        SBKeyValueRow("Outlet penugasan", assignedOutletName, labelColor = SBColor.Grey_500)
                    }
                }
            }

            SBInlineAlert(
                message = "Kode login, email, peran, dan penugasan dikelola oleh Owner. Anda dapat mengubah nama lengkap, nomor HP, dan foto profil."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Grey_100,
                        contentColor = SBColor.Grey_700
                    )
                ) {
                    Text("Tutup", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                ) {
                    Text("Edit profil", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CopyableInfoRow(
    label: String,
    value: String,
    canCopy: Boolean,
    onCopyClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = SBColor.Grey_500
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = SBColor.Grey_700
            )
            if (canCopy) {
                TextButton(
                    onClick = onCopyClick,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text(
                        text = "Salin",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignedOutletInfoBottomSheet(
    outlet: Outlet,
    teammates: List<User>,
    currentUserId: String,
    isToggleLoading: Boolean,
    onToggleOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val displayName = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
        outlet.name
    } else {
        "Outlet ${outlet.name}"
    }
    val coord = outlet.coordinate.orDefaultMedan()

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = outlet.address.ifBlank { "Alamat belum diatur" },
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
                SBStatusBadge(
                    text = if (outlet.isOpen) "Buka" else "Tutup",
                    containerColor = if (outlet.isOpen) SBColor.Success_100 else SBColor.Grey_100,
                    contentColor = if (outlet.isOpen) SBColor.Success_600 else SBColor.Grey_600
                )
            }

            // Status Buka/Tutup Outlet
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Status operasional gerobak",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = if (outlet.isOpen) {
                                "Outlet sedang buka dan melayani pelanggan."
                            } else {
                                "Outlet sedang tutup sementara."
                            },
                            fontSize = 12.sp,
                            color = SBColor.Grey_500
                        )
                    }
                    Switch(
                        checked = outlet.isOpen,
                        enabled = !isToggleLoading,
                        onCheckedChange = { onToggleOpen() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SBColor.Success_500
                        )
                    )
                }
            }

            // Preview Peta Lokasi
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lokasi outlet",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = formatCoordinate(coord.latitude, coord.longitude),
                        fontSize = 11.sp,
                        color = SBColor.Grey_500
                    )
                }
                SBOutletMapPreview(
                    latitude = coord.latitude,
                    longitude = coord.longitude,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                )
            }

            // Ringkasan Operasional Outlet
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SBKeyValueRow(
                        label = "Jam operasional",
                        value = "${outlet.openTime.ifBlank { "08.00" }} – ${outlet.closeTime.ifBlank { "21.00" }} WIB",
                        labelColor = SBColor.Grey_500
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    SBKeyValueRow(
                        label = "Target harian",
                        value = formatRupiah(outlet.dailyTarget),
                        labelColor = SBColor.Grey_500
                    )
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    SBKeyValueRow(
                        label = "Preset distribusi pagi",
                        value = if (outlet.routinePreset.isEmpty()) "Belum diatur" else "${outlet.routinePreset.size} jenis bahan",
                        labelColor = SBColor.Grey_500
                    )
                }
            }

            // Rekan Staf di Outlet yang Sama
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tim staf outlet (${teammates.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                if (teammates.isEmpty()) {
                    Text(
                        text = "Belum ada data staf terdaftar pada outlet ini.",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                } else {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, SBColor.Grey_100)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            teammates.forEachIndexed { idx, member ->
                                if (idx > 0) HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                                TeamMemberRow(
                                    user = member,
                                    isCurrentUser = member.id == currentUserId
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
internal fun WarehouseTeamBottomSheet(
    members: List<User>,
    currentUserId: String,
    onDismiss: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Tim Admin Gudang",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = "Gudang Pusat SudutBulat · ${members.size} pegawai aktif",
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }

            if (members.isEmpty()) {
                SBInlineAlert(message = "Belum ada data pegawai gudang aktif.")
            } else {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        members.forEachIndexed { idx, member ->
                            if (idx > 0) HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            TeamMemberRow(
                                user = member,
                                isCurrentUser = member.id == currentUserId
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamMemberRow(
    user: User,
    isCurrentUser: Boolean
) {
    val cleanName = user.name.replace(Regex("\\s*\\(.*?\\)"), "").trim().ifBlank { user.name }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SBAvatar(
            initials = buildInitials(cleanName),
            photoUrl = user.photoUrl,
            size = 38.dp,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            contentDescription = cleanName
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cleanName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                if (isCurrentUser) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = SBColor.Primary_100
                    ) {
                        Text(
                            text = "Anda",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "@${user.id} · ${user.email}",
                fontSize = 11.sp,
                color = SBColor.Grey_500
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AboutAppBottomSheet(
    userRole: Role,
    onDismiss: () -> Unit
) {
    val roleSummary = when (userRole) {
        Role.OWNER -> listOf(
            "Pantau omzet harian (Cash & QRIS), produk terjual, pengeluaran, dan bahan rusak seluruh outlet.",
            "Kelola data outlet, lokasi peta, preset distribusi pagi, serta akun Admin Gudang & Staf Outlet.",
            "Tinjau dan setujui/tolak laporan harian dari setiap outlet."
        )
        Role.WAREHOUSE -> listOf(
            "Kirim distribusi rutin pagi hari ke seluruh outlet aktif sesuai preset bahan.",
            "Tinjau, setujui, atau tolak permintaan tambahan stok dari Staf Outlet.",
            "Kelola katalog master bahan mentah (Material) dan produk jual (Product)."
        )
        Role.OUTLET -> listOf(
            "Konfirmasi penerimaan pengiriman stok dari Gudang beserta catatan & foto bukti bila perlu.",
            "Ajukan permintaan tambahan stok ke Gudang saat persediaan di gerobak menipis.",
            "Kirim Laporan Harian (closing) berisi penjualan produk, pengeluaran outlet, dan bahan rusak."
        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SudutBulat",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "Manajemen Operasional UMKM Tahu Bulat · v1.0",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
            }

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Panduan tugas — ${userRole.displayName}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    roleSummary.forEach { bullet ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp),
                                shape = CircleShape,
                                color = SBColor.Primary_550
                            ) {}
                            Text(
                                text = bullet,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = SBColor.Grey_600
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
            ) {
                Text("Mengerti", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
