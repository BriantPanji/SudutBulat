package com.sudutcorp.sudutbulat.feature.outlet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBAvatar
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.data.model.Role as UserRole
import com.sudutcorp.sudutbulat.feature.owner.OutletPerformanceUi
import com.sudutcorp.sudutbulat.feature.owner.StaffItemUi

@Composable
fun OutletPhotoThumbnail(
    photoUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    isLoading: Boolean = false,
    showCameraBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val cleanUrl = photoUrl?.trim()?.takeIf { it.isNotBlank() }
    val cachedBitmap = ProfileImageProcessor.getCachedBitmap(cleanUrl)
    val loadState by produceState<Pair<Boolean, ImageBitmap?>>(
        initialValue = (cleanUrl != null && cachedBitmap == null) to cachedBitmap,
        key1 = cleanUrl
    ) {
        if (cleanUrl == null) {
            value = false to null
        } else {
            val existing = ProfileImageProcessor.getCachedBitmap(cleanUrl)
            if (existing != null) {
                value = false to existing
            } else {
                value = true to null
                value = false to ProfileImageProcessor.decodePhotoUrl(cleanUrl)
            }
        }
    }
    val (isDecoding, bitmap) = loadState
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier.size(size)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(
                    if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
                ),
            shape = shape,
            color = if (bitmap != null) SBColor.Grey_100 else SBColor.Primary_100
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap,
                            contentDescription = contentDescription,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    isDecoding -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size((size * 0.42f).coerceIn(16.dp, 24.dp)),
                            strokeWidth = 2.dp,
                            color = SBColor.Primary_550
                        )
                    }
                    else -> {
                        Icon(
                            painter = painterResource(R.drawable.ic_store),
                            contentDescription = contentDescription,
                            modifier = Modifier.size((size * 0.5f).coerceIn(18.dp, 28.dp)),
                            tint = SBColor.Primary_550
                        )
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size((size * 0.4f).coerceIn(16.dp, 24.dp)),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (showCameraBadge && !isLoading) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp),
                shape = CircleShape,
                color = SBColor.Primary_550,
                border = BorderStroke(1.5.dp, Color.White)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_camera),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun OutletGridCard(
    outlet: OutletPerformanceUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanUrl = outlet.photoUrl?.trim()?.takeIf { it.isNotBlank() }
    val cachedBitmap = ProfileImageProcessor.getCachedBitmap(cleanUrl)
    val loadState by produceState<Pair<Boolean, ImageBitmap?>>(
        initialValue = (cleanUrl != null && cachedBitmap == null) to cachedBitmap,
        key1 = cleanUrl
    ) {
        if (cleanUrl == null) {
            value = false to null
        } else {
            val existing = ProfileImageProcessor.getCachedBitmap(cleanUrl)
            if (existing != null) {
                value = false to existing
            } else {
                value = true to null
                value = false to ProfileImageProcessor.decodePhotoUrl(cleanUrl)
            }
        }
    }
    val (isLoadingPhoto, bitmap) = loadState
    val cardShape = RoundedCornerShape(16.dp)
    val badgeText = when {
        !outlet.isActive -> "Nonaktif"
        outlet.isOpen -> "Buka"
        else -> "Tutup"
    }
    val badgeBg = when {
        !outlet.isActive -> SBColor.Error_100.copy(alpha = 0.94f)
        outlet.isOpen -> SBColor.Success_100.copy(alpha = 0.94f)
        else -> Color.White.copy(alpha = 0.92f)
    }
    val badgeFg = when {
        !outlet.isActive -> SBColor.Primary_550
        outlet.isOpen -> SBColor.Success_600
        else -> SBColor.Grey_600
    }
    val badgeBorder = when {
        !outlet.isActive -> SBColor.Primary_200
        outlet.isOpen -> SBColor.Success_300
        else -> SBColor.Grey_200
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = cardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (outlet.isActive) Color.White else SBColor.Grey_100.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, if (outlet.isActive) SBColor.Grey_100 else SBColor.Grey_200)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(if (bitmap != null) SBColor.Grey_100 else SBColor.Primary_100),
                contentAlignment = Alignment.Center
            ) {
                when {
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap,
                            contentDescription = outlet.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    isLoadingPhoto -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = SBColor.Primary_550
                        )
                    }
                    else -> {
                        Icon(
                            painter = painterResource(R.drawable.ic_store),
                            contentDescription = outlet.displayName,
                            modifier = Modifier.size(40.dp),
                            tint = SBColor.Tertiary_400
                        )
                    }
                }

                if (!outlet.isActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg,
                    border = BorderStroke(0.5.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = outlet.displayName,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (outlet.isActive) SBColor.Grey_700 else SBColor.Grey_500,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = outlet.address.ifBlank { "Alamat belum diatur" },
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = SBColor.Grey_500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${outlet.activeStaffCount} staf • ${outlet.openTime}–${outlet.closeTime}",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SBColor.Grey_600,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutletPhotoOptionsBottomSheet(
    hasExistingPhoto: Boolean,
    onDismiss: () -> Unit,
    onPickFromGalleryClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onViewPhotoClick: (() -> Unit)? = null,
    onRemovePhotoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (hasExistingPhoto) "Ubah foto profil outlet" else "Tambah foto profil outlet",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                Text(
                    text = "Pilih sumber foto yang akan ditampilkan untuk outlet ini.",
                    fontSize = 13.sp,
                    color = SBColor.Grey_500
                )
            }

            if (hasExistingPhoto && onViewPhotoClick != null) {
                OutletPhotoOptionRow(
                    iconRes = R.drawable.ic_eye,
                    title = "Lihat foto penuh",
                    subtitle = "Perbesar foto profil outlet saat ini",
                    iconBgColor = SBColor.Grey_100,
                    iconTint = SBColor.Grey_700,
                    titleColor = SBColor.Grey_700,
                    onClick = onViewPhotoClick
                )
            }

            OutletPhotoOptionRow(
                iconRes = R.drawable.ic_gallery,
                title = "Pilih dari galeri",
                subtitle = "Gunakan foto yang tersimpan di perangkat",
                iconBgColor = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                titleColor = SBColor.Grey_700,
                onClick = onPickFromGalleryClick
            )

            OutletPhotoOptionRow(
                iconRes = R.drawable.ic_camera,
                title = "Ambil foto",
                subtitle = "Buka kamera dan tangkap foto outlet baru",
                iconBgColor = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                titleColor = SBColor.Grey_700,
                onClick = onTakePhotoClick
            )

            if (hasExistingPhoto) {
                OutletPhotoOptionRow(
                    iconRes = R.drawable.ic_trash,
                    title = "Hapus foto outlet",
                    subtitle = "Kembali menggunakan ikon outlet default",
                    iconBgColor = SBColor.Error_100,
                    iconTint = SBColor.Primary_550,
                    titleColor = SBColor.Primary_550,
                    borderColor = SBColor.Primary_200,
                    onClick = onRemovePhotoClick
                )
            }
        }
    }
}

@Composable
private fun OutletPhotoOptionRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    iconBgColor: Color,
    iconTint: Color,
    titleColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = SBColor.Grey_100
) {
    val shape = RoundedCornerShape(14.dp)
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = iconBgColor
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = SBColor.Grey_500
                )
            }
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = SBColor.Grey_400,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun StaffDirectoryRow(
    staff: StaffItemUi,
    onClick: () -> Unit
) {
    val subtitle = when (staff.role) {
        UserRole.OUTLET -> staff.outletName ?: "Belum ditugaskan ke outlet"
        UserRole.WAREHOUSE -> "Gudang Pusat"
        UserRole.OWNER -> "Pemilik Bisnis"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SBAvatar(
            initials = staff.initials,
            photoUrl = staff.photoUrl,
            size = 40.dp,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = staff.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_700)
            Text(text = "${staff.role.displayName} • $subtitle", fontSize = 12.sp, color = SBColor.Grey_500)
        }

        SBStatusBadge(
            text = if (staff.isActive) "Aktif" else "Nonaktif",
            containerColor = if (staff.isActive) SBColor.Success_100 else SBColor.Grey_100,
            contentColor = if (staff.isActive) SBColor.Success_600 else SBColor.Grey_600
        )

        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = SBColor.Grey_400
        )
    }
}

@Composable
internal fun OutletSummaryCard(
    name: String,
    address: String,
    revenue: String,
    sold: String,
    progress: Float,
    targetText: String,
    isOpen: Boolean,
    photoUrl: String? = null,
    onClick: () -> Unit = {}
) {
    OutlinedCard(
        onClick = onClick,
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutletPhotoThumbnail(
                        photoUrl = photoUrl,
                        contentDescription = name,
                        size = 40.dp,
                        cornerRadius = 10.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = address,
                            fontSize = 12.sp,
                            color = SBColor.Grey_500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SBStatusBadge(
                    text = if (isOpen) "Buka" else "Tutup",
                    containerColor = if (isOpen) SBColor.Success_100 else SBColor.Grey_100,
                    contentColor = if (isOpen) SBColor.Success_600 else SBColor.Grey_600
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(revenue, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = SBColor.Grey_700)
                Text(sold, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = SBColor.Grey_500)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape),
                    color = SBColor.Primary,
                    trackColor = SBColor.Grey_100,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                Text(targetText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_600)
            }
        }
    }
}
