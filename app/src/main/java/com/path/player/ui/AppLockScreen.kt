package com.path.player.ui

import android.app.Activity
import androidx.activity.ComponentActivity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.path.player.designsystem.OsPalette
import com.path.player.security.lock.DeviceCredentialGate

/**
 * Full-screen gate backed by the platform lock screen. It never collects a secret itself:
 * the system verifies the credential and returns RESULT_OK. When the device has no secure
 * lock screen the screen says so and offers the system security settings instead of showing
 * a lock that cannot protect anything.
 */
@Composable
internal fun AppLockScreen(
    title: String,
    subtitle: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val gate = remember(context) { DeviceCredentialGate(context) }
    var deviceSecure by remember { mutableStateOf(gate.isDeviceSecure()) }
    var error by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            error = null
            onUnlocked()
        } else {
            error = "قفل تأیید نشد. برای ادامه دوباره تلاش کن."
        }
    }

    LaunchedEffect(Unit) { deviceSecure = gate.isDeviceSecure() }

    val activity = context as? ComponentActivity
    DisposableEffect(activity) {
        if (activity == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) deviceSecure = gate.isDeviceSecure()
            }
            activity.lifecycle.addObserver(observer)
            onDispose { activity.lifecycle.removeObserver(observer) }
        }
    }

    fun requestUnlock() {
        deviceSecure = gate.isDeviceSecure()
        if (!deviceSecure) {
            error = "قفل صفحه برای این دستگاه تنظیم نشده است؛ OS نمی‌تواند بدون آن قفل را اجرا کند."
            return
        }
        val intent = gate.createPromptIntent(
            "بازکردن OS",
            "برای ادامه، قفل صفحهٔ دستگاه را تأیید کن."
        )
        if (intent == null) {
            error = "سیستم نتوانست صفحهٔ تأیید قفل را باز کند."
        } else {
            error = null
            launcher.launch(intent)
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = OsPalette.background) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(OsPalette.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = OsPalette.accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    title,
                    color = OsPalette.textPrimary,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    subtitle,
                    color = OsPalette.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                if (!deviceSecure) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OsPalette.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, OsPalette.warning)
                    ) {
                        Text(
                            "این دستگاه قفل صفحه ندارد. بدون PIN، الگو یا رمز، قفل برنامه قابل اجرا نیست.",
                            color = OsPalette.warning,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = OsPalette.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
                if (deviceSecure) {
                    Button(
                        onClick = { requestUnlock() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OsPalette.accent,
                            contentColor = OsPalette.onAccent
                        )
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  بازکردن قفل")
                    }
                } else {
                    Button(
                        onClick = onUnlocked,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OsPalette.accent,
                            contentColor = OsPalette.onAccent
                        )
                    ) {
                        Text("ورود؛ قفل دستگاه تنظیم نشده")
                    }
                }
                if (!deviceSecure) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure { error = "تنظیمات امنیتی باز نشد." }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("بازکردن تنظیمات امنیتی اندروید") }
                }
                if (onBack != null) {
                    TextButton(onClick = onBack) { Text("بازگشت", color = OsPalette.textSecondary) }
                }
                Text(
                    "تأیید قفل در سیستم اندروید انجام می‌شود؛ OS رمز، الگو یا دادهٔ بیومتریک را نمی‌بیند و ذخیره نمی‌کند.",
                    color = OsPalette.textMuted,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
