package cn.youshu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.time.*

val pine = Color(0xff284a3b)
val mint = Color(0xffbfe3bd)
val paper = Color(0xfffffefa)
val light =
    lightColorScheme(
        primary = pine,
        onPrimary = paper,
        background = Color(0xfff5f4ef),
        surface = paper,
        onSurface = Color(0xff202c26),
        onSurfaceVariant = Color(0xff626e65),
        secondaryContainer = Color(0xffe5ecdf),
        outlineVariant = Color(0xffe6e8df),
        surfaceContainerHigh = paper,
        surfaceContainerLow = paper,
        secondary = Color(0xff257153),
    )
val night =
    darkColorScheme(
        primary = mint,
        onPrimary = pine,
        background = Color(0xff19211e),
        surface = Color(0xff232d29),
        onSurface = Color(0xffe9eee7),
        onSurfaceVariant = Color(0xffacbab1),
        secondaryContainer = Color(0xff354b40),
        outlineVariant = Color(0xff36423c),
        surfaceContainerHigh = Color(0xff232d29),
        surfaceContainerLow = Color(0xff232d29),
        secondary = mint,
    )
val c
    @Composable get() = MaterialTheme.colorScheme
val muted
    @Composable get() = c.onSurfaceVariant
val ink
    @Composable get() = c.onSurface
val icons = Icons.Outlined
val round = RoundedCornerShape(16.dp)
val full = Modifier.fillMaxWidth()

@Composable
fun T(
    s: String,
    size: Int = 16,
    color: Color = ink,
    bold: Boolean = false,
    m: Modifier = Modifier,
) {
    Text(
        s,
        m,
        color,
        fontSize = size.sp,
        lineHeight = (size * 1.35).sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        style = TextStyle(fontFeatureSettings = "tnum"),
    )
}

@Composable fun Gap(n: Int = 16) = Spacer(Modifier.size(n.dp))

@Composable
fun Line(modifier: Modifier = Modifier, body: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, content = body)

@Composable
fun Sheet(m: Modifier = full, bg: Color = c.surface, body: @Composable ColumnScope.() -> Unit) =
    Column(
        m.clip(RoundedCornerShape(22.dp))
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        content = body,
    )

@Composable
fun Action(label: String, click: () -> Unit) {
    Button(click, full.heightIn(min = 56.dp), shape = round) { T(label, 17, c.onPrimary, true) }
}

@Composable
fun Tool(icon: ImageVector, label: String, click: () -> Unit) {
    IconButton(click) { Icon(icon, label, tint = c.primary) }
}

@Composable
fun Switcher(labels: List<String>, index: Int, nav: Boolean = false, change: (Int) -> Unit) {
    Line(
        full
            .clip(if (nav) RectangleShape else round)
            .background(if (nav) c.surface else c.outlineVariant)
            .padding(if (nav) 10.dp else 4.dp)
    ) {
        labels.forEachIndexed { i, s ->
            val active = i == index
            val bg by
                androidx.compose.animation.animateColorAsState(
                    if (active) {
                        if (nav) c.secondaryContainer else c.surface
                    } else Color.Transparent,
                    label = "选择",
                )
            val tint = if (active) c.primary else muted
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Row(
                    (if (nav) Modifier.widthIn(min = 112.dp) else full)
                        .clip(RoundedCornerShape(if (nav) 32.dp else 13.dp))
                        .background(bg)
                        .clickable { change(i) }
                        .heightIn(min = 44.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (nav) {
                        Icon(if (i == 0) icons.Edit else icons.BarChart, null, tint = tint)
                        Gap(8)
                    }
                    T(s, 15, tint, active)
                }
            }
        }
    }
}

@Composable
fun Choice(icon: ImageVector, label: String, value: String = "", tap: () -> Unit) {
    Line(full.clickable(onClick = tap).heightIn(min = 60.dp)) {
        Icon(icon, null, tint = c.primary, modifier = Modifier.size(21.dp))
        Gap(12)
        T(label)
        Gap(8)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { T(value, 15, muted) }
        Gap(4)
        Icon(icons.ChevronRight, null, tint = muted, modifier = Modifier.size(18.dp))
    }
}

@Composable fun Rule() = HorizontalDivider(color = c.outlineVariant)

@Composable
fun Header(title: String = "", back: () -> Unit = {}, settings: () -> Unit = {}) {
    Line(
        full.padding(start = if (title == "") 20.dp else 6.dp, end = 10.dp).heightIn(min = 60.dp)
    ) {
        if (title == "") {
            Image(
                painterResourceCompat(),
                null,
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(pine),
            )
            Gap(10)
            T("有数", 20, c.primary, true)
            Spacer(Modifier.weight(1f))
            Tool(icons.Settings, "设置", settings)
        } else {
            Tool(icons.ArrowBackIosNew, "返回", back)
            T(title, 20, ink, true)
        }
    }
}

@Composable
private fun painterResourceCompat() = androidx.compose.ui.res.painterResource(R.drawable.mark)

@Composable
fun LedgerSwitch(checked: Boolean, change: ((Boolean) -> Unit)?) {
    Switch(
        checked,
        change,
        colors =
            SwitchDefaults.colors(
                uncheckedTrackColor = c.outlineVariant,
                uncheckedBorderColor = c.outlineVariant,
                uncheckedThumbColor = muted,
                checkedTrackColor = c.primary,
                checkedThumbColor = c.onPrimary,
            ),
    )
}
