package app.cirvue

import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.cirvue.camera.decodePhoto
import app.cirvue.capture.CaptureHolder
import app.cirvue.capture.Source
import app.cirvue.models.ModelPack
import app.cirvue.ui.AboutPage
import app.cirvue.ui.AboutPages
import app.cirvue.ui.HomeScreen
import app.cirvue.ui.parent
import app.cirvue.ui.theme.CirvueTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val app get() = application as CirvueApp
    private var isAssistant by mutableStateOf(false)

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) lifecycleScope.launch {
            runCatching { withContext(Dispatchers.IO) { decodePhoto(this@MainActivity, uri) } }.onSuccess {
                CaptureHolder.put(it, Source.Photo)
                startActivity(Intent(this@MainActivity, SearchActivity::class.java).setAction(SearchActivity.ACTION_SCREEN))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val memory = ActivityManager.MemoryInfo().also { getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        setContent {
            CirvueTheme {
                var page by rememberSaveable { mutableStateOf<AboutPage?>(null) }
                val saved = rememberSaveableStateHolder()
                BackHandler(enabled = page != null) { page = page?.parent }
                val current = page
                if (current != null) {
                    AboutPages(current) { page = it }
                } else {
                    saved.SaveableStateProvider("home") {
                        HomeScreen(
                            isAssistant = isAssistant,
                            fullVisionSupported = memory.totalMem >= ModelPack.FULL_MIN_MEMORY_BYTES,
                            settings = app.settings,
                            models = app.models,
                            onAssistantSettings = ::openAssistantSettings,
                            onCamera = {
                                startActivity(Intent(this, SearchActivity::class.java).setAction(SearchActivity.ACTION_CAMERA))
                            },
                            onChooseImage = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onDownload = { lifecycleScope.launch { app.models.download(it) } },
                            onRemove = { lifecycleScope.launch { app.models.remove(it) } },
                            onAbout = { page = AboutPage.About },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have changed the assistant in Settings.
        isAssistant = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT)
    }

    /** The assistant role cannot be requested with a dialog; the user picks it in Settings. */
    private fun openAssistantSettings() {
        for (action in listOf(Settings.ACTION_VOICE_INPUT_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) {
            try {
                startActivity(Intent(action))
                return
            } catch (_: ActivityNotFoundException) {
                // Try the next screen.
            }
        }
    }
}
