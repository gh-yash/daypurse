package bizappz.daypurse.ui.setup

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import bizappz.daypurse.data.db.AppDatabase
import bizappz.daypurse.data.model.ActivityKind
import bizappz.daypurse.data.settings.SettingsRepository
import bizappz.daypurse.domain.TodayProvider
import bizappz.daypurse.domain.activity.ActivityLog
import bizappz.daypurse.domain.budget.BudgetEngine
import bizappz.daypurse.reminder.ReminderScheduler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** First launch: budget setup, then the optional features, then the app. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FirstLaunchTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var log: ActivityLog
    private lateinit var settings: SettingsRepository
    private lateinit var engine: BudgetEngine

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries().addCallback(AppDatabase.SeedCallback).build()
        log = ActivityLog(db)
        settings = SettingsRepository(context, log)
        engine = BudgetEngine(db, log)
        runBlocking { settings.clear() }
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun settingsHistory() = log.observe(0, setOf(ActivityKind.SETTINGS), "").first()

    @Test
    fun savingTheFirstBudgetLeavesTheFeaturesStepToShow() = runBlocking {
        val vm = BudgetSetupViewModel(engine, settings, TodayProvider(), budgetId = null, createNew = false)
        while (!vm.loaded) delay(10)
        vm.update { it.copy(amountText = "15000", currencyCode = "INR") }
        val saved = CompletableDeferred<Long>()
        vm.save(saved::complete)
        saved.await()

        assertNotNull(engine.primaryBudget.first())
        val s = settings.settings.first()
        assertEquals("INR", s.currencyCode)
        assertFalse(s.onboardingCompleted)
    }

    @Test
    fun choicesAreSavedButOnlyLaterChangesReachTheHistory() = runBlocking {
        val vm = FeatureIntroViewModel(settings, ReminderScheduler(context))
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))

        vm.setReminder(true, 20 * 60).join()
        vm.setPayments(context, true).join()
        assertEquals(1, alarms.scheduledAlarms.size)
        vm.finish().join()

        val s = settings.settings.first()
        assertTrue(s.reminderEnabled && s.paymentsEnabled && s.onboardingCompleted)
        assertEquals(20 * 60, s.reminderMinutes)
        assertEquals(0, settingsHistory().size)

        vm.setReminder(false, 20 * 60).join()
        assertEquals(0, alarms.scheduledAlarms.size)
        assertEquals("false", settingsHistory().single().detail)
    }

    @Test
    fun skippingTurnsNothingOn() = runBlocking {
        FeatureIntroViewModel(settings, ReminderScheduler(context)).finish().join()
        val s = settings.settings.first()
        assertTrue(s.onboardingCompleted)
        assertFalse(s.reminderEnabled || s.paymentsEnabled)
    }
}
