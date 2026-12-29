package cn.youshu

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

val defaultNames = "餐饮 交通 购物 居住 日用 医疗 娱乐 通讯 学习 人情 宠物 其他支出 工资 奖金 兼职 投资收益 红包礼金 其他收入".split(" ")
const val MAX_CENTS = 99999999999999L
val firstDay: LocalDate = LocalDate.of(1, 1, 1)
val lastDay: LocalDate = LocalDate.of(9999, 12, 31)

fun cents(s: String): Long? {
    if (!s.matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?"))) return null
    return BigDecimal(s).movePointRight(2).longValueExact().takeIf { it > 0 }
}

fun Long.money(): String = BigDecimal.valueOf(this, 2).toPlainString()

fun Long.percent(total: Long) =
    toBigDecimal()
        .movePointRight(2)
        .divide(total.toBigDecimal(), 1, RoundingMode.HALF_UP)
        .toPlainString() + "%"

data class Cat(
    val id: Long,
    val type: Int,
    val name: String,
    val icon: Int,
    val order: Int,
    val enabled: Boolean = true,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    val used: Boolean = false,
)

data class Bill(
    val id: Long,
    val type: Int,
    val amount: Long,
    val cat: Long,
    val date: LocalDate,
    val note: String,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
)

data class Book(
    val cats: List<Cat>,
    val bills: List<Bill>,
    val theme: Int,
    val time: Long = System.currentTimeMillis(),
    val autoCategory: Boolean = false,
)

data class Totals(val out: Long = 0, val inc: Long = 0, val count: Int = 0) {
    val balance
        get() = inc - out

    fun average(days: Int) =
        if (days <= 0) "—"
        else
            BigDecimal.valueOf(out, 2)
                .divide(days.toBigDecimal(), 2, RoundingMode.HALF_UP)
                .toPlainString()
}

data class Period(val mode: Int = 0, val day: LocalDate = LocalDate.now()) {
    val start =
        when (mode) {
            1 -> day.minusDays(day.dayOfWeek.value - 1L)
            2 -> day.withDayOfMonth(1)
            3 -> day.withDayOfYear(1)
            else -> day
        }
    val end =
        when (mode) {
            1 -> minOf(lastDay, start.plusDays(6))
            2 -> start.withDayOfMonth(start.lengthOfMonth())
            3 -> start.withDayOfYear(start.lengthOfYear())
            else -> start
        }

    fun days(today: LocalDate) =
        if (today < start) 0 else ChronoUnit.DAYS.between(start, minOf(end, today)).toInt() + 1

    fun move(n: Long) =
        copy(day = (if (n > 0) end.plusDays(1) else start.minusDays(1)).coerceIn(firstDay, lastDay))

    val title
        get() =
            when (mode) {
                1 ->
                    "${start.toString().replace("-","/")} – ${end.toString().let{if(start.year==end.year)it.drop(5) else it}.replace("-","/")}"
                2 -> "${day.year}年${day.monthValue}月"
                3 -> "${day.year}年"
                else -> day.zh()
            }
}

val kinds = listOf("支出", "收入")
val filters = listOf("全部") + kinds
val themes = listOf("跟随系统", "浅色", "深色")
val periods = listOf("日", "周", "月", "年")

fun LocalDate.zh() = "${year}年${monthValue}月${dayOfMonth}日"
