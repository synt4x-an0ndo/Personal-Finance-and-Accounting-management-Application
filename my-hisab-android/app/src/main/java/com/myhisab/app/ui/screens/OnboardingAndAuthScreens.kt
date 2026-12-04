package com.myhisab.app.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.EmeraldPrimary
import kotlinx.coroutines.delay

object BiometricHelper {
    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }

    fun launch(
        context: Context,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = context.findFragmentActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onError("Cannot open biometric prompt from this context.")
            return
        }

        val manager = runCatching { BiometricManager.from(context) }.getOrElse {
            onError("Biometric service is unavailable on this device.")
            return
        }
        val bioOnlyAuth = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        val bioStatus = runCatching { manager.canAuthenticate(bioOnlyAuth) }
            .getOrDefault(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE)

        val useDeviceCredFallback =
            bioStatus != BiometricManager.BIOMETRIC_SUCCESS &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                runCatching {
                    manager.canAuthenticate(bioOnlyAuth or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) == BiometricManager.BIOMETRIC_SUCCESS

        if (bioStatus != BiometricManager.BIOMETRIC_SUCCESS && !useDeviceCredFallback) {
            val reason = when (bioStatus) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "This device has no fingerprint/biometric sensor."
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric sensor is currently unavailable."
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint enrolled. Add a fingerprint in your phone's Settings > Security first."
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "Biometric security update required on this device."
                else -> "Biometric authentication is not ready on this device."
            }
            onError(reason)
            return
        }

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    onError("Fingerprint not recognized. Try again.")
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (useDeviceCredFallback) {
            builder.setAllowedAuthenticators(bioOnlyAuth or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            builder.setAllowedAuthenticators(bioOnlyAuth)
            builder.setNegativeButtonText(negativeButtonText)
        }

        runCatching { prompt.authenticate(builder.build()) }
            .onFailure { onError(it.message ?: "Unable to launch fingerprint prompt.") }
    }
}

@Composable
fun SplashScreen(
    strings: AppStrings,
    onDone: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(650)
        onDone()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldPrimary))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Surface(
                modifier = Modifier.size(84.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(strings.appName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                strings.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    strings: AppStrings,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onStartClean: () -> Unit,
    onStartDec2026: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = language == AppLanguage.EN,
                    onClick = { onLanguageChange(AppLanguage.EN) },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = language == AppLanguage.BN,
                    onClick = { onLanguageChange(AppLanguage.BN) },
                    label = { Text("বাংলা") }
                )
            }
        }

        Surface(
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(34.dp))
            }
        }

        Text(strings.onboardingTitle, style = MaterialTheme.typography.headlineMedium)
        Text(
            strings.onboardingSubtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (strings.isBn) {
                    Text("০৩-১২-২০২৬ ওপেনিং হিসাবের সারসংক্ষেপ", style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                    Text("• ব্যাংক ওপেনিং ব্যালেন্স: ৳১৯,০০০.০০ (আয় হিসেবে নয়)", style = MaterialTheme.typography.bodyMedium)
                    Text("• পূর্বের দেনা: জেসমিনের মা ৳৭,৫০০ + ইয়াসিন ৳১,০০০ = ৳৮,৫০০", style = MaterialTheme.typography.bodyMedium)
                    Text("• পেন্ডিং আইটেম: জেসমিনের সম্ভাব্য ঋণ ৳৬,০০০, Claude Pro ৳৩,০০০, পরিশোধ ও ডিসেম্বর বাজেট ৳১০,০০০", style = MaterialTheme.typography.bodyMedium)
                    Text("• কোনো ভুয়া বা ডেমো আয়-খরচ নেই।", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("03-12-2026 Opening Snapshot", style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                    Text("• Bank Opening Balance: ৳19,000.00 (৳10,000 + ৳9,000, not income)", style = MaterialTheme.typography.bodyMedium)
                    Text("• Existing Debts: Jasmine's Mother ৳7,500 + Yasin ৳1,000 = ৳8,500", style = MaterialTheme.typography.bodyMedium)
                    Text("• Pending Items: Expected Jasmine Loan ৳6,000, Planned Claude Pro ৳3,000, Planned Repayments, Dec Living Budget ৳10,000", style = MaterialTheme.typography.bodyMedium)
                    Text("• Zero fake/demo income or expenses.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Button(
            onClick = onStartClean,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
        ) {
            Text(strings.startEmptyBtn, fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
            onClick = onStartDec2026,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(strings.startDec2026Btn, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AppLockScreen(
    strings: AppStrings,
    hasPin: Boolean,
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var autoPrompted by remember { mutableStateOf(false) }

    fun triggerBiometric() {
        errorMsg = null
        BiometricHelper.launch(
            context = context,
            title = strings.appName,
            subtitle = strings.unlockWithBiometric,
            negativeButtonText = if (hasPin) strings.usePin else strings.cancel,
            onSuccess = onBiometricSuccess,
            onError = { err -> errorMsg = err }
        )
    }

    LaunchedEffect(biometricEnabled, lifecycleOwner) {
        if (biometricEnabled && !autoPrompted) {
            delay(180)
            lifecycleOwner.lifecycle.withResumed {
                if (!autoPrompted) {
                    autoPrompted = true
                    triggerBiometric()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(strings.unlockTitle, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        if (hasPin) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pinInput = it; errorMsg = null } },
                label = { Text(strings.enterPin) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (!onVerifyPin(pinInput)) {
                        errorMsg = strings.wrongPin
                        pinInput = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(strings.unlockBtn)
            }
        }
        if (errorMsg != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                errorMsg!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        if (biometricEnabled) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { triggerBiometric() },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(strings.unlockWithBiometric)
            }
        }
    }
}
