package com.yashlok.ytbyyashlok.ui.screens.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yashlok.ytbyyashlok.data.auth.AccountSyncManager
import com.yashlok.ytbyyashlok.data.auth.AccountSyncState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountSyncViewModel @Inject constructor(
    private val accountSyncManager: AccountSyncManager,
) : ViewModel() {
    val syncState: StateFlow<AccountSyncState> = accountSyncManager.syncState

    fun startSync() {
        viewModelScope.launch {
            accountSyncManager.syncAll()
        }
    }
}
