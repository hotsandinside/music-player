package com.vanya.player.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vanya.player.BuildConfig
import com.vanya.player.data.Library
import com.vanya.player.model.LibraryState
import com.vanya.player.util.plural
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun InfoCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun openAppSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

private fun openXiaomiAutostart(context: Context) {
    try {
        context.startActivity(
            Intent().setComponent(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
        openAppSettings(context)
    }
}

@Composable
fun MoreScreen(lib: LibraryState, nav: Nav) {
    val context = LocalContext.current
    val scanning by Library.scanning.collectAsState()
    val lastScan by Library.lastScan.collectAsState()
    val musicMs = lib.music.sumOf { it.durationMs }
    val booksMs = lib.books.sumOf { it.totalMs }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("Ещё", "Библиотека и подсказки", scanning) }

        item {
            InfoCard(Icons.Rounded.LibraryMusic, "Библиотека") {
                Body("Музыка: ${plural(lib.music.size, "трек", "трека", "треков")} · ${musicMs / 3_600_000} ч")
                Body("Аудиокниги: ${plural(lib.books.size, "книга", "книги", "книг")} · ${booksMs / 3_600_000} ч")
                if (lastScan > 0) {
                    val time = SimpleDateFormat("d MMMM, HH:mm", Locale.forLanguageTag("ru")).format(Date(lastScan))
                    Body("Последний поиск файлов: $time")
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { Library.rescan() }, enabled = !scanning, shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (scanning) "Ищу…" else "Найти новые файлы")
                }
                Spacer(Modifier.height(4.dp))
                Body("Плеер и сам проверяет новые файлы каждый раз, когда ты его открываешь.")
            }
        }

        item {
            InfoCard(Icons.Rounded.BatteryChargingFull, "Чтобы Xiaomi не выключал музыку") {
                Body("HyperOS любит усыплять приложения в фоне. Один раз настрой:")
                Spacer(Modifier.height(6.dp))
                Body("1. Автозапуск — включить.")
                Body("2. Контроль активности (батарея) — «Нет ограничений».")
                Body("3. В списке открытых приложений потяни карточку «Ivory» вниз — появится замочек.")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { openXiaomiAutostart(context) }, shape = RoundedCornerShape(16.dp)) {
                        Text("Автозапуск")
                    }
                    OutlinedButton(onClick = { openAppSettings(context) }, shape = RoundedCornerShape(16.dp)) {
                        Text("Настройки приложения")
                    }
                }
            }
        }

        item {
            InfoCard(Icons.AutoMirrored.Rounded.Send, "Файлы из Telegram") {
                Body("Лучший способ: нажми ⋮ у трека или книги в Telegram → «Поделиться» → Ivory. Файл сохранится в папку Music/Ivory с тем же названием, что в Telegram, и сразу появится в плеере.")
                Spacer(Modifier.height(6.dp))
                Body("Если сохранять через «Сохранить в музыку», Telegram часто даёт файлу имя из цифр. Такой трек можно переименовать: зажми его → «Переименовать».")
            }
        }

        item {
            InfoCard(Icons.Rounded.Headphones, "Как делятся музыка и книги") {
                Body("В «Аудиокниги» сами попадают файлы длиннее 20 минут, формат .m4b и всё из папок со словами «книги», «аудиокниги» или «audiobook». Папка с главами — это одна книга.")
                Spacer(Modifier.height(6.dp))
                Body("Ошибся? Свайпни трек влево или зажми его и выбери «Перенести». Плеер запомнит.")
            }
        }

        item {
            Surface(
                onClick = { nav.open(Sub.Hidden) },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("Скрытые файлы (${lib.hidden.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Ivory ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
