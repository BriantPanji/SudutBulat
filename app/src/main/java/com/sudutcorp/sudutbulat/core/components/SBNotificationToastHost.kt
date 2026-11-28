package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.feature.notification.MAX_VISIBLE_NOTIFICATION_TOASTS
import com.sudutcorp.sudutbulat.feature.notification.NotificationItemUi
import kotlinx.coroutines.delay

private const val TOAST_AUTO_DISMISS_MS = 4_800L

@Composable
fun SBNotificationToastHost(
    toasts: List<NotificationItemUi>,
    onToastClick: (NotificationItemUi) -> Unit,
    onDismissToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (toasts.isEmpty()) return

    val visibleToasts = toasts.take(MAX_VISIBLE_NOTIFICATION_TOASTS)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visibleToasts.forEach { toast ->
            key(toast.id) {
                NotificationToastCard(
                    toast = toast,
                    onClick = { onToastClick(toast) },
                    onDismiss = { onDismissToast(toast.id) }
                )
            }
        }
    }
}

@Composable
private fun NotificationToastCard(
    toast: NotificationItemUi,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(toast.id) {
        delay(TOAST_AUTO_DISMISS_MS)
        latestOnDismiss()
    }

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            latestOnDismiss()
        }
    }

    val isAlert = toast.type == NotificationType.REPORT_ANOMALY ||
        toast.type == NotificationType.REPORT_REJECTED ||
        toast.type == NotificationType.DISTRIBUTION_REJECTED ||
        toast.type == NotificationType.DISTRIBUTION_ISSUE
    val isSuccess = toast.type == NotificationType.REPORT_APPROVED ||
        toast.type == NotificationType.DISTRIBUTION_CONFIRMED

    val borderColor = when {
        isAlert -> SBColor.Primary_200
        isSuccess -> SBColor.Success_300
        else -> SBColor.Secondary_200
    }
    val iconBg = when {
        isAlert -> SBColor.Primary_100
        isSuccess -> SBColor.Success_100
        else -> SBColor.Secondary_100
    }
    val iconTint = when {
        isAlert -> SBColor.Primary_550
        isSuccess -> SBColor.Success_600
        else -> SBColor.Secondary_500
    }
    val iconRes = notificationIconRes(toast.type)

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {},
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = iconBg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = toast.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = toast.description,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SBColor.Grey_600,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = SBColor.Grey_100
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "✕",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_600
                            )
                        }
                    }
                }
            }
        }
    }
}

fun notificationIconRes(type: NotificationType): Int = when (type) {
    NotificationType.REPORT_ANOMALY,
    NotificationType.REPORT_REJECTED,
    NotificationType.DISTRIBUTION_REJECTED,
    NotificationType.DISTRIBUTION_ISSUE -> R.drawable.ic_warning
    NotificationType.REPORT_APPROVED,
    NotificationType.DISTRIBUTION_CONFIRMED -> R.drawable.ic_check
    NotificationType.REPORT_REVISION_SUBMITTED -> R.drawable.ic_bar_chart
    NotificationType.DISTRIBUTION_REQUESTED,
    NotificationType.DISTRIBUTION_REQUEST_CANCELLED -> R.drawable.ic_box
    NotificationType.DISTRIBUTION_SENT,
    NotificationType.DISTRIBUTION_ARRIVED -> R.drawable.ic_truck
    NotificationType.STAFF_OUTLET_CHANGED,
    NotificationType.OUTLET_STATUS_CHANGED -> R.drawable.ic_store
}
