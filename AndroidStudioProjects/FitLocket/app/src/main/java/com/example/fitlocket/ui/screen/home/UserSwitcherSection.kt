package com.example.fitlocket.ui.screen.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.fitlocket.data.model.User
import com.example.fitlocket.ui.theme.AvatarColors
import java.io.File

// ============================================================================
//  USER SWITCHER — Bottom Sheet để chọn thành viên
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserSwitcherBottomSheet(
    allUsers      : List<User>,
    currentUserId : Int,
    onSelect      : (User) -> Unit,
    onDismiss     : () -> Unit
) {
    val sheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSec     = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue  = Color(0xFF5B8DEF)

    val mainUser      = allUsers.firstOrNull()
    val familyMembers = if (allUsers.size > 1) allUsers.drop(1) else emptyList()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState       = sheetState,
        containerColor   = MaterialTheme.colorScheme.surface,
        shape            = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            // Handle bar
            Box(
                modifier = Modifier
                    .width(40.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(textSec.copy(alpha = 0.3f))
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(8.dp))

            // Main user
            if (mainUser != null) {
                UserSwitcherItem(
                    user        = mainUser,
                    isSelected  = mainUser.id == currentUserId,
                    textPrimary = textPrimary,
                    textSec     = textSec,
                    accentBlue  = accentBlue,
                    onClick     = { onSelect(mainUser) }
                )
            }

            // Family members
            if (familyMembers.isNotEmpty()) {
                Text(
                    text     = "Thành viên gia đình",
                    color    = textSec,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                familyMembers.forEach { user ->
                    UserSwitcherItem(
                        user        = user,
                        isSelected  = user.id == currentUserId,
                        textPrimary = textPrimary,
                        textSec     = textSec,
                        accentBlue  = accentBlue,
                        onClick     = { onSelect(user) }
                    )
                }
            }

            // Divider + Guest row
            HorizontalDivider(
                modifier  = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                thickness = 0.5.dp,
                color     = textSec.copy(alpha = 0.2f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { /* Guest mode - không có action */ }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(accentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👤", fontSize = 24.sp)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text       = "Tài khoản khách",
                    color      = textPrimary,
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Normal,
                    modifier   = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, textSec.copy(alpha = 0.4f), CircleShape)
                )
            }
        }
    }
}

@Composable
internal fun UserSwitcherItem(
    user        : User,
    isSelected  : Boolean,
    textPrimary : Color,
    textSec     : Color,
    accentBlue  : Color,
    onClick     : () -> Unit
) {
    val colorIndex = (user.id - 1).coerceIn(0, AvatarColors.lastIndex)
    val avatarBg   = AvatarColors[colorIndex]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(
                if (isSelected) accentBlue.copy(alpha = 0.06f) else Color.Transparent
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            if (user.avatar != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(File(user.avatar))
                        .crossfade(true)
                        .build(),
                    contentDescription = "Ảnh đại diện của ${user.name}",
                    modifier     = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text       = (user.name.firstOrNull() ?: 'U').toString().uppercase(),
                    fontSize   = 22.sp,
                    fontWeight = FontWeight.Bold,
                    // Thay Color.White → onPrimary để hỗ trợ Dark Mode
                    color      = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Text(
            text       = user.name,
            color      = textPrimary,
            fontSize   = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            modifier   = Modifier.weight(1f)
        )

        // Selection indicator
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accentBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "✓",
                    color      = MaterialTheme.colorScheme.onPrimary,
                    fontSize   = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, textSec.copy(alpha = 0.4f), CircleShape)
            )
        }
    }
}
