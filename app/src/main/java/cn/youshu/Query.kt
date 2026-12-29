package cn.youshu

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.time.*

data class Bucket(val day: LocalDate, val totals: Totals)

fun buckets(p: Period, rows: List<Bill>): List<Bucket> {
    val groups = rows.groupBy { if (p.mode == 3) it.date.withDayOfMonth(1) else it.date }
    return List(if (p.mode == 3) 12 else p.days(p.end)) { i ->
        val day = if (p.mode == 3) p.start.plusMonths(i.toLong()) else p.start.plusDays(i.toLong())
        val list = groups[day].orEmpty()
        Bucket(
            day,
            Totals(
                list.sumOf { if (it.type == 1) it.amount else 0L },
                list.sumOf { if (it.type == 2) it.amount else 0L },
                list.size,
            ),
        )
    }
}

@Composable
fun Trend(p: Period, rows: List<Bill>, filter: Int, jump: (Period) -> Unit) {
    val data = remember(rows, p) { buckets(p, rows) }
    val peak = data.maxOf { maxOf(it.totals.inc, it.totals.out) }.coerceAtLeast(1)
    var index by rememberSaveable(p, filter) { mutableIntStateOf(-1) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    val gold = if (c.primary == pine) Color(0xff947837) else Color(0xffddc88e)
    val green = c.secondary
    val label = muted
    val axis = c.outlineVariant
    val yearly = p.mode == 3
    Sheet {
        Line {
            T("收支趋势", 17, ink, true)
            Spacer(Modifier.weight(1f))
            if (filter != 2) T("■ 支出  ", 12, gold)
            if (filter != 1) T("■ 收入", 12, green)
            Tool(if (expanded) icons.ExpandLess else icons.ExpandMore, "折叠或展开") {
                expanded = !expanded
            }
        }
        if (expanded) {
            T("最高 ¥ ${peak.money()}   ·   按${if(yearly)"月" else "日"}统计", 12, muted)
            Gap(10)
            Canvas(
                full
                    .height(144.dp)
                    .semantics {
                        contentDescription = "收支柱状图"
                        customActions =
                            data.mapIndexed { i, point ->
                                CustomAccessibilityAction(
                                    "${point.day} 支出 ${point.totals.out.money()} 收入 ${point.totals.inc.money()}"
                                ) {
                                    index = i
                                    true
                                }
                            }
                    }
                    .pointerInput(data) {
                        detectTapGestures {
                            index = (it.x * data.size / size.width).toInt().coerceIn(data.indices)
                        }
                    }
            ) {
                val step = size.width / data.size
                val h = size.height - 26.dp.toPx()
                val paint =
                    android.graphics.Paint(1).apply {
                        color = label.toArgb()
                        textSize = 11.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                for (i in 0..2) drawLine(
                    axis,
                    Offset(0f, h * i / 2),
                    Offset(size.width, h * i / 2),
                    1.dp.toPx(),
                )
                data.forEachIndexed { i, b ->
                    val x = step * (i + .5f)
                    if (i == index)
                        drawRect(green.copy(alpha = .13f), Offset(x - step / 2, 0f), Size(step, h))
                    val width = minOf(14.dp.toPx(), step * if (filter == 0) .36f else .65f)
                    fun bar(v: Long, offset: Float, tint: Color) {
                        if (v == 0L) return
                        val height = (h * (v.toDouble() / peak)).toFloat().coerceAtLeast(2f)
                        drawRoundRect(
                            tint,
                            Offset(x + offset - width / 2, h - height),
                            Size(width, height),
                            CornerRadius(width * .24f),
                        )
                    }
                    bar(b.totals.out, if (filter == 0) -width * .61f else 0f, gold)
                    bar(b.totals.inc, if (filter == 0) width * .61f else 0f, green)
                    if (
                        data.size <= 12 && (step > 21.sp.toPx() || i % 2 == 0) ||
                            i % 5 == 0 && i < data.size - 3 ||
                            i == data.lastIndex
                    )
                        drawContext.canvas.nativeCanvas.drawText(
                            (if (yearly) b.day.monthValue else b.day.dayOfMonth).toString(),
                            x.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()),
                            size.height - 6.dp.toPx(),
                            paint,
                        )
                }
            }
            val hit = data.getOrNull(index)
            if (hit == null) T("轻触柱形查看金额", 12, muted)
            else {
                val target = Period(if (yearly) 2 else 0, hit.day)
                Line(full.clickable { jump(target) }.heightIn(min = 48.dp)) {
                    Column(Modifier.weight(1f)) {
                        T(target.title, 14, c.primary, true)
                        T(
                            listOfNotNull(
                                    if (filter != 2) "支出 ¥ ${hit.totals.out.money()}" else null,
                                    if (filter != 1) "收入 ¥ ${hit.totals.inc.money()}" else null,
                                )
                                .joinToString("   "),
                            13,
                        )
                    }
                    T("查看 ›", 14, c.primary)
                }
            }
        }
    }
}

@Composable
fun Query(vm: State, s: Screen, edit: (Long) -> Unit) {
    val p = s.p
    val mode = p.mode
    var choosing by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable(p, filter) { mutableLongStateOf(0) }
    val groupState =
        rememberSaveable(mode) {
            mutableIntStateOf(
                when (mode) {
                    0 -> 1
                    3 -> 2
                    else -> 0
                }
            )
        }
    // The lazy list must use the same grouping snapshot as its rows.
    val group = groupState.intValue
    val map = remember(s.cats) { s.cats.associateBy { it.id } }
    val rows = remember(s, filter) { s.bills.filter { filter == 0 || it.type == filter } }
    val parts =
        remember(rows) {
            rows
                .groupBy { it.cat }
                .map { (id, v) -> Triple(id, v.sumOf { it.amount }, v.size) }
                .sortedByDescending { it.second }
        }
    val groups =
        remember(rows, category, group) {
            rows
                .filter { category == 0L || category == it.cat }
                .groupBy {
                    when (group) {
                        1 -> it.cat.toString()
                        2 -> it.date.toString().take(7)
                        else -> it.date.toString()
                    }
                }
        }
    var expanded by
        rememberSaveable(p.start, mode, group, category, filter) {
            mutableStateOf<List<String>>(emptyList())
        }
    val state = rememberLazyListState()
    fun go(q: Period) {
        vm.load(q)
    }
    var lastPeriod by rememberSaveable { mutableStateOf(p.title) }
    LaunchedEffect(p) {
        if (lastPeriod != p.title) {
            state.scrollToItem(0)
            lastPeriod = p.title
        }
    }
    val compact = LocalConfiguration.current.run { screenWidthDp < 380 || fontScale > 1.15f }
    LazyColumn(
        full,
        state = state,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        item {
            Switcher(periods, mode) { if (it != mode) go(Period(it, s.today)) }
            Line {
                Tool(icons.ChevronLeft, "上一周期") { go(p.move(-1)) }
                Box(
                    Modifier.weight(1f).clickable { choosing = true }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val title =
                        if (compact && mode == 1)
                            "${p.start.monthValue}/${p.start.dayOfMonth} – ${p.end.monthValue}/${p.end.dayOfMonth}"
                        else p.title
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (compact && mode == 1)
                            T(
                                if (p.start.year == p.end.year) "${p.start.year}年"
                                else "${p.start.year}–${p.end.year}",
                                12,
                                muted,
                            )
                        T(
                            title + if (compact) "" else " ˅",
                            if (compact) 13 else if (mode == 1) 14 else 16,
                            ink,
                            true,
                        )
                    }
                }
                Tool(icons.ChevronRight, "下一周期") { go(p.move(1)) }
                TextButton({ go(Period(mode, s.today)) }, contentPadding = PaddingValues(0.dp)) {
                    T("回到" + listOf("今天", "本周", "本月", "今年")[mode], 13, c.primary)
                }
            }
            val n = p.days(s.today)
            with(s.totals) {
                Summary(
                    balance.money(),
                    out.money(),
                    inc.money(),
                    "共 $count 笔" +
                        if (mode == 0) ""
                        else "   ·   日均支出 ${if(n==0)"—" else "¥ ${average(n)}（${n}天）"}",
                )
            }
            Gap()
            Switcher(filters, filter) {
                filter = it
                category = 0
            }
            Gap()
        }
        if (rows.isEmpty())
            item {
                Column(
                    full.padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ReceiptLong,
                        null,
                        Modifier.size(48.dp),
                        tint = muted,
                    )
                    Gap()
                    T(
                        if (s.bills.isEmpty()) "这段时间还没有账单" else "这段时间没有${filters[filter]}记录",
                        16,
                        muted,
                    )
                }
            }
        else {
            if (mode != 0)
                item {
                    Trend(p, rows, filter, ::go)
                    Gap()
                }
            for (t in 1..2) {
                val total = if (t == 1) s.totals.out else s.totals.inc
                if (total == 0L || filter != 0 && filter != t) continue
                item {
                    Gap(6)
                    T(kinds[t - 1] + "构成", 18, ink, true)
                    Gap(6)
                }
                items(parts.filter { map[it.first]?.type == t }) { (id, sum, count) ->
                    val a = map.getValue(id)
                    Line(
                        full
                            .clip(round)
                            .background(
                                if (id == category) c.secondaryContainer else Color.Transparent
                            )
                            .clickable { category = if (category == id) 0 else id }
                            .padding(vertical = 10.dp)
                    ) {
                        Emblem(a.icon)
                        Gap(12)
                        Column(Modifier.weight(1f)) {
                            Line {
                                T(a.name, 15, ink, true, Modifier.weight(1f))
                                T("¥ ${sum.money()}", 15, ink, true)
                            }
                            Gap(6)
                            LinearProgressIndicator(
                                progress = { (sum.toDouble() / total).toFloat() },
                                modifier = full.height(5.dp),
                                color = if (t == 1) Color(0xffb8aa83) else c.secondary,
                                trackColor = c.outlineVariant,
                                drawStopIndicator = {},
                            )
                            Gap(4)
                            T("$count 笔   ·   ${sum.percent(total)}", 12, muted)
                        }
                    }
                }
            }
            item {
                Gap()
                T("账单明细", 19, ink, true)
                Gap(12)
                Switcher(listOf("按日期", "按分类", "按月份").take(if (mode == 3) 3 else 2), group) {
                    groupState.intValue = it
                }
                if (category != 0L)
                    TextButton({ category = 0 }) {
                        T("仅看 ${map[category]?.name}   ×  取消筛选", 14, c.primary)
                    }
            }
            groups.forEach { (key, list) ->
                val title = if (group == 1) map.getValue(list.first().cat).name else key
                val open = mode == 0 || key in expanded
                item(key = "group:$group:$key") {
                    val net =
                        remember(list) {
                            list.sumOf { if (it.type == 1) -it.amount else it.amount }
                        }
                    if (mode == 0) {
                        Gap(18)
                        T("$title   ·   ${list.size} 笔   ·   结余 ¥ ${net.money()}", 13, muted)
                    } else {
                        Gap(8)
                        Line(
                            full
                                .testTag("group:$key")
                                .clip(round)
                                .background(if (open) c.secondaryContainer else c.surface)
                                .semantics { stateDescription = if (open) "已展开" else "已折叠" }
                                .clickable(onClickLabel = if (open) "收起明细" else "展开明细") {
                                    expanded = if (open) expanded - key else expanded + key
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                T(title, 15, ink, true)
                                val kind =
                                    if (group == 1) kinds[list.first().type - 1] + " · " else ""
                                T("$kind${list.size} 笔", 12, muted)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                T("结余", 12, muted)
                                T("¥ ${net.money()}", 15, if (net > 0) c.secondary else ink, true)
                            }
                            Gap(8)
                            Icon(
                                if (open) icons.ExpandLess else icons.ExpandMore,
                                null,
                                tint = c.primary,
                            )
                        }
                    }
                }
                if (!open) return@forEach
                items(list, key = { it.id }) { b ->
                    val a = map.getValue(b.cat)
                    Line(full.clickable { edit(b.id) }.padding(vertical = 14.dp)) {
                        Emblem(a.icon)
                        Gap(10)
                        Column(Modifier.weight(1f)) {
                            T(a.name, 16, ink, true)
                            T(b.date.toString(), 12, muted)
                            if (b.note.isNotBlank()) T(b.note, 14, muted)
                        }
                        T(
                            (if (b.type == 1) "−" else "+") + b.amount.money(),
                            if (b.amount > 999999999) 13 else 17,
                            if (b.type == 1) ink else c.secondary,
                            true,
                        )
                    }
                    Rule()
                }
            }
            item { Gap(32) }
        }
    }
    if (choosing)
        DatePanel(p.day, mode, { choosing = false }) {
            choosing = false
            go(Period(mode, it))
        }
}
