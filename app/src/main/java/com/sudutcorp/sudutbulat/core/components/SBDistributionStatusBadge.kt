package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionStatus

@Composable
fun DistributionStatusBadge(
    status: DistributionStatus,
    modifier: Modifier = Modifier
) {
    val (label, containerColor, contentColor) = when (status) {
        DistributionStatus.DRAFT -> Triple("Pending", SBColor.Warning_100, SBColor.Warning_600)
        DistributionStatus.SENT -> Triple("Dikirim", SBColor.Primary_100, SBColor.Primary_550)
        DistributionStatus.ARRIVED -> Triple("Tiba di outlet", SBColor.Secondary_100, SBColor.Primary_550)
        DistributionStatus.RECEIVED -> Triple("Diterima", SBColor.Success_100, SBColor.Success_600)
        DistributionStatus.PARTIALLY_RECEIVED -> Triple("Sebagian", SBColor.Warning_100, SBColor.Warning_600)
        DistributionStatus.NOT_RECEIVED -> Triple("Tidak diterima", SBColor.Error_100, SBColor.Primary_550)
        DistributionStatus.CANCELLED -> Triple("Batal", SBColor.Grey_100, SBColor.Grey_600)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
