package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CommunityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: CommunityViewModel,
    onNavigateBack: () -> Unit
) {
    val issues by viewModel.issues.collectAsState()
    val reputation by viewModel.reputation.collectAsState()
    val dbNotifications by viewModel.dbNotifications.collectAsState()

    // Local list of interactive notifications to represent real updates with unread highlights
    var notificationsList by remember {
        mutableStateOf<List<NotificationItem>>(emptyList())
    }

    // Trigger loading from Supabase
    LaunchedEffect(Unit) {
        viewModel.fetchNotifications()
    }

    LaunchedEffect(issues, reputation, dbNotifications) {
        val list = mutableListOf<NotificationItem>()
        
        // 1. Add DB-backed notifications from Supabase
        dbNotifications.forEach { dbNotif ->
            val idVal = dbNotif.id ?: 0
            val iconVal = when (dbNotif.type) {
                "New Issue" -> Icons.Default.Warning
                "Status Update" -> Icons.Default.CheckCircle
                "AI Predictive Alert" -> Icons.Default.AutoAwesome
                "Reputation Update" -> Icons.Default.WorkspacePremium
                else -> Icons.Default.Info
            }
            
            val diff = System.currentTimeMillis() - dbNotif.timestamp
            val timeStr = when {
                diff < 60000 -> "Just now"
                diff < 3600000 -> "${diff / 60000}m ago"
                diff < 86400000 -> "${diff / 3600000}h ago"
                else -> "${diff / 86400000}d ago"
            }

            list.add(
                NotificationItem(
                    id = idVal,
                    type = dbNotif.type,
                    title = dbNotif.title,
                    message = dbNotif.message,
                    time = timeStr,
                    unread = dbNotif.unread,
                    icon = iconVal,
                    colorType = dbNotif.colorType
                )
            )
        }

        // 2. Add dynamic notifications from the latest reported issues
        issues.take(4).forEachIndexed { index, issue ->
            val localId = 100000 + issue.id
            if (list.none { it.id == localId }) {
                val statusMessage = when (issue.status) {
                    "Resolved" -> "Issue marked fully resolved: ${issue.title}"
                    "Scheduled" -> "Repair scheduled: ${issue.title}"
                    "Under Review" -> "Issue under review: ${issue.title}"
                    else -> "New issue reported: ${issue.title} in Category: ${issue.category}."
                }
                list.add(
                    NotificationItem(
                        id = localId,
                        type = "Issue ${issue.status}",
                        title = issue.title,
                        message = statusMessage,
                        time = "${index + 1} hours ago",
                        unread = index < 2,
                        icon = when (issue.category) {
                            "Water Leak" -> Icons.Default.Warning
                            "Pothole" -> Icons.Default.Build
                            "Damaged Light" -> Icons.Default.Info
                            "Waste Pile" -> Icons.Default.Delete
                            "Infrastructure" -> Icons.Default.Build
                            else -> Icons.Default.Warning
                        },
                        colorType = "primary"
                    )
                )
            }
        }
        
        // Add AI predictive warnings
        if (list.none { it.id == 2 }) {
            list.add(
                NotificationItem(
                    id = 2,
                    type = "AI Predictive Alert",
                    title = "Predictive weather hazard",
                    message = "🤖 AI Warning: Storm surge predicted on Friday. Risk of minor road flooding around Civic Reservoir area.",
                    time = "1 hour ago",
                    unread = true,
                    icon = Icons.Default.AutoAwesome,
                    colorType = "info"
                )
            )
        }
        
        // Add dynamic badge notification if reputation points are high
        val currentRep = reputation
        if (currentRep != null) {
            val userBadge = currentRep.badge
            if (list.none { it.id == 4 }) {
                list.add(
                    NotificationItem(
                        id = 4,
                        type = "Reputation Update",
                        title = "Your Status: $userBadge",
                        message = "🏆 Achievement status updated: $userBadge with ${currentRep.points} Civic Points!",
                        time = "Just now",
                        unread = true,
                        icon = Icons.Default.WorkspacePremium,
                        colorType = "success"
                    )
                )
            }
        }

        // Fallback procedural item if issues are completely empty
        if (list.isEmpty()) {
            list.add(
                NotificationItem(
                    id = 5,
                    type = "System Setup",
                    title = "Welcome to Community Care",
                    message = "Report hazards around your neighborhood to help local authorities and earn contributor rewards.",
                    time = "Today",
                    unread = false,
                    icon = Icons.Default.CheckCircle,
                    colorType = "success"
                )
            )
        }
        
        notificationsList = list.sortedWith(compareByDescending<NotificationItem> { it.unread }.thenByDescending { it.id })
    }

    val unreadCount = notificationsList.count { it.unread }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ward Notifications", fontWeight = FontWeight.Bold) },
                actions = {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = {
                                viewModel.markAllNotificationsAsRead()
                                notificationsList = notificationsList.map { it.copy(unread = false) }
                            }
                        ) {
                            Text("Mark all read", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("notifications_root"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Bulletins",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (unreadCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(
                                text = "$unreadCount NEW",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (notificationsList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("All clear! No notifications.", fontWeight = FontWeight.Bold)
                            Text("We will notify you when municipal updates occur.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(notificationsList, key = { it.id }) { notification ->
                    val typeBgColor = when (notification.colorType) {
                        "primary" -> MaterialTheme.colorScheme.primary
                        "tertiary" -> MaterialTheme.colorScheme.tertiary
                        "info" -> Color(0xFF3B82F6)
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                // Tapping marks it as read
                                if (notification.id < 100000) {
                                    viewModel.markNotificationAsRead(notification.id)
                                }
                                notificationsList = notificationsList.map {
                                    if (it.id == notification.id) it.copy(unread = false) else it
                                }
                            }
                            .testTag("notification_item_${notification.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notification.unread) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                             else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = if (notification.unread) 1.5.dp else 1.dp,
                            color = if (notification.unread) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Icon box
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(typeBgColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = notification.icon,
                                    contentDescription = null,
                                    tint = typeBgColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = notification.type.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = typeBgColor,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = notification.time,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = notification.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = notification.message,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }

                            if (notification.unread) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

data class NotificationItem(
    val id: Int,
    val type: String,
    val title: String,
    val message: String,
    val time: String,
    val unread: Boolean,
    val icon: ImageVector,
    val colorType: String
)
