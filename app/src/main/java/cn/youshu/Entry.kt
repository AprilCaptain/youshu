package cn.youshu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun EntryFields(
    type: Int,
    amount: String,
    category: String,
    date: LocalDate,
    note: String,
    setType: (Int) -> Unit,
    setAmount: (String) -> Unit,
    choose: () -> Unit,
    pick: () -> Unit,
    setNote: (String) -> Unit,
) {
    Switcher(kinds, type - 1) { setType(it + 1) }
    Gap()
    Sheet {
        Gap(8)
        T("金额（元）", 13, muted)
        Line(full.heightIn(min = 84.dp)) {
            T("¥", 32, c.primary, true)
            Gap(12)
            BasicTextField(
                amount,
                setAmount,
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                textStyle =
                    TextStyle(
                        color = ink,
                        fontSize = (if (amount.length > 9) 26 else 46).sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                cursorBrush = SolidColor(c.primary),
                decorationBox = { inner ->
                    Box {
                        if (amount.isEmpty()) T("0.00", 46, muted.copy(alpha = .64f))
                        inner()
                    }
                },
            )
        }
        Rule()
        Choice(icons.GridView, if (type == 1) "用途" else "来源", category.ifBlank { "请选择分类" }, choose)
        Rule()
        Choice(
            icons.CalendarToday,
            "日期",
            if (date == LocalDate.now()) "今天  ·  ${date.monthValue}月${date.dayOfMonth}日"
            else date.zh(),
            pick,
        )
        Rule()
        Line(full.heightIn(min = 60.dp)) {
            Icon(Icons.AutoMirrored.Outlined.Notes, null, Modifier.size(21.dp), tint = c.primary)
            Gap(12)
            T("备注")
            Gap(16)
            BasicTextField(
                note,
                setNote,
                Modifier.weight(1f),
                textStyle =
                    TextStyle(
                        color = ink,
                        fontSize = 15.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    ),
                cursorBrush = SolidColor(c.primary),
                maxLines = 4,
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (note.isEmpty()) T("选填", 15, muted)
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun LedgerOverview(lifetime: Totals, daily: Totals, compact: Boolean) {
    var detail by rememberSaveable { mutableStateOf(false) }
    val balance = lifetime.balance.money()
    Column(
        full
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .clickable { detail = true }
            .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 14.dp)
    ) {
        Line {
            T("累计结余", 15, ink, true)
            Gap(5)
            Icon(icons.Info, null, Modifier.size(16.dp), tint = muted)
            Gap(8)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                T(
                    "¥ $balance",
                    when {
                        balance.length > 13 -> 15
                        compact || balance.length > 9 -> 19
                        else -> 24
                    },
                    c.primary,
                    true,
                )
            }
        }
        Gap(if (compact) 6 else 12)
        Rule()
        Gap(if (compact) 6 else 12)
        Line {
            listOf(daily.out, daily.inc).forEachIndexed { i, total ->
                if (i == 1) {
                    Box(Modifier.size(1.dp, 16.dp).background(c.outlineVariant))
                    Gap(12)
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    T("今日" + kinds[i], 12, muted)
                    Gap(6)
                    T("¥ ${total.money()}", 14, if (i == 1) c.secondary else ink, true)
                }
            }
        }
    }
    if (detail)
        AlertDialog(
            onDismissRequest = { detail = false },
            title = { T("累计结余", 20, ink, true) },
            text = {
                Column {
                    T("¥ $balance", if (balance.length > 12) 18 else 28, c.primary, true)
                    Gap(16)
                    Rule()
                    Gap(12)
                    listOf("累计收入" to lifetime.inc, "累计支出" to lifetime.out).forEach { (name, value)
                        ->
                        Line {
                            T(name, 15, muted)
                            Gap(8)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                T("¥ ${value.money()}", 16, ink, true)
                            }
                        }
                        Gap(8)
                    }
                    Gap(8)
                    T("累计结余 = 全部已记收入 − 全部已记支出。只计算账本中的记录，不代表银行账户余额。", 14, muted)
                }
            },
            confirmButton = { TextButton({ detail = false }) { T("知道了", 15, c.primary, true) } },
        )
}

@Composable
private fun PairTotals(out: String, inc: String) {
    Line {
        listOf(out, inc).forEachIndexed { i, v ->
            if (i == 1) {
                Box(Modifier.size(1.dp, 32.dp).background(paper.copy(.25f)))
                Gap(20)
            }
            Column(Modifier.weight(1f)) {
                T("总" + kinds[i], 13, Color(0xffd8e4db))
                Gap(4)
                T("¥ $v", if (v.length > 10) 14 else 19, if (i == 0) paper else mint, true)
            }
        }
    }
}

@Composable
fun Summary(balance: String, out: String, inc: String, stats: String) {
    Sheet(bg = pine) {
        Gap(6)
        T("收支结余（元）", 13, Color(0xffd8e4db))
        T(balance, if (balance.length > 13) 22 else 34, paper, true)
        Gap()
        PairTotals(out, inc)
        Gap()
        HorizontalDivider(color = paper.copy(.18f))
        Gap(10)
        T(stats, 13, paper)
        Gap(4)
    }
}

@Composable
fun Options(
    theme: Int,
    locked: Boolean,
    autoCategory: Boolean,
    setAutoCategory: (Boolean) -> Unit,
    appearance: (Int) -> Unit,
    open: (String) -> Unit,
) {
    Sheet {
        Choice(icons.Category, "分类管理") { open("分类管理") }
        Rule()
        Line(
            full
                .toggleable(
                    value = autoCategory,
                    role = Role.Switch,
                    onValueChange = setAutoCategory,
                )
                .padding(vertical = 10.dp)
        ) {
            Icon(icons.AutoAwesomeMotion, null, Modifier.size(21.dp), tint = c.primary)
            Gap(12)
            Column(Modifier.weight(1f)) {
                T("默认填充分类")
                Gap(3)
                T("收支各取首个已启用的分类", 12, muted)
            }
            Gap(8)
            LedgerSwitch(autoCategory, null)
        }
        Rule()
        Choice(icons.FileDownload, "导出账单", "CSV") { open("导出账单") }
        Rule()
        Choice(icons.Folder, "备份与恢复") { open("备份与恢复") }
    }
    Gap()
    Sheet {
        Gap(6)
        T("外观主题", 16, ink, true)
        Gap(12)
        Switcher(themes, theme, change = appearance)
        Gap(8)
        Choice(icons.Lock, "应用锁", if (locked) "已开启" else "已关闭") { open("应用锁") }
        Rule()
        UpdateChoice()
        Rule()
        Choice(icons.Info, "隐私与关于", "v${BuildConfig.VERSION_NAME}") { open("隐私与关于") }
    }
}

@Composable
fun Entry(vm: State, s: Screen, b: Bill?, finish: () -> Unit) {
    var type by rememberSaveable { mutableIntStateOf(b?.type ?: 1) }
    var amount by rememberSaveable { mutableStateOf(b?.amount?.money() ?: "") }
    var cat by rememberSaveable { mutableLongStateOf(b?.cat ?: 0) }
    var editedDate by rememberSaveable { mutableStateOf(b?.date) }
    val day = if (b == null) vm.entryDate ?: s.today else editedDate ?: b.date
    var note by rememberSaveable { mutableStateOf(b?.note ?: "") }
    var panel by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val selected =
        if (b == null && cat == 0L && s.autoCategory)
            s.cats.firstOrNull { it.type == type && it.enabled }
        else s.cats.find { it.id == cat && it.type == type && (it.enabled || b?.cat == it.id) }
    val scroll = rememberScrollState()
    val config = LocalConfiguration.current
    val compact = config.screenHeightDp < 800 || config.fontScale > 1.15f
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val wide = config.screenWidthDp > config.screenHeightDp && config.screenWidthDp >= 560
    @Composable
    fun Form(modifier: Modifier) {
        Column(modifier.verticalScroll(scroll)) {
            Gap(if (wide) 4 else 12)
            EntryFields(
                type,
                amount,
                selected?.name ?: "",
                day,
                note,
                {
                    if (it != type) {
                        type = it
                        cat = 0
                    }
                },
                {
                    if (it.matches(Regex("[0-9]{0,12}(\\.[0-9]{0,2})?"))) amount = it
                    else vm.tell("最多 12 位整数和 2 位小数")
                },
                {
                    focus.clearFocus()
                    panel = "分类"
                },
                {
                    focus.clearFocus()
                    panel = "日期"
                },
                { if (it.length <= 4096) note = it else vm.tell("备注最多 4096 字") },
            )
        }
    }
    @Composable
    fun Controls() {
        Gap(12)
        Action(if (b == null) "保存" else "保存修改") {
            val v = cents(amount)
            when {
                v == null -> vm.tell("请填写大于零的有效金额")
                selected == null -> vm.tell("请选择分类")
                day > LocalDate.now() -> vm.tell("请选择今天或更早日期")
                else -> {
                    focus.clearFocus()
                    val bill =
                        Bill(
                            b?.id ?: 0,
                            type,
                            v,
                            selected.id,
                            day,
                            note,
                            b?.created ?: System.currentTimeMillis(),
                        )
                    vm.load(
                        done = {
                            type = 1
                            amount = ""
                            cat = 0
                            note = ""
                            vm.tell(if (b == null) "已保存" else "已修改")
                            finish()
                        }
                    ) {
                        save(bill)
                    }
                }
            }
        }
        if (b == null) {
            if (!keyboard) {
                Gap(if (compact) 10 else 18)
                LedgerOverview(s.lifetime, s.daily, compact)
            }
        } else TextButton({ panel = "删除" }, full) { T("删除账单", 16, c.error) }
        Gap(12)
    }
    val frame = Modifier.fillMaxSize().padding(horizontal = 20.dp)
    if (wide)
        Row(frame) {
            Form(Modifier.weight(1.6f))
            Gap(20)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Controls() }
        }
    else
        Column(frame) {
            Form(full.weight(1f, false))
            Controls()
        }
    when (panel) {
        "分类" ->
            CategoryPanel(s.cats.filter { it.type == type && it.enabled }, { panel = "" }) {
                cat = it.id
                panel = ""
            }
        "日期" ->
            DatePanel(day, 0, { panel = "" }) {
                if (it > LocalDate.now()) vm.tell("不能选择未来日期")
                else {
                    if (b == null) vm.entryDate = it.takeUnless { d -> d == LocalDate.now() }
                    else editedDate = it
                    panel = ""
                }
            }
        "删除" ->
            Confirm("删除这笔账单？", "删除后无法撤销。", "删除", { panel = "" }) {
                vm.load(
                    done = {
                        finish()
                        vm.tell("已删除")
                    }
                ) {
                    remove(b!!.id)
                }
            }
    }
}
