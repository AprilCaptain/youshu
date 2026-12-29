package cn.youshu

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.lifecycle.*
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

data class Screen(
    val p: Period,
    val today: LocalDate,
    val cats: List<Cat>,
    val totals: Totals,
    val daily: Totals,
    val lifetime: Totals,
    val autoCategory: Boolean,
    val bills: List<Bill>,
    val theme: Int,
    val previous: Boolean,
)

class State(app: Application) : AndroidViewModel(app) {
    val ledger = Ledger(app)
    val screen = MutableStateFlow<Screen?>(null)
    var busy by mutableStateOf(false)
    var preview by mutableStateOf<Book?>(null)
    var secret by mutableStateOf("")
    // Only new entries share this date. Never persist it into preferences or backups.
    var entryDate by mutableStateOf<LocalDate?>(null)
    var reset by mutableIntStateOf(0)
    var failed by mutableStateOf(false)

    init {
        load()
        viewModelScope.launch {
            while (true) {
                delay(15000)
                if (screen.value?.today != LocalDate.now() && !busy && !failed) load()
            }
        }
    }

    fun tell(s: String) = Toast.makeText(getApplication(), s, Toast.LENGTH_SHORT).show()

    fun runTask(error: String = "操作失败，请检查输入或可用空间", done: () -> Unit = {}, work: Ledger.() -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ledger.work() }
                done()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (screen.value == null) failed = true
                tell(
                    when (e) {
                        is Archive.Version -> "暂不支持此备份版本"
                        is android.database.sqlite.SQLiteConstraintException -> "名称已存在或数据不符合要求"
                        else -> error
                    }
                )
            } finally {
                busy = false
            }
        }
    }

    fun load(
        p: Period = screen.value?.p ?: Period(),
        done: () -> Unit = {},
        write: Ledger.() -> Unit = {},
    ) {
        runTask(done = done) {
            val today = LocalDate.now()
            val fresh = atomic {
                write()
                Screen(
                    p,
                    today,
                    cats(),
                    totals(p),
                    totals(Period(0, today)),
                    allTotals(),
                    autoCategory(),
                    bills(p.start, p.end),
                    theme(),
                    hasCopy(),
                )
            }
            screen.value = fresh
        }
    }

    override fun onCleared() {
        ledger.close()
    }
}
