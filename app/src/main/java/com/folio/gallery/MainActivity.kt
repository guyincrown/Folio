package com.folio.gallery

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.folio.gallery.data.Access
import com.folio.gallery.ui.components.PermissionActions
import com.folio.gallery.ui.nav.FolioRoot
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.Permissions
import com.folio.gallery.ui.vm.VaultViewModel

/** FragmentActivity (a ComponentActivity subclass) because BiometricPrompt needs it. All UI lives in Compose screens. */
class MainActivity : FragmentActivity() {
    private val vm: LibraryViewModel by viewModels()
    private val vaultVm: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        DiscordPresence.initialize(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) { DiscordPresence.pumpCallbacks(); delay(100) }
            }
        }
        enableEdgeToEdge()
        setContent {
            var deniedBefore by rememberSaveable { mutableStateOf(false) }
            var autoAsked by rememberSaveable { mutableStateOf(false) }
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                vm.refreshAccess()
                if (Permissions.current(this@MainActivity) == Access.Denied) deniedBefore = true
            }
            val actions = remember(deniedBefore) {
                PermissionActions(
                    request = { launcher.launch(Permissions.required()) },
                    openSettings = {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                    },
                    deniedBefore = deniedBefore,
                )
            }

            // Re-check access every time the app comes back, so revocation in system settings is picked up.
            val owner = LocalLifecycleOwner.current
            DisposableEffect(owner) {
                val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refreshAccess() }
                owner.lifecycle.addObserver(obs)
                onDispose { owner.lifecycle.removeObserver(obs) }
            }
            LaunchedEffect(Unit) {
                if (!autoAsked && Permissions.current(this@MainActivity) == Access.Denied) { autoAsked = true; actions.request() }
            }

            FolioRoot(vm, vaultVm, actions)
        }
    }

    /** The private album locks whenever Folio leaves the foreground. */
    override fun onResume() {
        super.onResume()
        DiscordPresence.onForeground(this)
    }

    override fun onStop() {
        DiscordPresence.onBackground()
        super.onStop()
        vaultVm.lock()
    }

    override fun onDestroy() {
        if (isFinishing) DiscordPresence.shutdown()
        super.onDestroy()
    }
}
