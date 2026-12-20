package app.mashhad.player.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.mashhad.player.MashhadApplication
import app.mashhad.player.data.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val permission: Boolean = false,
    val denied: Boolean = false,
    val loading: Boolean = true,
    val videos: List<VideoItem> = emptyList(),
    val positions: Map<Long, Long> = emptyMap(),
    val query: String = "",
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MashhadApplication

    private val _state = MutableStateFlow(LibraryUiState(permission = app.library.hasPermission()))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private var observeJob: Job? = null

    init {
        start()
    }

    fun start() {
        observeJob?.cancel()
        val granted = app.library.hasPermission()
        _state.update { it.copy(permission = granted, loading = granted) }
        if (!granted) return
        observeJob = viewModelScope.launch {
            app.library.videos().collect { videos ->
                val positions = app.playback.positions()
                _state.update { it.copy(videos = videos, positions = positions, loading = false) }
            }
        }
    }

    fun onPermissionResult() {
        _state.update { it.copy(denied = !app.library.hasPermission()) }
        start()
    }

    fun onResume() {
        if (app.library.hasPermission() && !_state.value.permission) {
            start()
            return
        }
        viewModelScope.launch {
            val positions = app.playback.positions()
            _state.update { it.copy(positions = positions) }
        }
    }

    fun setQuery(text: String) {
        _state.update { it.copy(query = text) }
    }

    fun refresh() = start()
}
