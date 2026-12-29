package cn.youshu

import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.*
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
import androidx.core.view.WindowCompat
import java.time.*

class MainActivity : ComponentActivity() {
    val vm by viewModels<State>()
    private val prefs by lazy { getSharedPreferences("device", MODE_PRIVATE) }
    var protected by mutableStateOf(false)
    var closed by mutableStateOf(true)
    private var prompt: CancellationSignal? = null
    private var auto = true

    override fun onCreate(state: android.os.Bundle?) {
        super.onCreate(state)
        protected = prefs.getBoolean("lock", false)
        closed = protected
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        if (protected) secure(true)
        setContent {
            val s by vm.screen.collectAsState()
            val nightMode =
                when (s?.theme) {
                    1 -> false
                    2 -> true
                    else -> isSystemInDarkTheme()
                }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !nightMode
                    isAppearanceLightNavigationBars = !nightMode
                }
            }
            MaterialTheme(colorScheme = if (nightMode) night else light) {
                Box(
                    Modifier.fillMaxSize().background(c.background).safeDrawingPadding(),
                    contentAlignment = Alignment.Center,
                ) {
                    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                    if (closed)
                        Column(full.padding(32.dp)) {
                            T("有数", 28, c.primary, true)
                            Gap()
                            Action("验证身份") { authenticate() }
                        }
                    else if (s != null)
                        holder.SaveableStateProvider("home") {
                            Home(vm, s!!, protected) { authenticate(!protected) }
                        }
                    else if (vm.failed) Button({ vm.load() }) { Text("重新打开账本") }
                    if (vm.busy) LinearProgressIndicator(full.align(Alignment.TopCenter))
                }
            }
        }
    }

    private fun secure(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStop() {
        if (protected && !isChangingConfigurations) {
            closed = true
            auto = true
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (closed && auto) {
            auto = false
            authenticate()
        }
    }

    private fun authenticate(toggle: Boolean? = null) {
        if (prompt != null) return
        val mask =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (
            getSystemService(BiometricManager::class.java).canAuthenticate(mask) !=
                BiometricManager.BIOMETRIC_SUCCESS
        ) {
            vm.tell("请先设置设备锁屏密码或强生物识别")
            return
        }
        val signal = CancellationSignal()
        prompt = signal
        BiometricPrompt.Builder(this)
            .setTitle("有数 · 验证身份")
            .setAllowedAuthenticators(mask)
            .build()
            .authenticate(
                signal,
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult
                    ) {
                        prompt = null
                        if (toggle != null) {
                            if (!prefs.edit().putBoolean("lock", toggle).commit()) {
                                vm.tell("无法更新应用锁")
                                return
                            }
                            protected = toggle
                            secure(toggle)
                        }
                        closed = false
                        auto = false
                    }

                    override fun onAuthenticationError(code: Int, msg: CharSequence) {
                        prompt = null
                        vm.tell("验证未完成")
                    }
                },
            )
    }

    override fun onDestroy() {
        prompt?.cancel()
        super.onDestroy()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Home(vm: State, s: Screen, locked: Boolean, lock: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("") }
    var edit by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(page, s.bills) {
        if (page == "账单详情" && s.bills.none { it.id == edit }) page = ""
    }
    val store = key(vm.reset) { androidx.compose.runtime.saveable.rememberSaveableStateHolder() }
    fun back() {
        if (vm.busy) return
        if (page == "备份与恢复") {
            vm.preview = null
            vm.secret = ""
        }
        page =
            when (page) {
                "设置",
                "账单详情" -> ""
                else -> "设置"
            }
    }
    BackHandler(page.isNotEmpty()) { back() }
    Column(Modifier.fillMaxSize()) {
        if (!WindowInsets.isImeVisible || LocalConfiguration.current.screenHeightDp >= 500)
            Header(page, { back() }, { if (!vm.busy) page = "设置" })
        Box(full.weight(1f)) {
            key(vm.reset) {
                store.SaveableStateProvider("${page.ifEmpty{tab.toString()}}") {
                    when (page) {
                        "" ->
                            if (tab == 0) Entry(vm, s, null) {}
                            else
                                Query(vm, s) {
                                    store.removeState("账单详情")
                                    edit = it
                                    page = "账单详情"
                                }
                        "账单详情" ->
                            s.bills
                                .find { it.id == edit }
                                ?.let { b -> key(edit) { Entry(vm, s, b) { page = "" } } }
                        "分类管理" -> Manage(vm, s)
                        "设置" ->
                            Column(full.verticalScroll(rememberScrollState()).padding(20.dp)) {
                                Options(
                                    s.theme,
                                    locked,
                                    s.autoCategory,
                                    { vm.load { setAutoCategory(it) } },
                                    { vm.load { theme(it) } },
                                ) {
                                    if (it == "应用锁") lock() else page = it
                                }
                            }
                        else ->
                            Files(vm, s, page) {
                                page = ""
                                tab = 0
                            }
                    }
                }
            }
        }
        if (page == "" && !WindowInsets.isImeVisible)
            Switcher(listOf("记账", "统计"), tab, true) { if (!vm.busy) tab = it }
    }
}
