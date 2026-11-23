package com.clearchain.app.util

import android.content.Context
import com.clearchain.app.R
import java.text.SimpleDateFormat
import java.time.DateTimeException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateTimeUtils {

    private const val ISO_8601_FORMAT = "yyyy-MM-dd'T'HH:mm:ss"
    private const val ISO_DATE_LENGTH = 10
    private const val DISPLAY_TIME_FORMAT = "hh:mm a"
    private const val DISPLAY_DATETIME_FORMAT = "MMM dd, yyyy 'at' hh:mm a"

    /**
     * Writes an ISO date, or the date of an ISO date-time, in the app language's medium form: "Nov 17, 2026"
     * or "17 thg 11, 2026". Anything else comes back as it is.
     */
    fun formatDate(isoDate: String): String {
        return try {
            // Built on each call, because the default locale moves with the app's language.
            val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
            LocalDate.parse(isoDate.take(ISO_DATE_LENGTH)).format(formatter)
        } catch (_: DateTimeException) {
            isoDate
        }
    }

    fun formatTime(isoDate: String): String {
        return try {
            val date = SimpleDateFormat(ISO_8601_FORMAT, Locale.getDefault()).parse(isoDate)
            SimpleDateFormat(DISPLAY_TIME_FORMAT, Locale.getDefault()).format(date ?: Date())
        } catch (_: Exception) {
            isoDate
        }
    }

    fun formatDateTime(isoDate: String): String {
        return try {
            val date = SimpleDateFormat(ISO_8601_FORMAT, Locale.getDefault()).parse(isoDate)
            SimpleDateFormat(DISPLAY_DATETIME_FORMAT, Locale.getDefault()).format(date ?: Date())
        } catch (e: Exception) {
            isoDate
        }
    }

    fun getTimeAgo(context: Context, isoDate: String): String {
        return try {
            val date = SimpleDateFormat(ISO_8601_FORMAT, Locale.getDefault()).parse(isoDate)
            val now = Date()
            val diff = now.time - (date?.time ?: 0)

            val seconds = TimeUnit.MILLISECONDS.toSeconds(diff)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(diff).toInt()
            val hours = TimeUnit.MILLISECONDS.toHours(diff).toInt()
            val days = TimeUnit.MILLISECONDS.toDays(diff).toInt()

            when {
                seconds < 60 -> context.getString(R.string.time_just_now)
                minutes < 60 -> context.resources.getQuantityString(R.plurals.time_minutes_ago, minutes, minutes)
                hours < 24 -> context.resources.getQuantityString(R.plurals.time_hours_ago, hours, hours)
                days < 7 -> context.resources.getQuantityString(R.plurals.time_days_ago, days, days)
                else -> formatDate(isoDate)
            }
        } catch (e: Exception) {
            isoDate
        }
    }
}
