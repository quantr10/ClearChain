package com.clearchain.app.util

import android.content.Context
import android.text.format.DateFormat
import com.clearchain.app.R
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Dates and times from the server, written for the phone. The server sends times as UTC instants in .NET's
 * round-trip form ("2026-11-10T12:31:00.0000000Z"); they're shown in the phone's time zone, in 24-hour time. Plain
 * dates ("2026-11-17", pickup and expiry dates) have no time zone and are shown as they are.
 */
object DateTimeUtils {

    private const val ISO_DATE_LENGTH = 10
    private const val DISPLAY_TIME_FORMAT = "HH:mm"
    private const val SHORT_DATE_SKELETON = "MMMd"
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val HOURS_PER_DAY = 24L
    private const val DAYS_PER_WEEK = 7L

    /**
     * Writes an ISO date, or the local date of an ISO date-time, in the app language's medium form: "Nov 17, 2026"
     * or "17 thg 11, 2026". Anything else comes back as it is.
     */
    fun formatDate(isoDate: String): String {
        // Built on each call, because the default locale moves with the app's language.
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
        if (isoDate.length == ISO_DATE_LENGTH) {
            return try {
                LocalDate.parse(isoDate).format(formatter)
            } catch (_: DateTimeException) {
                isoDate
            }
        }
        return toLocal(isoDate)?.format(formatter) ?: isoDate
    }

    /**
     * Writes a day without its year, in the app language's own order: "Oct 12" in English, "12 thg 10" in Vietnamese.
     * For chart labels and other places too narrow for [formatDate].
     */
    fun formatShortDate(date: LocalDate): String {
        // Built on each call, because the default locale moves with the app's language.
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, SHORT_DATE_SKELETON)
        return date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    /** Writes the local time of an ISO date-time in 24-hour form ("19:31"). Anything else comes back as it is. */
    fun formatTime(isoDate: String): String =
        toLocal(isoDate)?.format(DateTimeFormatter.ofPattern(DISPLAY_TIME_FORMAT, Locale.getDefault())) ?: isoDate

    /**
     * How long ago an ISO date-time was ("Just now", "3 hours ago"), or its date once a week has passed. A time in
     * the future, from a clock that runs behind the server's, counts as just now.
     */
    fun getTimeAgo(context: Context, isoDate: String): String {
        val then = toLocal(isoDate)?.toInstant() ?: return isoDate
        val elapsed = Duration.between(then, Instant.now()).coerceAtLeast(Duration.ZERO)
        val minutes = elapsed.toMinutes()
        val hours = elapsed.toHours()
        val days = elapsed.toDays()
        return when {
            elapsed.seconds < SECONDS_PER_MINUTE -> context.getString(R.string.time_just_now)
            minutes < MINUTES_PER_HOUR ->
                context.resources.getQuantityString(R.plurals.time_minutes_ago, minutes.toInt(), minutes.toInt())
            hours < HOURS_PER_DAY ->
                context.resources.getQuantityString(R.plurals.time_hours_ago, hours.toInt(), hours.toInt())
            days < DAYS_PER_WEEK ->
                context.resources.getQuantityString(R.plurals.time_days_ago, days.toInt(), days.toInt())
            else -> formatDate(isoDate)
        }
    }

    /**
     * An ISO date-time in the phone's time zone: an instant ("…Z"), a time with an offset ("…+07:00"), or a time
     * with neither, taken as UTC as the server writes it. The same order `NotificationDto` reads timestamps in. Null
     * when none of them parses.
     */
    private fun toLocal(isoDate: String): ZonedDateTime? {
        val instant = runCatching { Instant.parse(isoDate) }
            .recoverCatching { OffsetDateTime.parse(isoDate).toInstant() }
            .recoverCatching { LocalDateTime.parse(isoDate).toInstant(ZoneOffset.UTC) }
            .getOrNull()
        return instant?.atZone(ZoneId.systemDefault())
    }
}
