package com.klozi.rozklad

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color as AColor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFFD32F2F),
            secondary = Color(0xFFB71C1C),
            background = Color(0xFFFFFBFA),
            surface = Color(0xFFFFFBFA)
        ),
        content = content
    )
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var schedule by remember { mutableStateOf(Store.loadSchedule(ctx)) }
    var theme by remember { mutableStateOf(Store.loadTheme(ctx, null)) }

    // оновлюємо віджети з невеликою затримкою, щоб не малювати на кожну літеру
    LaunchedEffect(schedule, theme) {
        delay(700)
        Widgets.updateAll(ctx)
    }

    val tabs = listOf("📅" to "Розклад", "🔔" to "Дзвінки", "🎨" to "Вигляд", "🧩" to "Віджети")

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(t.first) },
                        label = { Text(t.second) }
                    )
                }
            }
        }
    ) { pad ->
        val mod = Modifier
            .fillMaxSize()
            .padding(pad)
            .imePadding()
        when (tab) {
            0 -> ScheduleTab(schedule, {
                schedule = it
                Store.saveSchedule(ctx, it)
            }, mod)
            1 -> BellsTab(schedule, {
                schedule = it
                Store.saveSchedule(ctx, it)
            }, mod)
            2 -> AppearanceTab(theme, schedule, {
                theme = it
                Store.saveTheme(ctx, null, it)
            }, mod)
            else -> WidgetsTab(mod)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleTab(sd: ScheduleData, onChange: (ScheduleData) -> Unit, modifier: Modifier) {
    val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1
    var day by remember { mutableIntStateOf(if (today == 0 || today == 6) 1 else today) }
    val order = listOf(1, 2, 3, 4, 5, 6, 0)
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Розклад уроків", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in order) {
                FilterChip(
                    selected = day == d,
                    onClick = { day = d },
                    label = { Text(Logic.DAYS_SHORT[d]) }
                )
            }
        }
        Text(Logic.DAYS[day], style = MaterialTheme.typography.titleMedium)
        val names = sd.days[day]
        if (names.isEmpty()) {
            Text("У цей день уроків немає (вихідний). Натисни «Додати урок».", style = MaterialTheme.typography.bodyMedium)
        }
        names.forEachIndexed { i, n ->
            val bell = sd.bells.getOrNull(i)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.padding(end = 8.dp), fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = n,
                    onValueChange = { onChange(sd.setLesson(day, i, it)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = {
                        Text(
                            if (bell != null) Logic.fmt(bell.start) + " – " + Logic.fmt(bell.end)
                            else "немає дзвінка — додай у вкладці «Дзвінки»"
                        )
                    }
                )
                TextButton(onClick = { onChange(sd.removeLesson(day, i)) }) { Text("✕") }
            }
        }
        Button(onClick = { onChange(sd.addLesson(day)) }, modifier = Modifier.fillMaxWidth()) {
            Text("+ Додати урок")
        }
        OutlinedButton(
            onClick = { onChange(sd.copy(days = sd.days.mapIndexed { d, l -> if (d == day) emptyList() else l })) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Очистити цей день") }
        OutlinedButton(
            onClick = { onChange(ScheduleData.empty().copy(bells = sd.bells)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Очистити весь розклад") }
    }
}

@Composable
fun BellsTab(sd: ScheduleData, onChange: (ScheduleData) -> Unit, modifier: Modifier) {
    val ctx = LocalContext.current
    fun pick(init: Int, done: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> done(h * 60 + m) }, init / 60, init % 60, true).show()
    }
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Дзвінки", style = MaterialTheme.typography.headlineSmall)
        Text("Натисни на час, щоб змінити.", style = MaterialTheme.typography.bodyMedium)
        sd.bells.forEachIndexed { i, b ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${i + 1} урок", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { pick(b.start) { v -> onChange(sd.setBell(i, b.copy(start = v))) } }) {
                    Text(Logic.fmt(b.start))
                }
                Text("–")
                OutlinedButton(onClick = { pick(b.end) { v -> onChange(sd.setBell(i, b.copy(end = v))) } }) {
                    Text(Logic.fmt(b.end))
                }
                TextButton(onClick = { onChange(sd.removeBell(i)) }) { Text("✕") }
            }
        }
        Button(onClick = { onChange(sd.addBell()) }, modifier = Modifier.fillMaxWidth()) { Text("+ Додати дзвінок") }
        OutlinedButton(
            onClick = { onChange(sd.copy(bells = ScheduleData.defaultBells())) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Скинути до шкільних (45 хв)") }
    }
}

@Composable
fun AppearanceTab(theme: WidgetTheme, sd: ScheduleData, onChange: (WidgetTheme) -> Unit, modifier: Modifier) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Вигляд віджетів", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Це загальна тема. Кожен віджет можна налаштувати окремо: довго натисни на віджеті → «Налаштувати».",
            style = MaterialTheme.typography.bodyMedium
        )
        ThemeEditor(theme, sd, onChange, listOf(WidgetKind.LARGE, WidgetKind.SMALL, WidgetKind.STRIP))
    }
}

@Composable
fun ThemeEditor(theme: WidgetTheme, sd: ScheduleData, onChange: (WidgetTheme) -> Unit, kinds: List<WidgetKind>) {
    val tick by produceState(initialValue = 0) {
        while (true) {
            delay(15000)
            value += 1
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (k in kinds) {
            val size = when (k) {
                WidgetKind.LARGE -> Pair(880, 430)
                WidgetKind.SMALL -> Pair(440, 440)
                WidgetKind.STRIP -> Pair(880, 220)
            }
            val bmp = remember(theme, sd, tick, k) {
                Renderer.render(k, size.first, size.second, theme, sd)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF2B2B2B))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth(if (k == WidgetKind.SMALL) 0.6f else 1f)
                        .aspectRatio(size.first.toFloat() / size.second.toFloat())
                )
            }
        }

        Text("Готові теми", fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (p in PRESETS) {
                AssistChip(onClick = { onChange(p.theme) }, label = { Text(p.name) })
            }
        }

        Text("Стиль", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = theme.style == Style.GLOSS,
                onClick = { onChange(theme.copy(style = Style.GLOSS)) },
                label = { Text("Глянцевий (як іконки)") }
            )
            FilterChip(
                selected = theme.style == Style.DARK,
                onClick = { onChange(theme.copy(style = Style.DARK)) },
                label = { Text("Темний") }
            )
        }

        Text("Колір", fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in SWATCHES) {
                val sel = c == theme.accent
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(if (sel) 3.dp else 1.dp, if (sel) Color.Black else Color(0x33000000), CircleShape)
                        .clickable { onChange(theme.copy(accent = c)) }
                )
            }
        }
        val hsv = FloatArray(3)
        AColor.colorToHSV(theme.accent, hsv)
        Text("Свій відтінок")
        Slider(
            value = hsv[0],
            onValueChange = { h -> onChange(theme.copy(accent = AColor.HSVToColor(floatArrayOf(h, 0.85f, 0.9f)))) },
            valueRange = 0f..360f
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Новорічне оформлення (гірлянда, сніжинки)", Modifier.weight(1f))
            Switch(checked = theme.newYear, onCheckedChange = { onChange(theme.copy(newYear = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Показувати «До Нового року»", Modifier.weight(1f))
            Switch(checked = theme.countdown, onCheckedChange = { onChange(theme.copy(countdown = it)) })
        }
    }
}

fun pinWidget(ctx: Context, cls: Class<*>) {
    val mgr = AppWidgetManager.getInstance(ctx)
    if (mgr.isRequestPinAppWidgetSupported) {
        mgr.requestPinAppWidget(ComponentName(ctx, cls), null, null)
    } else {
        Toast.makeText(
            ctx,
            "Додай вручну: довге натискання на робочому столі → Віджети → Розклад",
            Toast.LENGTH_LONG
        ).show()
    }
}

@Composable
fun WidgetsTab(modifier: Modifier) {
    val ctx = LocalContext.current
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Віджети", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Можна додати скільки завгодно віджетів, і в кожного буде своя тема. " +
                "Після додавання відкриється вікно, де обереш вигляд."
        )
        Button(onClick = { pinWidget(ctx, LargeProvider::class.java) }, modifier = Modifier.fillMaxWidth()) {
            Text("Додати великий (4×2)")
        }
        Button(onClick = { pinWidget(ctx, SmallProvider::class.java) }, modifier = Modifier.fillMaxWidth()) {
            Text("Додати малий (2×2)")
        }
        Button(onClick = { pinWidget(ctx, StripProvider::class.java) }, modifier = Modifier.fillMaxWidth()) {
            Text("Додати смужку (4×1)")
        }
        Text("Якщо кнопка нічого не робить: довге натискання на робочому столі → Віджети → Розклад.")
        Text(
            "Щоб віджети оновлювались щохвилини, дозволь додатку роботу у фоні: " +
                "Налаштування → Додатки → Розклад → Автозапуск / Економія заряду → «Без обмежень».",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
