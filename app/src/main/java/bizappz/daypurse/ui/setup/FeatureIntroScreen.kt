package bizappz.daypurse.ui.setup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import bizappz.daypurse.R
import bizappz.daypurse.data.model.AppSettings
import bizappz.daypurse.ui.appViewModel
import bizappz.daypurse.ui.components.AppCard
import bizappz.daypurse.ui.components.ReminderTimeDialog
import bizappz.daypurse.ui.components.rememberNotificationPermission
import bizappz.daypurse.ui.payments.PaymentAccessNeededCard
import bizappz.daypurse.ui.payments.PaymentDisclosure
import bizappz.daypurse.ui.payments.openPaymentAccessSettings
import bizappz.daypurse.ui.payments.rememberPaymentAccess
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Last step of first launch: introduces the optional features people otherwise only find in
 * Settings. Everything is off until switched on here, and the button below skips the rest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureIntroScreen(settings: AppSettings) {
    val vm = appViewModel { FeatureIntroViewModel(it.settingsRepository, it.reminderScheduler) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.intro_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            Button(
                onClick = { vm.finish() },
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(56.dp),
            ) { Text(stringResource(R.string.setup_start)) }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.intro_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            // DayPurse Lite can't read notifications, so it only offers the reminder.
            if (booleanResource(R.bool.payment_spotting)) PaymentsFeature(settings.paymentsEnabled, vm)
            ReminderFeature(settings.reminderEnabled, settings.reminderMinutes, vm)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PaymentsFeature(on: Boolean, vm: FeatureIntroViewModel) {
    val context = LocalContext.current
    val hasAccess = rememberPaymentAccess(on)
    // Spotting works without posting notifications too (payments wait on Home), so carry on either way.
    val askForPermissions = rememberNotificationPermission { if (!hasAccess) openPaymentAccessSettings(context) }
    FeatureCard(R.drawable.ic_notifications_active, stringResource(R.string.payments_title), on, onChange = { enable ->
        vm.setPayments(context, enable)
        if (enable) askForPermissions()
    }) {
        PaymentDisclosure()
        if (on && hasAccess) Note(stringResource(R.string.intro_payments_ready))
    }
    if (on && !hasAccess) PaymentAccessNeededCard()
}

@Composable
private fun ReminderFeature(on: Boolean, minutes: Int, vm: FeatureIntroViewModel) {
    var blocked by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    val turnOn = rememberNotificationPermission { granted ->
        blocked = !granted
        if (granted) vm.setReminder(true, minutes)
    }
    FeatureCard(R.drawable.ic_notifications, stringResource(R.string.settings_reminder), on, onChange = { enable ->
        if (enable) turnOn() else vm.setReminder(false, minutes)
    }) {
        Text(stringResource(R.string.intro_reminder_text), style = MaterialTheme.typography.bodyLarge)
        if (blocked && !on) Note(stringResource(R.string.intro_reminder_blocked))
        if (on) {
            val format = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
            Row(
                Modifier.fillMaxWidth().clickable { pickTime = true }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_reminder_time) + " · " + LocalTime.of(minutes / 60, minutes % 60).format(format),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(stringResource(R.string.action_change), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (pickTime) {
        ReminderTimeDialog(minutes, onPick = { vm.setReminder(true, it); pickTime = false }, onDismiss = { pickTime = false })
    }
}

/** A feature with its switch on top and an explanation below. */
@Composable
private fun FeatureCard(icon: Int, title: String, checked: Boolean, onChange: (Boolean) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AppCard {
        ListItem(
            leadingContent = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            trailingContent = { Switch(checked = checked, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        )
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
}
