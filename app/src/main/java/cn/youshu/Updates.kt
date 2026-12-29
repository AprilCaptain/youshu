package cn.youshu

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext

// Keep the ledger offline. Only hand off a fixed public URL after explicit confirmation.
const val RELEASES_URL = "https://github.com/AprilCaptain/youshu/releases/latest"

@Composable
fun UpdateChoice() {
    val context = LocalContext.current
    var visible by rememberSaveable { mutableStateOf(false) }
    var unavailable by rememberSaveable { mutableStateOf(false) }
    Choice(icons.SystemUpdate, "检查更新", "GitHub") {
        visible = true
        unavailable = false
    }
    if (!visible) return
    AlertDialog(
        onDismissRequest = { visible = false },
        title = { T("检查更新", 21, ink, true) },
        text = {
            Column {
                T("当前版本  v${BuildConfig.VERSION_NAME}", 16, c.primary, true)
                Gap(12)
                T("有数不会自行联网。请在 GitHub 最新发布页核对版本。如有新版，下载 APK 并按系统提示更新。", 15, muted)
                Gap(12)
                T("更新前建议先备份。请直接覆盖安装，切勿卸载，以免丢失账本。", 15)
                if (unavailable) {
                    Gap(12)
                    T("无法打开浏览器，请复制以下地址访问。", 14, c.error)
                    SelectionContainer { T(RELEASES_URL, 14, c.primary) }
                }
            }
        },
        confirmButton = {
            TextButton({
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)))
                    visible = false
                } catch (_: ActivityNotFoundException) {
                    unavailable = true
                } catch (_: SecurityException) {
                    unavailable = true
                }
            }) {
                T("打开 GitHub", 15, c.primary, true)
            }
        },
        dismissButton = { TextButton({ visible = false }) { T("取消", 15, muted) } },
    )
}
