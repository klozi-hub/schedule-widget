package com.klozi.rozklad

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Відкривається при додаванні віджета (і при довгому натисканні → «Налаштувати»). */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val kind = Widgets.kindOf(this, id)
        setContent {
            AppTheme {
                ConfigScreen(id, kind) {
                    Widgets.update(this, AppWidgetManager.getInstance(this), id, kind)
                    Widgets.scheduleNext(this)
                    val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    setResult(Activity.RESULT_OK, result)
                    finish()
                }
            }
        }
    }
}

@Composable
fun ConfigScreen(id: Int, kind: WidgetKind, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val schedule = remember { Store.loadSchedule(ctx) }
    var theme by remember { mutableStateOf(Store.loadTheme(ctx, id)) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Налаштування віджета", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Обери вигляд саме для цього віджета. Розклад і дзвінки редагуються в додатку.",
                style = MaterialTheme.typography.bodyMedium
            )
            ThemeEditor(theme, schedule, { theme = it }, listOf(kind))
            Button(
                onClick = {
                    Store.saveTheme(ctx, id, theme)
                    onDone()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Готово") }
            Row(Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        Store.removeTheme(ctx, id)
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Використати загальну тему з додатка") }
            }
        }
    }
}
