package cn.youshu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import java.time.*

val glyphs =
    listOf(
        icons.Restaurant,
        icons.DirectionsBus,
        icons.ShoppingBag,
        icons.Home,
        icons.LocalMall,
        icons.LocalHospital,
        icons.SportsEsports,
        icons.PhoneAndroid,
        Icons.AutoMirrored.Outlined.MenuBook,
        icons.People,
        icons.Pets,
        icons.MoreHoriz,
        icons.Work,
        icons.EmojiEvents,
        icons.Schedule,
        Icons.AutoMirrored.Outlined.TrendingUp,
        icons.CardGiftcard,
        icons.Wallet,
    )

@Composable
fun Emblem(icon: Int) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(c.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyphs[icon], null, Modifier.size(22.dp), tint = c.primary)
    }
}

@Composable
fun Confirm(title: String, message: String, yes: String, close: () -> Unit, accept: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { T(title, 20, ink, true) },
        text = { T(message, 15, muted) },
        confirmButton = { TextButton(accept) { T(yes, 16, c.error, true) } },
        dismissButton = { TextButton(close) { T("取消") } },
    )
}

@Composable
fun Grid(count: Int, columns: Int, cell: @Composable (Int) -> Unit) {
    repeat((count + columns - 1) / columns) { r ->
        Line {
            repeat(columns) { i ->
                val pos = r * columns + i
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (pos < count) cell(pos)
                }
            }
        }
    }
}

@Composable
fun DatePanel(initial: LocalDate, mode: Int, close: () -> Unit, select: (LocalDate) -> Unit) {
    var date by rememberSaveable { mutableStateOf(initial) }
    var level by rememberSaveable { mutableIntStateOf(if (mode >= 2) mode else 0) }
    val month = date.withDayOfMonth(1)
    Dialog(close) {
        Sheet(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Line {
                fun shift(n: Long) {
                    date =
                        (when (level) {
                                3 -> date.plusYears(n * 12)
                                2 -> date.plusYears(n)
                                else -> date.plusMonths(n)
                            })
                            .coerceIn(firstDay, lastDay)
                }
                Tool(icons.ChevronLeft, "上一页") { shift(-1) }
                Box(
                    Modifier.weight(1f)
                        .clickable { level = if (level == 0) 2 else 3 }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    T(
                        when (level) {
                            3 -> "选择年份"
                            2 -> "${date.year}年 ›"
                            else -> "${date.year}年 ${date.monthValue}月 ›"
                        },
                        16,
                        c.primary,
                        true,
                    )
                }
                Tool(icons.ChevronRight, "下一页") { shift(1) }
            }
            @Composable
            fun cell(label: String, active: Boolean, action: () -> Unit) {
                Box(
                    full
                        .heightIn(min = 44.dp)
                        .clip(round)
                        .background(if (active) c.secondaryContainer else Color.Transparent)
                        .clickable(onClick = action),
                    contentAlignment = Alignment.Center,
                ) {
                    T(label, 14, if (active) c.primary else ink, active)
                }
            }
            when (level) {
                3 ->
                    Grid(12, 3) { i ->
                        val y = ((date.year - 1) / 12) * 12 + i + 1
                        if (y <= 9999)
                            cell(y.toString(), y == date.year) {
                                date = date.withYear(y)
                                if (mode == 3) select(date) else level = 2
                            }
                    }
                2 ->
                    Grid(12, 3) { i ->
                        cell("${i+1}月", date.monthValue == i + 1) {
                            date = date.withMonth(i + 1)
                            if (mode == 2) select(date) else level = 0
                        }
                    }
                else -> {
                    Grid(7, 7) { T("一二三四五六日"[it].toString(), 12, muted) }
                    val offset = month.dayOfWeek.value - 1
                    Grid(month.lengthOfMonth() + offset, 7) { i ->
                        val n = i - offset + 1
                        if (n > 0)
                            cell(n.toString(), month.withDayOfMonth(n) == initial) {
                                select(month.withDayOfMonth(n))
                            }
                    }
                }
            }
            Rule()
            Line {
                TextButton(close) { T("取消", 15, muted) }
                Spacer(Modifier.weight(1f))
                TextButton({ select(LocalDate.now()) }) { T("回到今天", 15, c.primary, true) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPanel(cats: List<Cat>, close: () -> Unit, pick: (Cat) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
    ) {
        Column(full.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            T("选择分类", 22, ink, true)
            Gap()
            if (cats.isEmpty()) T("暂无可用分类，请在设置中启用")
            Grid(cats.size, 4) { i ->
                val a = cats[i]
                Column(
                    full.clickable { pick(a) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Emblem(a.icon)
                    Gap(6)
                    T(a.name, 14)
                }
            }
            Gap(24)
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            Gap(28)
        }
    }
}

@Composable
fun Manage(vm: State, s: Screen) {
    var t by rememberSaveable { mutableIntStateOf(0) }
    val cats = s.cats.filter { it.type == t + 1 }
    val defaultId = if (s.autoCategory) cats.firstOrNull { it.enabled }?.id else null
    var selected by remember { mutableStateOf<Cat?>(null) }
    Column(full.padding(horizontal = 20.dp)) {
        Switcher(kinds, t) { t = it }
        TextButton({ selected = Cat(0, t + 1, "", 11, (cats.maxOfOrNull { it.order } ?: 0) + 1) }) {
            T("＋ 新建分类", 16, c.primary, true)
        }
        val listState = key(t) { rememberLazyListState() }
        LazyColumn(
            full.clip(round).background(c.surface).padding(horizontal = 12.dp),
            state = listState,
        ) {
            // Anchor by position so moving the first category never hides its replacement.
            itemsIndexed(cats) { i, a ->
                Line(full.heightIn(min = 64.dp)) {
                    Line(Modifier.weight(1f).clickable { selected = a }.padding(vertical = 8.dp)) {
                        Emblem(a.icon)
                        Gap(10)
                        Column {
                            T(a.name, 15, if (a.enabled) ink else muted)
                            if (a.id == defaultId) T("默认", 12, c.secondary, true)
                        }
                    }
                    if (i > 0)
                        Tool(icons.KeyboardArrowUp, "上移") { vm.load { swap(a, cats[i - 1]) } }
                    if (i < cats.lastIndex)
                        Tool(icons.KeyboardArrowDown, "下移") { vm.load { swap(a, cats[i + 1]) } }
                    LedgerSwitch(a.enabled, { vm.load { change(a.copy(enabled = it)) } })
                }
                Rule()
            }
        }
    }
    selected?.let { a ->
        var name by rememberSaveable { mutableStateOf(a.name) }
        var icon by rememberSaveable { mutableIntStateOf(a.icon) }
        var deleting by remember { mutableStateOf(false) }
        Dialog({ selected = null }) {
            Sheet(full.verticalScroll(rememberScrollState())) {
                T(if (a.id == 0L) "新建分类" else "编辑分类", 20, ink, true)
                OutlinedTextField(
                    name,
                    { if (it.length <= 20) name = it },
                    full,
                    singleLine = true,
                    label = { Text("名称") },
                )
                Gap()
                Grid(glyphs.size, 6) { i ->
                    IconButton(
                        { icon = i },
                        Modifier.background(
                            if (icon == i) c.secondaryContainer else Color.Transparent,
                            CircleShape,
                        ),
                    ) {
                        Icon(glyphs[i], "图标${i+1}", tint = c.primary)
                    }
                }
                Gap()
                Action("保存分类") {
                    if (name.isBlank()) vm.tell("请填写名称")
                    else
                        vm.load(done = { selected = null }) {
                            change(a.copy(name = name.trim(), icon = icon))
                        }
                }
                if (a.id > 18 && !a.used) TextButton({ deleting = true }) { T("删除分类", 15, c.error) }
            }
        }
        if (deleting)
            Confirm("删除分类？", a.name, "删除", { deleting = false }) {
                vm.load(done = { selected = null }) { drop(a.id) }
            }
    }
}
