package com.autospanish.app.notifications

import android.app.Application
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class ReminderSchedulerTest {

    @Test
    fun `computeNextTriggerMillis schedules same day when target time is in the future`() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MAY, 10, 8, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val next = ReminderScheduler.computeNextTriggerMillis(hour = 9, minute = 30, nowMillis = now, timeZone = tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = next }
        assertEquals(10, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertTrue(next > now)
    }

    @Test
    fun `computeNextTriggerMillis rolls forward to next day when target time already passed`() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MAY, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val next = ReminderScheduler.computeNextTriggerMillis(hour = 9, minute = 0, nowMillis = now, timeZone = tz)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = next }
        assertEquals(11, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
    }

    @Test
    fun `isAllowedAction accepts only boot completed and daily reminder intents`() {
        assertTrue(ReminderReceiver.isAllowedAction(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(ReminderReceiver.isAllowedAction(ReminderScheduler.ACTION_DAILY_REMINDER))
        assertEquals(false, ReminderReceiver.isAllowedAction(null))
        assertEquals(false, ReminderReceiver.isAllowedAction("com.example.SPOOFED_ACTION"))
    }
}
