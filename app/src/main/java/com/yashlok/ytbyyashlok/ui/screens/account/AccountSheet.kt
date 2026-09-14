package com.yashlok.ytbyyashlok.ui.screens.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.yashlok.ytbyyashlok.R
import com.yashlok.ytbyyashlok.data.local.AccountPreferences
import kotlinx.coroutines.launch

/**
 * Bottom sheet shown when the user taps their account avatar in the top bar.
 *
 * Shows name, email, handle, and avatar when signed in.
 * Provides a "Sign out" button that clears both in-memory and persisted auth state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    accountPreferences: AccountPreferences,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onOpenSync: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val name by accountPreferences.accountName.collectAsStateWithLifecycle(null)
    val email by accountPreferences.accountEmail.collectAsStateWithLifecycle(null)
    val handle by accountPreferences.accountHandle.collectAsStateWithLifecycle(null)
    val avatarUrl by accountPreferences.accountAvatarUrl.collectAsStateWithLifecycle(null)
    val isLoggedIn by accountPreferences.isLoggedIn.collectAsStateWithLifecycle(false)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            if (isLoggedIn) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 12.dp),
                ) {
                    if (avatarUrl != null) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = stringResource(R.string.account_avatar_cd),
                            modifier =
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = stringResource(R.string.account_avatar_cd),
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.width(16.dp))

                    Column {
                        if (!name.isNullOrBlank()) {
                            Text(
                                text = name!!,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (!email.isNullOrBlank()) {
                            Text(
                                text = email!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!handle.isNullOrBlank()) {
                            Text(
                                text = handle!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider()

                if (onOpenSync != null) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onOpenSync()
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.account_sync_button))
                    }
                }

                TextButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSignOut()
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.account_sign_out))
                }
            } else {
                TextButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSignIn()
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.account_sign_in))
                }
            }
        }
    }
}
