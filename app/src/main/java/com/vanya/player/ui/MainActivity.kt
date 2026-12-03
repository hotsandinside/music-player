package com.vanya.player.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.vanya.player.data.Importer
import com.vanya.player.data.Library
import com.vanya.player.util.plural
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AppState {
    val storageGranted = mutableStateOf(false)

    /** Файлы с цифрами вместо имени, которым нужно дать название. */
    val pendingRenames = mutableStateListOf<String>()
}

class MainActivity : ComponentActivity() {
    private val legacyPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppState.storageGranted.value = hasStorage(this)
        LookState.load()
        setContent {
            AppTheme {
                AppRoot(onRequestPermission = { requestStorage() })
            }
        }
        handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Файлы, присланные через «Поделиться → Ivory» (например, из Telegram). */
    private fun handleShare(intent: Intent?) {
        if (intent == null) return
        val uris = ArrayList<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { uris += it }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { uris += it }
            }
            else -> return
        }
        if (uris.isEmpty()) {
            val clip = intent.clipData
            if (clip != null) for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris += it }
        }
        // Чтобы при повороте экрана файл не импортировался второй раз.
        setIntent(Intent(this, MainActivity::class.java))
        if (uris.isEmpty()) return
        if (!hasStorage(this)) {
            Toast.makeText(this, "Сначала дай Ivory доступ к файлам", Toast.LENGTH_LONG).show()
            return
        }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { Importer.import(applicationContext, uris) }
            Library.rescan()
            val unnamed = result.savedPaths.filter { Library.isTelegramId(it) }
            AppState.pendingRenames.addAll(unnamed)
            if (unnamed.size == result.saved.size && unnamed.isNotEmpty()) return@launch
            val message = when {
                result.saved.size == 1 -> "Добавлено: ${result.saved[0]}"
                result.saved.size > 1 -> "Добавлено ${plural(result.saved.size, "файл", "файла", "файлов")}"
                result.skipped > 0 -> "Этот файл уже есть в Ivory"
                else -> "Не получилось сохранить файл"
            }
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val ok = hasStorage(this)
        AppState.storageGranted.value = ok
        if (ok) Library.rescan()
    }

    private fun requestStorage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName"),
                    ),
                )
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {
                }
            }
        } else {
            legacyPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    companion object {
        fun hasStorage(c: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                ContextCompat.checkSelfPermission(c, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
            }
    }
}
