package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBInlineAlert
import com.sudutcorp.sudutbulat.core.components.SBLabeledTextField
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.ThousandSeparatorVisualTransformation
import com.sudutcorp.sudutbulat.data.model.MaterialCategory
import com.sudutcorp.sudutbulat.data.model.ProductSaleType
import com.sudutcorp.sudutbulat.data.model.UnitType
import com.sudutcorp.sudutbulat.feature.owner.AddCatalogItemFormState
import com.sudutcorp.sudutbulat.feature.profile.rememberProfilePhotoLauncher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogFormBottomSheet(
    form: AddCatalogItemFormState,
    materialCategories: List<MaterialCategory>,
    onEvent: (CatalogUiEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val thousandTransformation = remember { ThousandSeparatorVisualTransformation() }
    val isEditing = !form.editingItemId.isNullOrBlank()
    val isPackProduct = form.isProduct && form.saleType == ProductSaleType.BUNGKUS

    val photoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { jpegBytes -> onEvent(CatalogUiEvent.PhotoSelected(jpegBytes)) },
        onError = { message -> onEvent(CatalogUiEvent.PhotoError(message)) },
        targetSizePx = ProfileImageProcessor.TARGET_CATALOG_PX,
        enableCrop = true
    )

    val activeExistingUrl = if (form.removeExistingPhoto) null else form.existingPhotoUrl?.trim()?.takeIf { it.isNotBlank() }
    val photoModel = remember(form.pendingPhotoBytes, activeExistingUrl) {
        form.pendingPhotoBytes ?: ProfileImageProcessor.toCoilModel(activeExistingUrl)
    }
    val hasPhoto = photoModel != null

    ModalBottomSheet(
        onDismissRequest = { if (!form.isSaving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = when {
                            isEditing && form.isProduct -> "Edit produk jual"
                            isEditing -> "Edit material"
                            else -> "Tambah barang katalog"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = if (form.isProduct) {
                            "Atur foto, nama, harga jual, dan kemasan produk."
                        } else {
                            "Atur foto, nama, harga modal, kategori, dan satuan material."
                        },
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }

                IconButton(
                    onClick = { if (!form.isSaving) onDismiss() },
                    enabled = !form.isSaving
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = "Tutup form",
                        tint = SBColor.Grey_500,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!isEditing) {
                    SBSegmentedTabs(
                        options = listOf(false, true),
                        selected = form.isProduct,
                        labelOf = { if (it) "Produk Jual" else "Material" },
                        onSelected = { onEvent(CatalogUiEvent.TypeChanged(it)) }
                    )
                }

                CatalogPhotoPickerSection(
                    isProduct = form.isProduct,
                    photoModel = photoModel,
                    hasPhoto = hasPhoto,
                    enabled = !form.isSaving,
                    onPickGalleryClick = {
                        focusManager.clearFocus()
                        photoLauncher.launchGalleryPicker()
                    },
                    onTakePhotoClick = {
                        focusManager.clearFocus()
                        photoLauncher.launchCameraCapture()
                    },
                    onRemovePhotoClick = {
                        focusManager.clearFocus()
                        onEvent(CatalogUiEvent.PhotoRemoved)
                    }
                )

                SBLabeledTextField(
                    label = if (form.isProduct) "Nama produk" else "Nama material",
                    value = form.name,
                    placeholder = if (form.isProduct) "Tahu Bulat Keju (Bungkus 5 pcs)" else "Tahu Bulat Original",
                    leadingIconRes = if (form.isProduct) R.drawable.ic_store else R.drawable.ic_box,
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(FocusDirection.Next) },
                    onValueChange = { onEvent(CatalogUiEvent.NameChanged(it)) }
                )

                SBLabeledTextField(
                    label = when {
                        isPackProduct -> "Harga jual per bungkus"
                        form.isProduct -> "Harga jual per satuan"
                        else -> "Harga modal per satuan"
                    },
                    value = form.priceOrCostInput,
                    placeholder = if (form.isProduct) "5.000" else "500",
                    leadingIconRes = R.drawable.ic_wallet,
                    prefixText = "Rp",
                    keyboardType = KeyboardType.Number,
                    imeAction = if (isPackProduct || !form.isProduct) ImeAction.Next else ImeAction.Done,
                    visualTransformation = thousandTransformation,
                    onImeAction = {
                        if (isPackProduct || !form.isProduct) {
                            focusManager.moveFocus(FocusDirection.Next)
                        } else {
                            focusManager.clearFocus()
                        }
                    },
                    onValueChange = { onEvent(CatalogUiEvent.PriceChanged(it)) }
                )

                if (form.isProduct) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Tipe penjualan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_700
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProductSaleType.entries.forEach { saleType ->
                                FilterChip(
                                    selected = form.saleType == saleType,
                                    onClick = { onEvent(CatalogUiEvent.SaleTypeChanged(saleType)) },
                                    label = {
                                        Text(
                                            text = saleType.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SBColor.Grey_700,
                                        selectedLabelColor = Color.White,
                                        containerColor = SBColor.Grey_100,
                                        labelColor = SBColor.Grey_600
                                    ),
                                    border = null
                                )
                            }
                        }
                    }

                    if (isPackProduct) {
                        SBLabeledTextField(
                            label = "Isi per bungkus (pcs)",
                            value = form.pcsPerPackInput,
                            placeholder = "5",
                            leadingIconRes = R.drawable.ic_box,
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                            onImeAction = { focusManager.clearFocus() },
                            onValueChange = { onEvent(CatalogUiEvent.PcsPerPackChanged(it)) }
                        )
                    }
                } else {
                    val trimmedCategory = form.categoryInput.trim()
                    val exactCategoryMatch = remember(materialCategories, trimmedCategory) {
                        materialCategories.firstOrNull {
                            it.name.equals(trimmedCategory, ignoreCase = true)
                        }
                    }
                    val suggestedCategories = remember(materialCategories, trimmedCategory, exactCategoryMatch) {
                        if (trimmedCategory.isBlank() || exactCategoryMatch != null) {
                            materialCategories
                        } else {
                            materialCategories
                                .filter { it.name.contains(trimmedCategory, ignoreCase = true) }
                                .ifEmpty { materialCategories }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SBLabeledTextField(
                            label = "Kategori material",
                            value = form.categoryInput,
                            placeholder = "Pilih atau ketik kategori (cth: Tahu)",
                            leadingIconRes = R.drawable.ic_search,
                            imeAction = ImeAction.Done,
                            onImeAction = { focusManager.clearFocus() },
                            onValueChange = { onEvent(CatalogUiEvent.CategoryInputChanged(it)) }
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            suggestedCategories.forEach { category ->
                                FilterChip(
                                    selected = exactCategoryMatch?.id == category.id,
                                    onClick = { onEvent(CatalogUiEvent.CategoryInputChanged(category.name)) },
                                    label = {
                                        Text(
                                            text = category.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SBColor.Grey_700,
                                        selectedLabelColor = Color.White,
                                        containerColor = SBColor.Grey_100,
                                        labelColor = SBColor.Grey_600
                                    ),
                                    border = null
                                )
                            }
                        }

                        if (trimmedCategory.isNotBlank() && exactCategoryMatch == null) {
                            Text(
                                text = "Kategori baru \"$trimmedCategory\" akan ditambahkan otomatis.",
                                fontSize = 12.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Satuan material",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_700
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                UnitType.PCS to "pcs",
                                UnitType.UNIT to "unit",
                                UnitType.GR to "gr",
                                UnitType.ML to "ml"
                            ).forEach { (unitType, unitLabel) ->
                                FilterChip(
                                    selected = form.unit == unitType,
                                    onClick = { onEvent(CatalogUiEvent.UnitChanged(unitType)) },
                                    label = {
                                        Text(
                                            text = unitLabel,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SBColor.Grey_700,
                                        selectedLabelColor = Color.White,
                                        containerColor = SBColor.Grey_100,
                                        labelColor = SBColor.Grey_600
                                    ),
                                    border = null
                                )
                            }
                        }
                    }
                }

                form.errorMessage?.let { err ->
                    SBInlineAlert(message = err, isError = true)
                }
            }

            SBBottomCtaBar(
                label = if (isEditing) "Simpan perubahan" else "Simpan barang",
                isLoading = form.isSaving,
                onClick = { onEvent(CatalogUiEvent.SubmitItem) }
            )
        }
    }
}

@Composable
private fun CatalogPhotoPickerSection(
    isProduct: Boolean,
    photoModel: Any?,
    hasPhoto: Boolean,
    enabled: Boolean,
    onPickGalleryClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onRemovePhotoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var imageState by remember(photoModel) {
        mutableStateOf<AsyncImagePainter.State>(
            if (photoModel != null) AsyncImagePainter.State.Loading(null) else AsyncImagePainter.State.Empty
        )
    }
    val isLoaded = imageState is AsyncImagePainter.State.Success
    val isLoading = photoModel != null && imageState is AsyncImagePainter.State.Loading
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Foto barang (opsional)",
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
                            .background(if (isProduct) SBColor.Primary_100 else SBColor.Secondary_100),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoModel != null) {
                            AsyncImage(
                                model = photoModel,
                                contentDescription = "Preview foto barang",
                                contentScale = ContentScale.Crop,
                                onState = { imageState = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        when {
                            isLoaded -> Unit
                            isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = SBColor.Primary_550
                                )
                            }
                            else -> {
                                Icon(
                                    painter = painterResource(if (isProduct) R.drawable.ic_store else R.drawable.ic_box),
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
                            text = if (hasPhoto) "Foto siap digunakan" else "Belum ada foto",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = if (hasPhoto) {
                                "Foto akan tampil pada kartu daftar barang."
                            } else {
                                "Tambahkan foto agar mudah dikenali, atau biarkan ikon default."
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
                        onClick = onPickGalleryClick,
                        enabled = enabled,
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
                                painter = painterResource(id = R.drawable.ic_gallery),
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
                        onClick = onTakePhotoClick,
                        enabled = enabled,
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
                                painter = painterResource(id = R.drawable.ic_camera),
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

                    if (hasPhoto) {
                        OutlinedButton(
                            onClick = onRemovePhotoClick,
                            enabled = enabled,
                            modifier = Modifier
                                .width(42.dp)
                                .height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SBColor.Primary_200),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_trash),
                                contentDescription = "Hapus foto",
                                tint = SBColor.Primary_550,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
