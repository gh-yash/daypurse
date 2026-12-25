package bizappz.daypurse.ui.setup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bizappz.daypurse.data.settings.SettingsRepository
import bizappz.daypurse.payments.PaymentListener
import bizappz.daypurse.reminder.ReminderScheduler
import kotlinx.coroutines.launch

/** Backs [FeatureIntroScreen], the last step of first launch. */
class FeatureIntroViewModel(
    private val settings: SettingsRepository,
    private val reminders: ReminderScheduler,
) : ViewModel() {
    fun setPayments(context: Context, on: Boolean) = viewModelScope.launch {
        settings.setPaymentsEnabled(on)
        PaymentListener.sync(context, on)
    }

    fun setReminder(on: Boolean, minutes: Int) = viewModelScope.launch {
        settings.setReminder(on, minutes)
        reminders.apply(on, minutes)
    }

    /** Ends first launch; the app opens and this step isn't shown again. */
    fun finish() = viewModelScope.launch { settings.setOnboardingCompleted(true) }
}
