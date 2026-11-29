package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBEmptyStateCard
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.SBSortDropdownButton
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.SortDirection
import com.sudutcorp.sudutbulat.feature.owner.CatalogTabMode
import com.sudutcorp.sudutbulat.feature.owner.MaterialSortField
import com.sudutcorp.sudutbulat.feature.owner.ProductSortField
import com.sudutcorp.sudutbulat.feature.owner.sortMaterialCatalogItems
import com.sudutcorp.sudutbulat.feature.owner.sortProductCatalogItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun GudangStockScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: CatalogUiState = CatalogUiState(),
    effects: Flow<CatalogUiEffect> = emptyFlow(),
    onEvent: (CatalogUiEvent) -> Unit = {},
    roleEyebrow: String = "Admin Gudang",
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    isStandaloneScreen: Boolean = false,
    onBackClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var detailItemKey by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedDetailItem = remember(detailItemKey, uiState.catalogItems) {
        val key = detailItemKey ?: return@remember null
        uiState.catalogItems.firstOrNull { item ->
            "${if (item.isProduct) "p" else "m"}_${item.id}" == key
        }
    }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            if (effect is CatalogUiEffect.CatalogSaved) {
                showAddSheet = false
            }
        }
    }

    val isProductTab = uiState.catalogTabMode == CatalogTabMode.PRODUCT
    val query = uiState.catalogSearchQuery.trim().lowercase()

    val displayedItems = remember(
        uiState.catalogItems,
        uiState.catalogTabMode,
        query,
        uiState.catalogCategoryFilter,
        uiState.productStatusFilter,
        uiState.materialSortField,
        uiState.materialSortDirection,
        uiState.productSortField,
        uiState.productSortDirection
    ) {
        if (isProductTab) {
            val filtered = uiState.catalogItems.filter { item ->
                item.isProduct &&
                    (uiState.productStatusFilter == "Semua" ||
                        item.statusBadge.equals(uiState.productStatusFilter, ignoreCase = true)) &&
                    (query.isBlank() || item.name.lowercase().contains(query))
            }
            sortProductCatalogItems(filtered, uiState.productSortField, uiState.productSortDirection)
        } else {
            val filtered = uiState.catalogItems.filter { item ->
                !item.isProduct &&
                    (uiState.catalogCategoryFilter == "Semua" ||
                        item.category.equals(uiState.catalogCategoryFilter, ignoreCase = true)) &&
                    (query.isBlank() ||
                        item.name.lowercase().contains(query) ||
                        item.category.lowercase().contains(query))
            }
            sortMaterialCatalogItems(filtered, uiState.materialSortField, uiState.materialSortDirection)
        }
    }

    val materialChipOptions = remember(uiState.materialCategories) {
        listOf("Semua" to "Semua") + uiState.materialCategories.map { it.name to it.name }
    }
    val productChipOptions = remember {
        listOf("Semua" to "Semua", "Dijual" to "Dijual", "Tidak dijual" to "Tidak dijual")
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .then(
                if (isStandaloneScreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier
            )
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 88.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(
            key = "catalog_header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "header"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SBPageHeader(
                    eyebrow = roleEyebrow,
                    title = "Daftar barang",
                    unreadNotificationCount = unreadNotificationCount,
                    onNotificationClick = onNotificationClick,
                    onBackClick = if (isStandaloneScreen) onBackClick else null
                )

                SBSegmentedTabs(
                    options = CatalogTabMode.entries,
                    selected = uiState.catalogTabMode,
                    labelOf = { it.label },
                    onSelected = { onEvent(CatalogUiEvent.TabSelected(it)) }
                )

                SBSearchBar(
                    query = uiState.catalogSearchQuery,
                    onQueryChange = { onEvent(CatalogUiEvent.SearchChanged(it)) },
                    placeholder = if (isProductTab) "Cari produk jual..." else "Cari material atau kategori..."
                )
            }
        }

        item(
            key = "catalog_filters",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "filters"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val chipOptions = if (isProductTab) productChipOptions else materialChipOptions
                val selectedChip = if (isProductTab) uiState.productStatusFilter else uiState.catalogCategoryFilter

                SBFilterChipRow(
                    options = chipOptions,
                    selectedKey = selectedChip,
                    onSelected = { option ->
                        if (isProductTab) {
                            onEvent(CatalogUiEvent.ProductStatusFilterSelected(option))
                        } else {
                            onEvent(CatalogUiEvent.MaterialCategoryFilterSelected(option))
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isProductTab) "${displayedItems.size} produk" else "${displayedItems.size} material",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isProductTab) {
                            SBSortDropdownButton(
                                fields = ProductSortField.entries,
                                selectedField = uiState.productSortField,
                                isDescending = uiState.productSortDirection == SortDirection.DESC,
                                labelOf = { it.label },
                                isAlphaField = { it == ProductSortField.NAME },
                                defaultDescendingFor = { it == ProductSortField.PRICE },
                                onSelectSort = { field, isDesc ->
                                    onEvent(
                                        CatalogUiEvent.ProductSortChanged(
                                            field,
                                            if (isDesc) SortDirection.DESC else SortDirection.ASC
                                        )
                                    )
                                }
                            )
                        } else {
                            SBSortDropdownButton(
                                fields = MaterialSortField.entries,
                                selectedField = uiState.materialSortField,
                                isDescending = uiState.materialSortDirection == SortDirection.DESC,
                                labelOf = { it.label },
                                isAlphaField = { it == MaterialSortField.NAME || it == MaterialSortField.UNIT },
                                defaultDescendingFor = { it == MaterialSortField.COST },
                                onSelectSort = { field, isDesc ->
                                    onEvent(
                                        CatalogUiEvent.MaterialSortChanged(
                                            field,
                                            if (isDesc) SortDirection.DESC else SortDirection.ASC
                                        )
                                    )
                                }
                            )
                        }

                        TextButton(
                            onClick = {
                                onEvent(CatalogUiEvent.ResetForm(defaultIsProduct = isProductTab))
                                showAddSheet = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "+ Tambah",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }
            }
        }

        if (displayedItems.isEmpty()) {
            item(
                key = "catalog_empty",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "empty_state"
            ) {
                SBEmptyStateCard(
                    iconRes = if (isProductTab) R.drawable.ic_store else R.drawable.ic_box,
                    title = if (isProductTab) "Produk belum ditemukan" else "Material belum ditemukan",
                    subtitle = if (isProductTab) {
                        "Belum ada produk jual yang cocok dengan pencarian atau filter."
                    } else {
                        "Belum ada material yang cocok dengan pencarian atau filter."
                    },
                    actionLabel = if (isProductTab) "Tambah produk" else "Tambah material",
                    onActionClick = {
                        onEvent(CatalogUiEvent.ResetForm(defaultIsProduct = isProductTab))
                        showAddSheet = true
                    }
                )
            }
        } else {
            items(
                items = displayedItems,
                key = { item -> "${if (item.isProduct) "p" else "m"}_${item.id}" },
                contentType = { item -> if (item.isProduct) "product_card" else "material_card" }
            ) { item ->
                val itemKey = "${if (item.isProduct) "p" else "m"}_${item.id}"
                val onCardClick = remember(itemKey) {
                    { detailItemKey = itemKey }
                }
                val onEdit = remember(item) {
                    {
                        onEvent(CatalogUiEvent.StartEditItem(item))
                        showAddSheet = true
                    }
                }
                val onToggle = remember(item) {
                    { onEvent(CatalogUiEvent.ToggleItemActive(item)) }
                }
                CatalogItemCard(
                    item = item,
                    onCardClick = onCardClick,
                    onEditClick = onEdit,
                    onToggleActiveClick = onToggle
                )
            }
        }
    }

    if (selectedDetailItem != null) {
        CatalogDetailBottomSheet(
            item = selectedDetailItem,
            onDismiss = { detailItemKey = null },
            onEditClick = {
                detailItemKey = null
                onEvent(CatalogUiEvent.StartEditItem(selectedDetailItem))
                showAddSheet = true
            },
            onToggleActiveClick = {
                onEvent(CatalogUiEvent.ToggleItemActive(selectedDetailItem))
            }
        )
    }

    if (showAddSheet) {
        CatalogFormBottomSheet(
            form = uiState.addCatalogForm,
            materialCategories = uiState.materialCategories,
            onEvent = onEvent,
            onDismiss = { showAddSheet = false }
        )
    }
}
