package cn.youshu

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import org.junit.*

class IsolatedRunner : androidx.test.runner.AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, name: String, context: Context): Application =
        super.newApplication(cl, IsolatedApp::class.java.name, context)
}

class IsolatedApp : Application() {
    var run = System.nanoTime()

    override fun getDatabasePath(name: String) = super.getDatabasePath("test-$run-$name")
}

class FlowTest {
    init {
        (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                as IsolatedApp)
            .run = System.nanoTime()
    }

    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    val vm
        get() = ui.activity.vm

    val ins = InstrumentationRegistry.getInstrumentation()

    fun settle() {
        ui.waitUntil(10000) { !vm.busy && vm.screen.value != null }
        ui.waitForIdle()
    }

    fun snap(name: String) {
        settle()
        Thread.sleep(550)
        val file = File(ui.activity.filesDir, "$name.png")
        file.outputStream().use {
            ins.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    fun click(name: String) {
        ui.onAllNodesWithText(name).onFirst().performClick()
        settle()
    }

    fun back() {
        ins.sendKeyDownUpSync(4)
        settle()
    }

    fun amount(s: String) {
        ui.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(s)
        settle()
    }

    fun launchSettings() {
        ui.onNodeWithContentDescription("设置").performClick()
        settle()
    }

    @Test
    fun journey() {
        settle()
        ui.runOnIdle { check(vm.ledger.bills().isEmpty()) }
        snap("01-light")
        click("统计")
        snap("02-empty")
        click("记账")
        click("保存")
        amount("0")
        click("保存")
        Thread.sleep(4400)
        amount("36.80")
        click("用途")
        snap("03-category")
        click("餐饮")
        click("日期")
        snap("04-calendar")
        click("取消")
        ui.onNodeWithText("保存").performTouchInput { doubleClick() }
        settle()
        ui.runOnIdle { check(vm.ledger.bills().size == 1) }
        Thread.sleep(2400)
        click("收入")
        amount("680.00")
        click("来源")
        click("工资")
        snap("05-income")
        click("保存")
        settle()
        val now = LocalDate.now()
        ui.runOnIdle {
            check(vm.ledger.bills().size == 2)
            vm.load {
                save(Bill(0, 1, 650, 2, now, "地铁"))
                save(Bill(0, 1, 12900, 3, now, "运动鞋"))
                for (i in 1..340) {
                    val day = now.minusDays(i.toLong())
                    if (i % 3 != 0) save(Bill(0, 1, (i * 2679L) % 19000 + 100, i % 6 + 1L, day, ""))
                    if (i % 7 == 2) save(Bill(0, 2, (i * 711L) % 26000 + 1000, 15, day, ""))
                }
            }
        }
        settle()
        Thread.sleep(2400)
        click("统计")
        snap("06-day")
        click("周")
        snap("07-week")
        click("月")
        snap("08-month")
        click("年")
        snap("09-year")
        ui.onNodeWithContentDescription("收支柱状图").performTouchInput { click(center) }
        ui.onNodeWithText("查看 ›").performScrollTo().performClick()
        settle()
        ui.onNodeWithText("按日统计", substring = true).assertExists()
        click("年")
        click("支出")
        settle()
        ui.onNodeWithText("收入构成").assertDoesNotExist()
        click("全部")
        click("日")
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        settle()
        ui.onNodeWithText("运动鞋").performScrollTo()
        snap("10-detail-list")
        click("运动鞋")
        snap("11-edit")
        amount("66.10")
        click("保存修改")
        ui.runOnIdle { check(vm.ledger.bills().single { it.note == "运动鞋" }.amount == 6610L) }
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        click("运动鞋")
        click("删除账单")
        click("删除")
        ui.runOnIdle { check(vm.ledger.bills().none { it.note == "运动鞋" }) }
        Thread.sleep(4300)
        launchSettings()
        snap("12-settings")
        click("分类管理")
        snap("13-manage")
        back()
        click("备份与恢复")
        snap("14-backup")
        back()
        click("导出账单")
        snap("15-export")
        back()
        click("深色")
        snap("16-night-settings")
        back()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        click("月")
        snap("17-night-query")
        click("记账")
        snap("18-night")
    }

    @Test
    fun draftAndHistory() {
        settle()
        amount("57.26")
        click("用途")
        click("交通")
        ui.activityRule.scenario.recreate()
        settle()
        ui.onNodeWithText("57.26").assertExists()
        ui.onNodeWithText("交通").assertExists()
        click("日期")
        ui.onNodeWithContentDescription("上一页").performClick()
        click("1")
        click("保存")
        val day = LocalDate.now().minusMonths(1).withDayOfMonth(1)
        ui.runOnIdle { check(vm.ledger.bills(day, day).any { it.amount == 5726L }) }
        click("统计")
        click("月")
        ui.onNodeWithContentDescription("上一周期").performClick()
        settle()
        ui.onNodeWithText(Period(2, day).title, substring = true).assertExists()
        click("记账")
        click("统计")
        ui.onNodeWithText(Period(2, day).title, substring = true).assertExists()
    }

    @Test
    fun scroll() {
        settle()
        val today = LocalDate.now()
        ui.runOnIdle {
            vm.load {
                restore(
                    book().copy(bills = List(10000) { Bill(it + 1L, 1, 100, 1, today, "记录$it") })
                )
            }
        }
        settle()
        click("统计")
        val list = ui.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(9999)
        ui.waitForIdle()
        list.performTouchInput { swipeDown() }
        ui.waitForIdle()
        ui.onAllNodesWithText("记录", substring = true).onFirst().assertExists()
    }

    @Test
    fun repeatedEntryDate() {
        settle()
        ui.onNodeWithText("记一笔").assertDoesNotExist()
        ui.onNodeWithText("查询").assertDoesNotExist()
        val previous = LocalDate.now().minusMonths(1).withDayOfMonth(1)
        click("日期")
        ui.onNodeWithContentDescription("上一页").performClick()
        click("1")
        fun add(income: Boolean) {
            if (income) click("收入")
            amount("12.30")
            click(if (income) "来源" else "用途")
            click(if (income) "工资" else "餐饮")
            click("保存")
        }
        add(false)
        click("统计")
        click("记账")
        ui.activityRule.scenario.recreate()
        settle()
        ui.onNodeWithText(previous.zh()).assertExists()
        add(true)
        ui.runOnIdle {
            check(vm.ledger.bills(previous, previous).map { it.type }.sorted() == listOf(1, 2))
        }
        click("日期")
        click("2")
        add(false)
        add(false)
        ui.runOnIdle {
            val second = previous.plusDays(1)
            check(vm.ledger.bills(second, second).size == 2)
        }
        click("日期")
        click("回到今天")
        add(true)
        ui.runOnIdle {
            check(vm.entryDate == null)
            check(vm.ledger.totals(Period()).inc == 1230L)
        }
    }

    @Test
    fun groupedDetails() {
        settle()
        val day = LocalDate.now()
        ui.runOnIdle {
            vm.load {
                save(Bill(0, 1, 150, 1, day, "早餐"))
                save(Bill(0, 1, 230, 1, day, "午餐"))
                save(Bill(0, 2, 550, 13, day, "工资入账"))
                for (i in 1..4) save(Bill(0, 1, 110L * i, 2, day.minusDays(i.toLong()), "通勤$i"))
            }
        }
        settle()
        click("统计")
        val list = ui.onNode(hasScrollToIndexAction())
        fun inspect(key: String, photo: Boolean = false) {
            val tag = "group:$key"
            list.performScrollToNode(hasTestTag(tag))
            val header = ui.onNodeWithTag(tag)
            header.assert(
                SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                    "已折叠",
                )
            )
            ui.onNodeWithText("早餐").assertDoesNotExist()
            if (photo) snap("27-closed")
            header.performClick()
            list.performScrollToNode(hasText("早餐"))
            ui.onNodeWithText("早餐").assertIsDisplayed()
            if (photo) snap("28-expanded")
            header.performScrollTo().performClick()
            ui.onNodeWithText("早餐").assertDoesNotExist()
        }
        for (mode in 1..3) {
            list.performScrollToIndex(0)
            click(periods[mode])
            if (mode == 3) {
                inspect(day.toString().take(7))
                ui.onNodeWithText("按日期").performScrollTo().performClick()
            }
            inspect(day.toString(), mode == 2)
            ui.onNodeWithText("按分类").performScrollTo().performClick()
            inspect("1")
        }
    }

    @Test
    fun updateConfirmation() {
        settle()
        launchSettings()
        click("检查更新")
        ui.onNodeWithText("当前版本  v${BuildConfig.VERSION_NAME}").assertExists()
        ui.onNodeWithText("打开 GitHub").assertExists()
        snap("29-update")
        click("取消")
        ui.onNodeWithText("打开 GitHub").assertDoesNotExist()
    }

    @Test
    fun categoryDefaults() {
        settle()
        ui.onNodeWithText("请选择分类").assertExists()
        ui.onNodeWithText("记一笔").assertDoesNotExist()
        launchSettings()
        click("默认填充分类")
        snap("36-enabled")
        click("分类管理")
        ui.onAllNodesWithContentDescription("下移").onFirst().performClick()
        settle()
        ui.onNodeWithText("交通").assertIsDisplayed()
        ui.onNodeWithText("默认").assertIsDisplayed()
        snap("37-default")
        back()
        back()
        ui.onNodeWithText("交通").assertExists()
        click("用途")
        click("餐饮")
        amount("9.80")
        click("保存")
        ui.runOnIdle { check(vm.ledger.bills().single().cat == 1L) }
        ui.onNodeWithText("交通").assertExists()
        click("收入")
        ui.onNodeWithText("工资").assertExists()
        amount("100")
        click("保存")
        ui.runOnIdle { check(vm.ledger.bills().any { it.cat == 13L && it.amount == 10000L }) }
        ui.onNodeWithText("交通").assertExists()
        ui.runOnIdle { vm.load { change(cats().single { it.id == 2L }.copy(enabled = false)) } }
        settle()
        ui.onNodeWithText("餐饮").assertExists()
        ui.runOnIdle {
            vm.load { cats().filter { it.type == 1 }.forEach { change(it.copy(enabled = false)) } }
        }
        settle()
        ui.onNodeWithText("请选择分类").assertExists()
        launchSettings()
        click("默认填充分类")
        back()
        click("收入")
        ui.onNodeWithText("请选择分类").assertExists()
    }

    @Test
    fun balanceIncludesHistory() {
        settle()
        val now = LocalDate.now()
        ui.runOnIdle {
            vm.load {
                save(Bill(0, 1, 3560, 1, now, "午餐"))
                save(Bill(0, 2, 68000, 13, now, ""))
                save(Bill(0, 2, 320000, 13, now.minusYears(1), ""))
                save(Bill(0, 1, 12100, 2, now.minusMonths(2), ""))
                setAutoCategory(true)
            }
        }
        settle()
        ui.onNodeWithText("¥ 3723.40").assertIsDisplayed()
        ui.onNodeWithText("¥ 35.60").assertIsDisplayed()
        ui.onNodeWithText("¥ 680.00").assertIsDisplayed()
        snap("38-balance")
        click("累计结余")
        ui.onNodeWithText("¥ 3880.00").assertExists()
        ui.onNodeWithText("¥ 156.60").assertExists()
        snap("39-calculation")
        click("知道了")
        click("统计")
        click("年")
        click("记账")
        ui.onNodeWithText("¥ 3723.40").assertExists()
        launchSettings()
        click("深色")
        back()
        snap("40-night-balance")
    }
}
