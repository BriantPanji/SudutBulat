package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.feature.owner.CatalogItemUi

@Composable
internal fun CatalogItemCard(
    item: CatalogItemUi,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onToggleActiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cleanUrl = item.photoUrl?.trim()?.takeIf { it.isNotBlank() }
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
    val cardShape = RoundedCornerShape(16.dp)

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(role = Role.Button, onClick = onCardClick),
        shape = cardShape,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (item.isActive) Color.White else SBColor.Grey_100.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, if (item.isActive) SBColor.Grey_100 else SBColor.Grey_200)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(if (bitmap != null) SBColor.Grey_100 else fallbackBg),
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
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = SBColor.Primary_550
                        )
                    }
                    else -> {
                        Icon(
                            painter = painterResource(if (item.isProduct) R.drawable.ic_store else R.drawable.ic_box),
                            contentDescription = item.name,
                            modifier = Modifier.size(40.dp),
                            tint = SBColor.Tertiary_400
                        )
                    }
                }

                if (!item.isActive) {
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
                    color = if (item.isWarning) {
                        Color.White.copy(alpha = 0.92f)
                    } else {
                        SBColor.Success_100.copy(alpha = 0.94f)
                    },
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (item.isWarning) SBColor.Grey_200 else SBColor.Success_300
                    )
                ) {
                    Text(
                        text = item.statusBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isWarning) SBColor.Grey_600 else SBColor.Success_600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = { menuExpanded = true }),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.92f),
                        border = BorderStroke(0.5.dp, SBColor.Grey_200)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "⋮",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_700
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Color.White),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = Color.White
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (item.isProduct) "Edit produk" else "Edit material",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SBColor.Grey_700
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEditClick()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                val toggleLabel = when {
                                    item.isProduct && item.isActive -> "Hentikan jual"
                                    item.isProduct -> "Aktifkan jual"
                                    item.isActive -> "Hentikan pakai"
                                    else -> "Aktifkan pakai"
                                }
                                Text(
                                    text = toggleLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (item.isActive) SBColor.Primary_550 else SBColor.Success_600
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleActiveClick()
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isActive) SBColor.Grey_700 else SBColor.Grey_500,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = formatRupiah(item.priceOrCost),
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (item.isActive) {
                        if (item.isProduct) SBColor.Primary_550 else SBColor.Grey_700
                    } else {
                        SBColor.Grey_500
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (item.isProduct) "per ${item.unitLabel}" else "Modal / ${item.unitLabel}",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = SBColor.Grey_500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
