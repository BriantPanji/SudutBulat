package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor

/**
 * Displays a 1:1 distribution receipt photo loaded via Coil [AsyncImage]
 * with automatic target-size downsampling, disk/memory caching, and tap-to-zoom preview.
 */
@Composable
fun SBDistributionReceiptPhotoCard(
    photoUrl: String,
    modifier: Modifier = Modifier,
    title: String = "Foto bukti penerimaan"
) {
    val cleanUrl = photoUrl.trim()
    val model = remember(cleanUrl) { ProfileImageProcessor.toCoilModel(cleanUrl) } ?: return

    var isPreviewOpen by rememberSaveable(cleanUrl) { mutableStateOf(false) }
    var imageState by remember(model) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Loading(null))
    }
    val isLoaded = imageState is AsyncImagePainter.State.Success

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )
            if (isLoaded) {
                Text(
                    text = "Ketuk untuk perbesar",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SBColor.Primary_550
                )
            }
        }

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = SBColor.Grey_100.copy(alpha = 0.5f)),
            border = BorderStroke(1.dp, SBColor.Grey_200)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (isLoaded) {
                            Modifier.clickable { isPreviewOpen = true }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = model,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onState = { imageState = it },
                    modifier = Modifier.fillMaxSize()
                )

                when (imageState) {
                    is AsyncImagePainter.State.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = SBColor.Primary_550
                        )
                    }
                    is AsyncImagePainter.State.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_gallery),
                                contentDescription = null,
                                tint = SBColor.Grey_400,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Gagal memuat foto bukti",
                                fontSize = 12.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    if (isPreviewOpen && isLoaded) {
        SBPhotoPreviewDialog(
            photoUrl = cleanUrl,
            contentDescription = title,
            onDismiss = { isPreviewOpen = false }
        )
    }
}
