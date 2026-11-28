package com.sudutcorp.sudutbulat.feature.profile

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.SquareCropRect
import kotlin.math.max
import kotlin.math.min

/**
 * Full-screen interactive 1:1 avatar cropper (pan + pinch-to-zoom) built in pure Jetpack Compose.
 * Applies pan/zoom transforms inside [Modifier.graphicsLayer] to avoid recomposition overhead.
 */
@Composable
fun ProfilePhotoCropDialog(
    sourceBitmap: Bitmap,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirmCrop: (SquareCropRect) -> Unit
) {
    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    val density = LocalDensity.current

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(sourceBitmap) { mutableFloatStateOf(0f) }

    val horizontalMarginPx = with(density) { 48.dp.toPx() }
    val cropBoxSizePx = remember(viewportSize, horizontalMarginPx) {
        if (viewportSize.width == 0 || viewportSize.height == 0) {
            0f
        } else {
            (min(viewportSize.width, viewportSize.height).toFloat() - horizontalMarginPx).coerceAtLeast(1f)
        }
    }

    val srcW = sourceBitmap.width.coerceAtLeast(1)
    val srcH = sourceBitmap.height.coerceAtLeast(1)
    val minSide = min(srcW, srcH).toFloat()
    val baseScale = if (cropBoxSizePx > 0f) cropBoxSizePx / minSide else 1f
    val baseDisplayW = srcW * baseScale
    val baseDisplayH = srcH * baseScale

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isProcessing,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F1115))
                .systemBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sesuaikan foto profil",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Geser atau cubit untuk mengatur posisi 1:1",
                        fontSize = 12.sp,
                        color = Color(0xFFB6BCC8)
                    )
                }

                TextButton(
                    enabled = !isProcessing && (zoom != 1f || offsetX != 0f || offsetY != 0f),
                    onClick = {
                        zoom = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }
                ) {
                    Text(
                        text = "Reset",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (zoom != 1f || offsetX != 0f || offsetY != 0f) SBColor.Primary_300 else Color(0xFF6B7280)
                    )
                }
            }

            // Interactive crop stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(sourceBitmap, cropBoxSizePx, isProcessing) {
                        if (cropBoxSizePx <= 0f || isProcessing) return@pointerInput
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, ProfileImageProcessor.MAX_CROP_ZOOM)
                            val zoomRatio = if (zoom > 0f) newZoom / zoom else 1f

                            val maxX = max(0f, (baseDisplayW * newZoom - cropBoxSizePx) / 2f)
                            val maxY = max(0f, (baseDisplayH * newZoom - cropBoxSizePx) / 2f)

                            zoom = newZoom
                            offsetX = (offsetX * zoomRatio + pan.x).coerceIn(-maxX, maxX)
                            offsetY = (offsetY * zoomRatio + pan.y).coerceIn(-maxY, maxY)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (cropBoxSizePx > 0f) {
                    val baseWidthDp = with(density) { baseDisplayW.toDp() }
                    val baseHeightDp = with(density) { baseDisplayH.toDp() }

                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Pratinjau foto profil",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .requiredSize(width = baseWidthDp, height = baseHeightDp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )

                    // Circular cutout scrim + 1:1 guide frame
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    ) {
                        val boxLeft = (size.width - cropBoxSizePx) / 2f
                        val boxTop = (size.height - cropBoxSizePx) / 2f
                        val cropRect = Rect(
                            offset = Offset(boxLeft, boxTop),
                            size = Size(cropBoxSizePx, cropBoxSizePx)
                        )
                        val center = cropRect.center
                        val radius = cropBoxSizePx / 2f

                        // Dimmed backdrop
                        drawRect(color = Color.Black.copy(alpha = 0.65f))

                        // Clear circular avatar window
                        drawCircle(
                            color = Color.Transparent,
                            radius = radius,
                            center = center,
                            blendMode = BlendMode.Clear
                        )

                        // Subtle 1:1 square outer guide & 3x3 rule-of-thirds lines
                        drawRect(
                            color = Color.White.copy(alpha = 0.35f),
                            topLeft = cropRect.topLeft,
                            size = cropRect.size,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        val third = cropBoxSizePx / 3f
                        val gridColor = Color.White.copy(alpha = 0.2f)
                        val gridStroke = 0.75.dp.toPx()
                        for (i in 1..2) {
                            drawLine(
                                color = gridColor,
                                start = Offset(boxLeft + third * i, boxTop),
                                end = Offset(boxLeft + third * i, boxTop + cropBoxSizePx),
                                strokeWidth = gridStroke
                            )
                            drawLine(
                                color = gridColor,
                                start = Offset(boxLeft, boxTop + third * i),
                                end = Offset(boxLeft + cropBoxSizePx, boxTop + third * i),
                                strokeWidth = gridStroke
                            )
                        }

                        // Crisp circular avatar border
                        drawCircle(
                            color = Color.White,
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }

            // Bottom action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF171A21))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = "Batal",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                Button(
                    onClick = {
                        val rect = ProfileImageProcessor.calculateSquareCropRect(
                            srcWidth = srcW,
                            srcHeight = srcH,
                            zoom = zoom,
                            offsetX = offsetX,
                            offsetY = offsetY,
                            cropBoxSizePx = cropBoxSizePx
                        )
                        onConfirmCrop(rect)
                    },
                    enabled = !isProcessing && cropBoxSizePx > 0f,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Primary_550,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "Gunakan foto",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
