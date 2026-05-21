package com.heitemol.showoff

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.heitemol.showoff.resources.Res
import com.heitemol.showoff.resources.logo_mark
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import com.heitemol.showoff.network.SERVER_BASE_URL

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun LoginScreen(
    onLogin: suspend (email: String, password: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRegister: suspend (email: String, password: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
) {
    ShowOffTheme {
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var isRegister by remember { mutableStateOf(false) }
        var submitting by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var passwordVisible by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        fun submit() {
            val e = email.trim()
            val p = password
            if (e.isEmpty() || p.isEmpty()) {
                error = "Email and password are required"
                return
            }
            if (isRegister && p.length < 8) {
                error = "Password must be at least 8 characters"
                return
            }
            error = null
            submitting = true
            scope.launch {
                val result = if (isRegister) onRegister(e, p) else onLogin(e, p)
                submitting = false
                result.onFailure { error = it.message ?: "Something went wrong" }
            }
        }

        Scaffold(containerColor = DarkBackground) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        modifier = Modifier.size(72.dp),
                        painter = painterResource(Res.drawable.logo_mark),
                        contentDescription = null,
                    )
                    Text(
                        text = "Show Off",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (isRegister) "Create your account" else "Sign in to your account",
                        fontSize = 14.sp,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = email,
                        onValueChange = { email = it },
                        label = {
                            Text(
                                text = "Email",
                                color = TextTertiary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(),
                        enabled = !submitting,
                    )
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                text = "Password",
                                color = TextTertiary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors(),
                        enabled = !submitting,
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        }
                    )
                    error?.let {
                        Text(
                            text = it,
                            color = Color(0xFFFF6B6B),
                            fontSize = 13.sp
                        )
                    }
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        onClick = ::submit,
                        enabled = !submitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryPurple,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = if (isRegister) "Create account" else "Sign in",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    TextButton(
                        onClick = { isRegister = !isRegister; error = null },
                        enabled = !submitting,
                    ) {
                        Text(
                            text = if (isRegister) "Have an account? Sign in" else "New here? Create an account",
                            color = PrimaryPurpleLight,
                            fontSize = 13.sp,
                        )
                    }

                    if (isWebApp()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Get the app",
                            color = TextTertiary,
                            fontSize = 12.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PlatformDownloadButton(
                                icon = Icons.Filled.DesktopWindows,
                                label = "Windows",
                                url = "$SERVER_BASE_URL/downloads/ShowOff-windows.msi",
                            )
                            PlatformDownloadButton(
                                icon = Icons.Filled.LaptopMac,
                                label = "macOS",
                                url = "$SERVER_BASE_URL/downloads/ShowOff-macos.dmg",
                            )
                            PlatformDownloadButton(
                                icon = Icons.Filled.Computer,
                                label = "Linux",
                                url = "$SERVER_BASE_URL/downloads/ShowOff-linux.deb",
                            )
                            PlatformDownloadButton(
                                icon = Icons.Filled.Android,
                                label = "Android",
                                url = "$SERVER_BASE_URL/downloads/ShowOff-android.apk",
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PrimaryPurple,
    unfocusedBorderColor = DarkSurfaceHigh,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = PrimaryPurple,
    focusedContainerColor = DarkSurface,
    unfocusedContainerColor = DarkSurface,
)

@Composable
private fun PlatformDownloadButton(
    icon: ImageVector,
    label: String,
    url: String,
) {
    val uriHandler = LocalUriHandler.current
    IconButton(onClick = { uriHandler.openUri(url) }) {
        Icon(
            imageVector = icon,
            contentDescription = "Download for $label",
            tint = TextSecondary,
        )
    }
}
