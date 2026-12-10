package com.folio.gallery.ui.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.folio.gallery.container
import com.folio.gallery.data.MediaFile
import com.folio.gallery.data.db.VaultEntity
import com.folio.gallery.data.vault.ImportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The private album is locked every time the app process starts and whenever the app leaves the foreground. */
class VaultViewModel(app: Application) : AndroidViewModel(app) {
    val repo = app.container.vault

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    val items: StateFlow<List<VaultEntity>> =
        repo.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun markUnlocked() { _unlocked.value = true }

    fun lock() {
        _unlocked.value = false
        repo.clearCaches()
    }

    suspend fun import(items: List<MediaFile>): ImportResult = repo.import(items)

    fun restore(list: List<VaultEntity>, onDone: (ok: Int, failed: Int) -> Unit) = viewModelScope.launch {
        var ok = 0
        list.forEach { if (repo.restore(it)) ok++ }
        onDone(ok, list.size - ok)
    }

    fun delete(list: List<VaultEntity>, onDone: () -> Unit) = viewModelScope.launch {
        list.forEach { repo.delete(it) }
        onDone()
    }
}
