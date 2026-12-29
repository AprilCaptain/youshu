package cn.youshu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.text.SimpleDateFormat
import java.time.*
import java.util.*

@Composable
fun Files(vm: State, s: Screen, page: String, finish: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    var type by rememberSaveable { mutableIntStateOf(0) }
    var from by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var to by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var picking by remember { mutableIntStateOf(0) }
    val csv =
        rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
            if (uri != null)
                vm.runTask("导出失败，请检查文件位置", done = { vm.tell("已导出 CSV") }) {
                    val list = bills(from ?: firstDay, to ?: lastDay, type)
                    writeCsv(requireNotNull(resolver.openOutputStream(uri, "wt")), cats(), list)
                }
        }
    val backup =
        rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                val password = vm.secret
                vm.secret = ""
                vm.runTask("备份失败，请检查密码长度、账本大小和可用空间", done = { vm.tell("已保存加密备份") }) {
                    val data = Archive.seal(book(), password)
                    requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(data) }
                }
            }
        }
    val restore =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null) {
                val password = vm.secret
                vm.secret = ""
                var result: Book? = null
                vm.runTask("密码错误、文件损坏或格式不符", done = { vm.preview = result }) {
                    result =
                        requireNotNull(resolver.openInputStream(uri)).use {
                            Archive.open(it, password)
                        }
                }
            }
        }
    Column(full.verticalScroll(rememberScrollState()).padding(20.dp)) {
        when (page) {
            "导出账单" -> {
                Switcher(filters, type) { type = it }
                Gap()
                Sheet {
                    Choice(icons.CalendarToday, "开始日期", from?.zh() ?: "不限") { picking = 1 }
                    Rule()
                    Choice(icons.CalendarToday, "结束日期", to?.zh() ?: "不限") { picking = 2 }
                    TextButton({
                        from = null
                        to = null
                    }) {
                        T("全部日期", 15, c.primary)
                    }
                }
                Gap()
                T("CSV 文件不加密，包含账单金额与备注。请妥善选择保存位置。", 14, muted)
                Gap()
                Action("选择保存位置") {
                    if ((from ?: firstDay) > (to ?: lastDay)) vm.tell("开始日期不能晚于结束日期")
                    else if (!vm.busy) csv.launch("有数-${s.today}.csv")
                }
                if (picking != 0)
                    DatePanel((if (picking == 1) from else to) ?: s.today, 0, { picking = 0 }) {
                        if (picking == 1) from = it else to = it
                        picking = 0
                    }
            }
            "备份与恢复" -> {
                Sheet {
                    Gap(8)
                    Icon(icons.Lock, null, tint = c.primary, modifier = Modifier.size(32.dp))
                    Gap(12)
                    T("加密账本", 21, ink, true)
                    Gap(8)
                    T("包含所有账单、分类、默认填充和主题设置。应用锁仅在本机生效。请牢记密码，遗忘后无法找回。", 14, muted)
                    Gap()
                    OutlinedTextField(
                        vm.secret,
                        { vm.secret = it },
                        full,
                        singleLine = true,
                        label = { Text("备份密码 · 至少 8 位") },
                        shape = round,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    Gap()
                    fun ready(): Boolean {
                        if (vm.secret.length < 8) vm.tell("请先输入至少 8 位的备份密码")
                        return vm.secret.length >= 8 && !vm.busy
                    }
                    Action("创建加密备份") { if (ready()) backup.launch("有数-${s.today}.ysb") }
                    TextButton({ if (ready()) restore.launch(arrayOf("*/*")) }, full) {
                        T("选择备份文件恢复", 16, c.primary, true)
                    }
                }
                Gap()
                T("恢复将覆盖当前账本。覆盖前自动在本机保留一份最近的旧账本，可在这里恢复。", 14, muted)
                if (s.previous) {
                    Gap()
                    Sheet {
                        Choice(icons.History, "恢复上一次覆盖前的账本") {
                            var book: Book? = null
                            vm.runTask(done = { vm.preview = book }) { book = previous() }
                        }
                    }
                }
                vm.preview?.let { book ->
                    val stamp =
                        SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(book.time))
                    Confirm(
                        "确认覆盖当前账本？",
                        "$stamp\n${book.bills.size} 笔账单 · ${book.cats.size} 个分类\n\n将替换全部账单、分类、默认填充和主题，清空草稿。当前账本会替代上一次的安全副本。",
                        "覆盖恢复",
                        { if (!vm.busy) vm.preview = null },
                    ) {
                        vm.load(
                            Period(),
                            done = {
                                vm.preview = null
                                vm.entryDate = null
                                vm.reset++
                                finish()
                                vm.tell("恢复成功")
                            },
                        ) {
                            restore(book)
                        }
                    }
                }
            }
            else ->
                Sheet {
                    Gap(8)
                    T("有数  v${BuildConfig.VERSION_NAME}", 22, c.primary, true)
                    Gap()
                    T("账单保存在应用私有目录的 SQLite 数据库中，未单独加密。卸载或清除应用数据会丢失账本与安全副本。请提前备份。")
                    Gap()
                    T("应用锁在冷启动和进入后台后验证身份，不能替代数据库加密。请保留可用的设备锁屏凭据。")
                    Gap()
                    T("无网络权限，无广告、账号或追踪。已请求关闭系统备份与迁移，设备厂商可能另有处理。文件由你选择位置，请留意第三方文件提供方。")
                    Gap()
                    Rule()
                    Gap()
                    T("开源许可", 16, ink, true)
                    Gap(8)
                    T(
                        "AndroidX、Jetpack Compose、Material Icons、Kotlin 与 kotlinx.coroutines 采用 Apache License 2.0。",
                        14,
                        muted,
                    )
                    val ctx = LocalContext.current
                    var show by remember { mutableStateOf(false) }
                    TextButton({ show = !show }) { T("Apache License 2.0  ›", 14, c.primary) }
                    if (show)
                        T(
                            remember {
                                ctx.assets.open("Apache-2.0.txt").bufferedReader().use {
                                    it.readText()
                                }
                            },
                            12,
                            muted,
                        )
                }
        }
    }
}
