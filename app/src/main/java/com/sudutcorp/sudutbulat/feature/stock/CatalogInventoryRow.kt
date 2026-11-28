package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.feature.owner.CatalogItemUi

@Composable
internal fun CatalogInventoryRow(
    item: CatalogItemUi,
    onEditClick: () -> Unit,
    onToggleActiveClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tileBg = if (item.category.equals("Tahu", ignoreCase = true)) SBColor.Secondary_100 else SBColor.Primary_100

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = tileBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(if (item.isProduct) R.drawable.ic_store else R.drawable.ic_box),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = SBColor.Tertiary_400
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_700)
            Text(text = item.subtitleText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_600)
        }

        if (item.isProduct) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (item.isWarning) SBColor.Grey_100 else SBColor.Success_100
            ) {
                Icon(
                    painter = painterResource(if (item.isActive) R.drawable.ic_check else R.drawable.ic_close),
                    contentDescription = item.statusBadge,
                    tint = if (item.isWarning) SBColor.Grey_600 else SBColor.Success_600,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .size(16.dp)
                )
            }
        } else {
            SBStatusBadge(
                text = item.statusBadge,
                containerColor = if (item.isWarning) SBColor.Grey_100 else SBColor.Success_100,
                contentColor = if (item.isWarning) SBColor.Grey_600 else SBColor.Success_600
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(34.dp)
            ) {
                Text(text = "⋮", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_500)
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
}
