package bizappz.daypurse.ui.payments

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import bizappz.daypurse.R
import bizappz.daypurse.payments.PaymentListener

/*
 * Notification access for payment spotting, shared by first launch and Settings. Both must show
 * [PaymentDisclosure] before sending anyone to the system page that grants access.
 */

/** Whether access is granted; re-checked on return from system settings. */
@Composable
fun rememberPaymentAccess(enabled: Boolean): Boolean {
    val context = LocalContext.current
    val on by rememberUpdatedState(enabled)
    var hasAccess by remember { mutableStateOf(PaymentListener.hasAccess(context)) }
    LifecycleResumeEffect(Unit) {
        hasAccess = PaymentListener.hasAccess(context)
        PaymentListener.sync(context, on)
        onPauseOrDispose { }
    }
    return hasAccess
}

fun openPaymentAccessSettings(context: Context) {
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, PaymentListener.component(context).flattenToString())
    runCatching { context.startActivity(detail) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

/** Says plainly what is read and what is kept. */
@Composable
fun PaymentDisclosure(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.payments_intro), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(18.dp).padding(top = 2.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.payments_privacy), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Shown while spotting is on but Android hasn't granted access yet. */
@Composable
fun PaymentAccessNeededCard() {
    val context = LocalContext.current
    ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.payments_access_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.payments_access_text), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { openPaymentAccessSettings(context) }) { Text(stringResource(R.string.payments_access_open)) }
            Text(stringResource(R.string.payments_restricted), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()),
                    )
                },
            ) { Text(stringResource(R.string.payments_app_info)) }
        }
    }
}
