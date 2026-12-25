package bizappz.daypurse.ui.payments

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bizappz.daypurse.R
import bizappz.daypurse.domain.payments.PaymentParser.SourceKind
import bizappz.daypurse.domain.payments.PaymentSource
import bizappz.daypurse.ui.appViewModel
import bizappz.daypurse.ui.components.AppCard
import bizappz.daypurse.ui.components.SectionTitle
import bizappz.daypurse.ui.components.rememberNotificationPermission

/**
 * Turn payment spotting on or off, grant notification access, and pick which apps to read.
 * Explains plainly what is read and what is kept.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm = appViewModel { PaymentSettingsViewModel(it, context.applicationContext) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hasAccess = rememberPaymentAccess(settings?.paymentsEnabled == true)
    // One system prompt at a time: posting notifications first, then notification access.
    val askForPermissions = rememberNotificationPermission { if (!hasAccess) openPaymentAccessSettings(context) }
    val askToPost = rememberNotificationPermission { }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.payments_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back)) }
                },
            )
        },
    ) { padding ->
        val s = settings ?: return@Scaffold
        val on = s.paymentsEnabled
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppCard {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(R.drawable.ic_notifications_active), null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp))
                        PaymentDisclosure()
                    }
                }
            }

            item {
                AppCard {
                    SwitchItem(stringResource(R.string.payments_switch), null, checked = on) { enable ->
                        vm.setEnabled(context, enable)
                        if (enable) askForPermissions()
                    }
                }
            }

            if (on && !hasAccess) item { PaymentAccessNeededCard() }

            if (on && hasAccess) {
                item {
                    AppCard {
                        SwitchItem(stringResource(R.string.payments_notify), stringResource(R.string.payments_notify_hint), s.paymentsNotify) {
                            vm.setNotify(it)
                            if (it) askToPost()
                        }
                    }
                }
                item { SectionTitle(stringResource(R.string.payments_sources), Modifier.padding(start = 4.dp, top = 8.dp)) }
                if (vm.installed.isEmpty()) {
                    item {
                        Text(stringResource(R.string.payments_none_installed), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
                listOf(
                    SourceKind.UPI_APP to R.string.payments_group_upi,
                    SourceKind.BANK_APP to R.string.payments_group_bank,
                    SourceKind.SMS to R.string.payments_group_sms,
                ).forEach { (kind, title) ->
                    val group = vm.installed.filter { it.kind == kind }
                    if (group.isNotEmpty()) {
                        item(key = kind.name) {
                            AppCard {
                                Text(stringResource(title), style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 14.dp))
                                group.forEach { source -> SourceRow(source, source.packageName !in s.paymentSourcesOff) { vm.setSource(source, it) } }
                            }
                        }
                    }
                }
            }

            if (!on && hasAccess) {
                item {
                    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.payments_access_revoke), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { openPaymentAccessSettings(context) }) { Text(stringResource(R.string.payments_access_open)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchItem(title: String, hint: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = hint?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
    )
}

@Composable
private fun SourceRow(source: PaymentSource, checked: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val icon = remember(source.packageName) {
        runCatching { context.packageManager.getApplicationIcon(source.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    ListItem(
        leadingContent = {
            if (icon != null) Image(icon, null, Modifier.size(36.dp))
            else Icon(painterResource(if (source.kind == SourceKind.SMS) R.drawable.ic_sms else R.drawable.ic_payments), null)
        },
        headlineContent = { Text(source.label) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
    )
}
