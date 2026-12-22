// StatPeriod.kt

package com.sovia.music.constants

import com.sovia.music.ui.screens.OptionStats
import java.time.ZonedDateTime

enum class StatPeriod {
    WEEK_1,
    MONTH_1,
    MONTH_3,
    MONTH_6,
    YEAR_1,
    ALL,
    ;

    fun toTimeMillis(): Long =
        when (this) {
            WEEK_1 ->
                ZonedDateTime
                    .now()
                    .minusWeeks(1)
                    .toInstant()
                    .toEpochMilli()

            MONTH_1 ->
                ZonedDateTime
                    .now()
                    .minusMonths(1)
                    .toInstant()
                    .toEpochMilli()

            MONTH_3 ->
                ZonedDateTime
                    .now()
                    .minusMonths(3)
                    .toInstant()
                    .toEpochMilli()

            MONTH_6 ->
                ZonedDateTime
                    .now()
                    .minusMonths(6)
                    .toInstant()
                    .toEpochMilli()

            YEAR_1 ->
                ZonedDateTime
                    .now()
                    .minusMonths(12)
                    .toInstant()
                    .toEpochMilli()

            ALL -> 0
        }
}

fun statToPeriod(
    selection: OptionStats,
    test: Int,
): Long =
    when (selection) {
        OptionStats.WEEKS -> {
            ZonedDateTime
                .now()
                .minusWeeks(test.coerceAtLeast(0).toLong())
                .minusDays(1)
                .toInstant()
                .toEpochMilli()
        }

        OptionStats.MONTHS -> {
            ZonedDateTime
                .now()
                .withDayOfMonth(1)
                .minusMonths(test.coerceAtLeast(0).toLong())
                .toInstant()
                .toEpochMilli()
        }

        OptionStats.YEARS -> {
            ZonedDateTime
                .now()
                .withDayOfMonth(1)
                .withMonth(1)
                .minusYears(test.coerceAtLeast(0).toLong())
                .toInstant().toEpochMilli()
        }

        OptionStats.CONTINUOUS -> {
            val index = test.coerceIn(0, StatPeriod.entries.lastIndex)
            StatPeriod.entries[index].toTimeMillis()
        }
    }
