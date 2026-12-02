package com.dimple.journal.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 所有「天」一律用 [LocalDate.toEpochDay] 的民用日序。
 * 禁止 unixtime / 86400：那是 UTC 日序，东八区会整体差一天。
 */
object Clock {
    val zone: ZoneId get() = ZoneId.systemDefault()

    fun now(): Long = System.currentTimeMillis()

    fun todayEpochDay(): Long = LocalDate.now(zone).toEpochDay()

    fun epochDayOf(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun dateOf(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun startOfDayMillis(epochDay: Long): Long =
        dateOf(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    fun millisUntilNextDay(now: Long = System.currentTimeMillis()): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val next = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return (next - now).coerceAtLeast(1_000L)
    }

    /** 12.02 */
    fun monthDotDay(epochDay: Long): String {
        val d = dateOf(epochDay)
        return "%02d.%02d".format(Locale.US, d.monthValue, d.dayOfMonth)
    }

    /** 12月2日 */
    fun monthDayCn(epochDay: Long): String {
        val d = dateOf(epochDay)
        return "${d.monthValue}月${d.dayOfMonth}日"
    }

    /** 2026年12月 */
    fun yearMonthCn(epochDay: Long): String {
        val d = dateOf(epochDay)
        return "${d.year}年${d.monthValue}月"
    }

    fun weekdayCn(epochDay: Long): String {
        val w = dateOf(epochDay).dayOfWeek.value
        return WEEKDAYS[w - 1]
    }

    /** 14:05 */
    fun hourMinute(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(zone)
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))

    fun monthName(month: Int): String = "${month}月"

    private val WEEKDAYS = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
}
