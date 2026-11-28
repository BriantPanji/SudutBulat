package com.sudutcorp.sudutbulat.feature.notification

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBSubHeader
import com.sudutcorp.sudutbulat.core.components.notificationIconRes
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.navigation.popBackStackSafe

@Composable
fun OwnerNotificationScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: NotificationUiState = NotificationUiState(),
    roleEyebrow: String? = null,
    onEvent: (NotificationUiEvent) -> Unit = {},
    onNotificationClick: (NotificationItemUi) -> Unit = {}
) {
    val resolvedEyebrow = roleEyebrow?.takeIf { it.isNotBlank() } ?: when (uiState.activeRole) {
        Role.OWNER, Role.DEV -> "Owner"
        Role.WAREHOUSE -> "Admin Gudang"
        Role.OUTLET -> "Staf Outlet"
    }

    NotificationScreenContent(
        modifier = modifier,
        eyebrow = resolvedEyebrow,
        notifications = uiState.notifications,
        onBackClick = { navController.popBackStackSafe() },
        onMarkAllAsReadClick = { onEvent(NotificationUiEvent.MarkAllAsRead) },
        onNotificationClick = { item ->
            onEvent(NotificationUiEvent.MarkAsRead(item.id))
            onNotificationClick(item)
        }
    )
}

@Composable
fun NotificationScreenContent(
    modifier: Modifier = Modifier,
    eyebrow: String = "Notifikasi",
    notifications: List<NotificationItemUi> = emptyList(),
    onBackClick: () -> Unit = {},
    onMarkAllAsReadClick: () -> Unit = {},
    onNotificationClick: (NotificationItemUi) -> Unit = {}
) {
    val unreadItems = remember(notifications) { notifications.filter { !it.isRead } }
    val readItems = remember(notifications) { notifications.filter { it.isRead } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "notif_header", contentType = "header") {
            SBSubHeader(
                eyebrow = eyebrow,
                title = "Notifikasi",
                onBackClick = onBackClick,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        if (notifications.isEmpty()) {
            item(key = "notif_empty", contentType = "empty") {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            color = SBColor.Grey_100
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_bell),
                                    contentDescription = null,
                                    tint = SBColor.Grey_500,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Text(
                            text = "Belum ada notifikasi",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = "Pembaruan penting terkait laporan, distribusi, dan operasional outlet akan tampil di sini.",
                            fontSize = 13.sp,
                            color = SBColor.Grey_500,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            if (unreadItems.isNotEmpty()) {
                item(key = "notif_unread_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Belum dibaca (${unreadItems.size})",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        TextButton(
                            onClick = onMarkAllAsReadClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "Tandai dibaca",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }

                items(
                    items = unreadItems,
                    key = { "unread_${it.id}" },
                    contentType = { "notif_card_unread" }
                ) { item ->
                    NotificationItemCard(
                        item = item,
                        onClick = { onNotificationClick(item) }
                    )
                }
            }

            if (readItems.isNotEmpty()) {
                item(key = "notif_read_header", contentType = "section_header") {
                    Text(
                        text = "Sebelumnya",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        modifier = Modifier.padding(top = if (unreadItems.isNotEmpty()) 8.dp else 0.dp)
                    )
                }

                items(
                    items = readItems,
                    key = { "read_${it.id}" },
                    contentType = { "notif_card_read" }
                ) { item ->
                    NotificationItemCard(
                        item = item,
                        onClick = { onNotificationClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationItemCard(
    item: NotificationItemUi,
    onClick: () -> Unit
) {
    val isUnread = !item.isRead
    val isAlert = item.type == NotificationType.REPORT_ANOMALY ||
        item.type == NotificationType.REPORT_REJECTED ||
        item.type == NotificationType.DISTRIBUTION_REJECTED ||
        item.type == NotificationType.DISTRIBUTION_ISSUE
    val isSuccess = item.type == NotificationType.REPORT_APPROVED ||
        item.type == NotificationType.DISTRIBUTION_CONFIRMED

    val containerColor = when {
        isUnread && isAlert -> SBColor.Primary_100
        isUnread && isSuccess -> SBColor.Success_100.copy(alpha = 0.65f)
        isUnread -> SBColor.Secondary_100.copy(alpha = 0.7f)
        else -> Color.White
    }
    val borderColor = when {
        isUnread && isAlert -> SBColor.Primary_200
        isUnread && isSuccess -> SBColor.Success_300
        isUnread -> SBColor.Secondary_200
        else -> SBColor.Grey_100
    }
    val iconTint = when {
        isAlert -> SBColor.Primary_550
        isSuccess -> SBColor.Success_600
        else -> SBColor.Secondary_500
    }
    val iconBg = when {
        isUnread -> Color.White.copy(alpha = 0.85f)
        isAlert -> SBColor.Primary_100
        isSuccess -> SBColor.Success_100
        else -> SBColor.Secondary_100
    }

    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = iconBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = notificationIconRes(item.type)),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        modifier = Modifier.weight(1f)
                    )
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(color = SBColor.Primary_550, shape = CircleShape)
                        )
                    }
                }
                Text(text = item.description, fontSize = 12.sp, color = SBColor.Grey_600)
                Text(
                    text = item.timeLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SBColor.Grey_500,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
