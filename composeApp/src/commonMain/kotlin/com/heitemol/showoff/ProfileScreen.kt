package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.network.SERVER_BASE_URL

private val MAX_CONTENT_WIDTH = 720.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun ProfileTopBar() {
    TopAppBar(
        title = {
            Text(
                text = "Profile",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = TextPrimary,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground),
    )
}

@Preview
@Composable
fun ProfileBody(
    userEmail: String? = "email@domain.com",
    itemCount: Int = 1000,
    onImport: () -> Unit = {},
    onLogout: () -> Unit = {},
    padding: PaddingValues = PaddingValues(),
) {
    val scrollState = rememberScrollState()
    val uriHandler = LocalUriHandler.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IdentityCard(userEmail = userEmail, itemCount = itemCount)

            SettingsGroup(title = "Library") {
                SettingsRow(
                    icon = Icons.Default.Upload,
                    label = "Import from .txt",
                    description = "Bulk-add titles from a plain text file",
                    onClick = onImport,
                )
            }

            SettingsGroup(title = "Browser extension") {
                SettingsRow(
                    icon = Icons.Default.Extension,
                    label = "Install for Firefox",
                    description = "Mark IMDb titles green and add to your library in one click",
                    onClick = { uriHandler.openUri("$SERVER_BASE_URL/extension/install") },
                )
                SettingsRow(
                    icon = Icons.Default.Download,
                    label = "Download .xpi directly",
                    description = "For side-loading via about:debugging",
                    onClick = { uriHandler.openUri("$SERVER_BASE_URL/extension/showoff-imdb.xpi") },
                )
            }

            if (isWebApp()) {
                SettingsGroup(title = "Desktop & mobile apps") {
                    SettingsRow(
                        icon = Icons.Default.DesktopWindows,
                        label = "Windows",
                        description = "Download the .msi installer",
                        onClick = { uriHandler.openUri("$SERVER_BASE_URL/downloads/ShowOff-windows.msi") },
                    )
                    SettingsRow(
                        icon = Icons.Default.LaptopMac,
                        label = "macOS",
                        description = "Download the .dmg",
                        onClick = { uriHandler.openUri("$SERVER_BASE_URL/downloads/ShowOff-macos.dmg") },
                    )
                    SettingsRow(
                        icon = Icons.Default.Computer,
                        label = "Linux",
                        description = "Download the .deb package",
                        onClick = { uriHandler.openUri("$SERVER_BASE_URL/downloads/ShowOff-linux.deb") },
                    )
                    SettingsRow(
                        icon = Icons.Default.Android,
                        label = "Android",
                        description = "Download the .apk — enable install from unknown sources",
                        onClick = { uriHandler.openUri("$SERVER_BASE_URL/downloads/ShowOff-android.apk") },
                    )
                }
            }

            SettingsGroup(title = "Server") {
                SettingsRow(
                    icon = Icons.Default.Cloud,
                    label = "Connected to",
                    description = SERVER_BASE_URL,
                    onClick = null,
                )
            }

            SettingsGroup(title = "Account") {
                SettingsRow(
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    label = "Sign out",
                    description = "Forget the saved token on this device",
                    onClick = onLogout,
                    destructive = true,
                )
            }

            Spacer(Modifier.height(60.dp))
        }
        DesktopVerticalScrollbar(
            state = scrollState,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
    }
}

@Preview
@Composable
private fun IdentityCard(
    userEmail: String? = "email@domain.com",
    itemCount: Int = 1000
) {
    val initial = (userEmail ?: "?").trim().firstOrNull()?.uppercase() ?: "?"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DarkSurface)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(PrimaryPurple),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = userEmail ?: "Signed in",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$itemCount titles in your library",
                color = TextSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

@Preview
@Composable
private fun SettingsGroup(
    title: String = "Library",
    content: @Composable () -> Unit = {},
) {
    Column {
        Text(
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            text = title.uppercase(),
            color = TextTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DarkSurface),
        ) {
            content()
        }
    }
}

@Preview
@Composable
private fun SettingsRow(
    icon: ImageVector = Icons.AutoMirrored.Filled.ExitToApp,
    label: String = "Sign out",
    description: String = "Forget the saved token on this device",
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
) {
    val iconTint = if (destructive) StatusDropped else PrimaryPurpleLight
    val labelColor = if (destructive) StatusDropped else TextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
            )
        }
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = labelColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = TextTertiary,
                fontSize = 12.sp,
            )
        }
    }
}
