package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBPhotoPreviewDialog
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.ProductSaleType
import com.sudutcorp.sudutbulat.feature.owner.CatalogItemUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogDetailBottomSheet(
    item: CatalogItemUi,
    onDismiss: () -> Unit,
    onEditClick: () -> Unit,
    onToggleActiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanUrl = item.photoUrl?.trim()?.takeIf { it.isNotBlank() }
    var isPhotoPreviewOpen by rememberSaveable(cleanUrl) { mutableStateOf(false) }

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

    val fallbackBg = if (item.category.equals("Tahu", ignoreCase = true)) {
        SBColor.Secondary_100
    } else {
        SBColor.Primary_100
    }
    val toggleLabel = when {
        item.isProduct && item.isActive -> "Hentikan jual"
        item.isProduct -> "Aktifkan jual"
        item.isActive -> "Hentikan pakai"
        else -> "Aktifkan pakai"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (item.isProduct) "Detail produk jual" else "Detail material",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    SBStatusBadge(
                        text = if (item.isProduct) {
                            if (item.isActive) "Dijual" else "Tidak dijual"
                        } else {
                            if (item.isActive) "Aktif" else "Nonaktif"
                        },
                        containerColor = if (item.isActive) SBColor.Success_100 else SBColor.Grey_100,
                        contentColor = if (item.isActive) SBColor.Success_600 else SBColor.Grey_600
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = "Tutup detail",
                        tint = SBColor.Grey_500,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val mediaShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .aspectRatio(1.35f)
                        .clip(mediaShape)
                        .background(if (bitmap != null) SBColor.Grey_100 else fallbackBg)
                        .then(
                            if (bitmap != null) {
                                Modifier.clickable(role = Role.Button) { isPhotoPreviewOpen = true }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        isLoadingPhoto -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = SBColor.Primary_550
                            )
                        }
                        else -> {
                            Icon(
                                painter = painterResource(if (item.isProduct) R.drawable.ic_store else R.drawable.ic_box),
                                contentDescription = item.name,
                                tint = SBColor.Tertiary_400,
                                modifier = Modifier.size(52.dp)
                            )
                        }
                    }

                    if (bitmap != null) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = "Ketuk untuk perbesar",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.name,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = formatRupiah(item.priceOrCost),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (item.isProduct) SBColor.Primary_550 else SBColor.Grey_700
                        )
                        Text(
                            text = if (item.isProduct) "/ ${item.unitLabel}" else "modal / ${item.unitLabel}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Grey_500,
                            modifier = Modifier.padding(bottom = 2.dp)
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
                        SBKeyValueRow(
                            label = "Tipe barang",
                            value = if (item.isProduct) "Produk Jual" else "Material"
                        )
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

                        if (item.isProduct) {
                            SBKeyValueRow(
                                label = "Tipe penjualan",
                                value = item.saleType.label
                            )
                            if (item.saleType == ProductSaleType.BUNGKUS) {
                                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                                SBKeyValueRow(
                                    label = "Isi per bungkus",
                                    value = "${item.pcsPerPack} pcs"
                                )
                            }
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            SBKeyValueRow(
                                label = "Harga jual",
                                value = "${formatRupiah(item.priceOrCost)} / ${item.unitLabel}"
                            )
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            SBKeyValueRow(
                                label = "Status",
                                value = if (item.isActive) "Dijual" else "Tidak dijual",
                                valueColor = if (item.isActive) SBColor.Success_600 else SBColor.Grey_600
                            )
                        } else {
                            SBKeyValueRow(
                                label = "Kategori",
                                value = item.category
                            )
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            SBKeyValueRow(
                                label = "Satuan",
                                value = item.unitLabel
                            )
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            SBKeyValueRow(
                                label = "Harga modal",
                                value = "${formatRupiah(item.priceOrCost)} / ${item.unitLabel}"
                            )
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            SBKeyValueRow(
                                label = "Status",
                                value = if (item.isActive) "Aktif dipakai" else "Nonaktif",
                                valueColor = if (item.isActive) SBColor.Success_600 else SBColor.Grey_600
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                color = Color.White
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleActiveClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (item.isActive) SBColor.Primary_200 else SBColor.Success_300
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (item.isActive) {
                                    SBColor.Primary_100.copy(alpha = 0.3f)
                                } else {
                                    SBColor.Success_100.copy(alpha = 0.5f)
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = toggleLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (item.isActive) SBColor.Primary_550 else SBColor.Success_600,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Button(
                            onClick = onEditClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SBColor.Primary_550,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (item.isProduct) "Edit produk" else "Edit material",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (isPhotoPreviewOpen && cleanUrl != null && bitmap != null) {
        SBPhotoPreviewDialog(
            photoUrl = cleanUrl,
            contentDescription = item.name,
            onDismiss = { isPhotoPreviewOpen = false },
            bitmap = bitmap
        )
    }
}
