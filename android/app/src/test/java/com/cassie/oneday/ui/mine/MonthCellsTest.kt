package com.cassie.oneday.ui.mine

import java.time.DayOfWeek
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Fails if the calendar puts day 1 under the wrong weekday or drops days at the end of a month.
class MonthCellsTest {
    @Test
    fun padsTheFirstWeekForAMondayStart() {
        val cells = monthCells(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        assertNull(cells[0])
        assertEquals(1, cells[1]?.dayOfMonth)
        assertEquals(1 + 31, cells.size)
    }

    @Test
    fun padsTheFirstWeekForASundayStart() {
        val cells = monthCells(YearMonth.of(2026, 12), DayOfWeek.SUNDAY)
        assertEquals(2, cells.takeWhile { it == null }.size)
        assertEquals(31, cells.last()?.dayOfMonth)
    }

    @Test
    fun noPaddingWhenTheMonthStartsOnTheFirstDay() {
        val cells = monthCells(YearMonth.of(2026, 6), DayOfWeek.MONDAY)
        assertEquals(1, cells.first()?.dayOfMonth)
        assertEquals(30, cells.size)
    }

    @Test
    fun leapFebruaryHas29Days() {
        assertEquals(29, monthCells(YearMonth.of(2028, 2), DayOfWeek.MONDAY).count { it != null })
    }
}
