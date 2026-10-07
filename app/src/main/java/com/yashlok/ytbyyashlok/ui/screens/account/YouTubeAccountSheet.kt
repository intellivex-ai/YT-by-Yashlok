package com.yashlok.ytbyyashlok.ui.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.yashlok.ytbyyashlok.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeAccountSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: YouTubeSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var cookie by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val connectionError = stringResource(R.string.youtube_account_connect_failed)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.youtube_account_title), style = MaterialTheme.typography.titleLarge)
            if (state.isSignedIn) {
                val profile = state.profile ?: return@Column
                Row(verticalAlignment = Alignment.CenterVertically) {
                    profile.avatarUrl?.let { avatar ->
                        AsyncImage(
                            model = avatar,
                            contentDescription = null,
                            modifier = Modifier.height(48.dp).width(48.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(profile.name, style = MaterialTheme.typography.titleMedium)
                        profile.email?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        profile.handle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                HorizontalDivider()
                TextButton(onClick = viewModel::signOut, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Icon(Icons.Outlined.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.youtube_account_sign_out))
                }
            } else {
                Text(
                    text = stringResource(R.string.youtube_account_cookie_explanation),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.youtube_account_cookie_label)) },
                    supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    visualTransformation = VisualTransformation.None,
                    minLines = 4,
                )
                Button(
                    onClick = {
                        viewModel.importSession(
                            cookie = cookie,
                            onError = { error = it.ifBlank { connectionError } },
                            onSuccess = onDismiss,
                        )
                    },
                    enabled = cookie.isNotBlank() && !state.isRestoring,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.youtube_account_connect))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
