package com.yashlok.ytbyyashlok.ui.screens.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yashlok.ytbyyashlok.data.auth.YouTubeSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class YouTubeSessionViewModel @Inject constructor(
    private val sessionManager: YouTubeSessionManager,
) : ViewModel() {
    val state = sessionManager.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = sessionManager.state.value,
    )

    fun importSession(cookie: String, onError: (String) -> Unit, onSuccess: () -> Unit) {
        viewModelScope.launch {
            sessionManager.import(cookie)
                .onSuccess { onSuccess() }
                .onFailure { onError(it.message.orEmpty()) }
        }
    }

    fun signOut() {
        viewModelScope.launch { sessionManager.signOut() }
    }
}
