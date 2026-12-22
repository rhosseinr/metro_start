package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.metroTopBarPadding
import com.example.ui.components.rememberWindowsStatusBarHeight

/**
 * First-run Metro setup screen guiding optional permissions with clear privacy explanations.
 * Every permission is optional; the user can tap "Start now" immediately.
 */
@Composable
fun OnboardingScreen(
    accentColorHex: Long,
    useWindowsStatusBar: Boolean = false,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = Color(accentColorHex)
    val windowsStatusBarHeight = rememberWindowsStatusBarHeight()

    val calendarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("onboarding_screen")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_wallpaper_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .metroTopBarPadding(
                    useWindowsStatusBar = useWindowsStatusBar,
                    windowsStatusBarHeight = windowsStatusBarHeight
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_welcome),
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light
                )
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(6.dp))

                OnboardingStepCard(
                    icon = Icons.Default.Home,
                    title = "1. Default Home App",
                    description = "Set MetroStart as your launcher so pressing Home always returns to your Start screen.",
                    actionLabel = "Open Home settings",
                    accent = accent,
                    onAction = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                OnboardingStepCard(
                    icon = Icons.Default.Notifications,
                    title = "2. Notification Access (Optional)",
                    description = "Powers Live Tile flips, badge counts (Phone, Messages, Apps), Music Now Playing, and Action Center.",
                    actionLabel = "Grant notification access",
                    accent = accent,
                    onAction = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                OnboardingStepCard(
                    icon = Icons.Default.CalendarToday,
                    title = "3. Calendar (Optional)",
                    description = "Displays your next upcoming event on the wide Calendar Live Tile. Without it, displays today's date.",
                    actionLabel = "Allow Calendar",
                    accent = accent,
                    onAction = { calendarLauncher.launch(Manifest.permission.READ_CALENDAR) }
                )

                OnboardingStepCard(
                    icon = Icons.Default.Lock,
                    title = "4. Double-Tap to Lock (Optional)",
                    description = "Uses Android 9+ Accessibility Lock so fingerprint/Face Unlock keeps working seamlessly.",
                    actionLabel = "Accessibility settings",
                    accent = accent,
                    onAction = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )

                OnboardingStepCard(
                    icon = Icons.Default.Tune,
                    title = "5. Brightness & Rotation (Optional)",
                    description = "Lets Action Center Quick Actions adjust screen brightness and rotation lock directly.",
                    actionLabel = "System settings",
                    accent = accent,
                    onAction = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent, RectangleShape)
                    .clickable(onClick = onComplete)
                    .padding(vertical = 15.dp)
                    .testTag("onboarding_start_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.skip_setup),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    accent: Color,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xCC161616), RectangleShape)
            .border(1.dp, Color.White.copy(alpha = 0.16f), RectangleShape)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(accent, RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(description, color = Color.White.copy(alpha = 0.74f), fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = actionLabel,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clickable(onClick = onAction)
                .padding(vertical = 4.dp)
        )
    }
}
