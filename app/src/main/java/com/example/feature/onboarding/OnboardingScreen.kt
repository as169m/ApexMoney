package com.example.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.common.MoneyFormatter
import com.example.ui.theme.LocalApexColors

@Composable
fun OnboardingScreen(
    onComplete: (
        setupPersonal: Boolean,
        setupBusiness: Boolean,
        personalName: String,
        businessName: String,
        currency: String,
        monthlySalaryPaise: Long,
        salaryDay: Int,
        openingBankPaise: Long,
        openingCashPaise: Long,
        pin: String?
    ) -> Unit
) {
    var mode by remember { mutableStateOf("BOTH") } // PERSONAL | BUSINESS | BOTH
    var personalName by remember { mutableStateOf("My Personal Finance") }
    var businessName by remember { mutableStateOf("My Business") }
    var currency by remember { mutableStateOf("INR") }
    var monthlySalary by remember { mutableStateOf("") }
    var salaryDay by remember { mutableStateOf("1") }
    var openingBank by remember { mutableStateOf("") }
    var openingCash by remember { mutableStateOf("") }
    var appPin by remember { mutableStateOf("") }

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
        // Brand Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1D4ED8))))
                .padding(22.dp)
        ) {
            Column {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "OFFLINE-FIRST • PRIVATE • SECURE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Welcome to ApexMoney",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Manage Money. Grow Business. Start locally without mandatory registration.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Text("1. Choose Workspace Setup", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorkspaceModeCard(
                title = "Personal",
                subtitle = "Bills, EMI, Forecast",
                selected = mode == "PERSONAL",
                onClick = { mode = "PERSONAL" },
                modifier = Modifier.weight(1f).testTag("onboarding_mode_personal")
            )
            WorkspaceModeCard(
                title = "Business",
                subtitle = "Khata, GST, Stock",
                selected = mode == "BUSINESS",
                onClick = { mode = "BUSINESS" },
                modifier = Modifier.weight(1f).testTag("onboarding_mode_business")
            )
            WorkspaceModeCard(
                title = "Both",
                subtitle = "Isolated Dual Mode",
                selected = mode == "BOTH",
                onClick = { mode = "BOTH" },
                modifier = Modifier.weight(1f).testTag("onboarding_mode_both")
            )
        }

        Text("2. Profile & Currency", style = MaterialTheme.typography.titleMedium)

        if (mode == "PERSONAL" || mode == "BOTH") {
            OutlinedTextField(
                value = personalName,
                onValueChange = { personalName = it },
                label = { Text("Personal Profile Name") },
                leadingIcon = { Icon(Icons.Filled.Person, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_personal_name")
            )
        }

        if (mode == "BUSINESS" || mode == "BOTH") {
            OutlinedTextField(
                value = businessName,
                onValueChange = { businessName = it },
                label = { Text("Business Name") },
                leadingIcon = { Icon(Icons.Filled.Storefront, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_business_name")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("INR", "USD", "EUR", "GBP", "AED").forEach { code ->
                FilterChip(
                    selected = currency == code,
                    onClick = { currency = code },
                    label = { Text("${MoneyFormatter.currencySymbol(code)} $code") }
                )
            }
        }

        Text("3. Opening Balances & Income (Optional)", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = openingBank,
                onValueChange = { openingBank = it },
                label = { Text("Bank Balance") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = openingCash,
                onValueChange = { openingCash = it },
                label = { Text("Cash in Hand") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        if (mode == "PERSONAL" || mode == "BOTH") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlySalary,
                    onValueChange = { monthlySalary = it },
                    label = { Text("Monthly Income") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = salaryDay,
                    onValueChange = { salaryDay = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Credit Day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }

        OutlinedTextField(
            value = appPin,
            onValueChange = { appPin = it.filter { ch -> ch.isDigit() }.take(4) },
            label = { Text("Optional 4-Digit App PIN") },
            leadingIcon = { Icon(Icons.Filled.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = {
                onComplete(
                    mode == "PERSONAL" || mode == "BOTH",
                    mode == "BUSINESS" || mode == "BOTH",
                    personalName,
                    businessName,
                    currency,
                    MoneyFormatter.parseToPaise(monthlySalary),
                    salaryDay.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                    MoneyFormatter.parseToPaise(openingBank),
                    MoneyFormatter.parseToPaise(openingCash),
                    appPin.takeIf { it.length == 4 }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_continue_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Start Managing Finances", style = MaterialTheme.typography.titleMedium)
        }

        TextButton(
            onClick = {
                onComplete(true, true, "My Personal Finance", "My Business", "INR", 0L, 1, 0L, 0L, null)
            },
            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("onboarding_skip_button")
        ) {
            Text("Skip optional setup & start fresh")
        }
    }
}

@Composable
private fun WorkspaceModeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else LocalApexColors.current.cardBorder
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PinLockScreen(
    onVerifyPin: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("ApexMoney Locked", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text("Enter your 4-digit PIN to unlock", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = {
                val filtered = it.filter { c -> c.isDigit() }.take(4)
                pin = filtered
                error = false
                if (filtered.length == 4) {
                    if (!onVerifyPin(filtered)) {
                        error = true
                        pin = ""
                    }
                }
            },
            label = { Text("4-Digit PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = error,
            singleLine = true,
            modifier = Modifier.width(200.dp).testTag("pin_lock_input")
        )
        if (error) {
            Spacer(Modifier.height(8.dp))
            Text("Incorrect PIN. Try again.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
