package com.yashlok.ytbyyashlok.ui.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yashlok.ytbyyashlok.R
import com.yashlok.ytbyyashlok.data.auth.SyncStep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSyncScreen(
    onBackClick: () -> Unit,
    viewModel: AccountSyncViewModel = hiltViewModel(),
) {
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_sync_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.account_sync_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (syncState.isSyncing) {
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SyncItemCard(
                        icon = Icons.Default.Subscriptions,
                        title = stringResource(R.string.account_sync_subscriptions),
                        count = syncState.subscriptionsCount,
                        isActive = syncState.step == SyncStep.SUBSCRIPTIONS,
                        isDone = syncState.step.ordinal > SyncStep.SUBSCRIPTIONS.ordinal,
                    )
                }

                item {
                    SyncItemCard(
                        icon = Icons.Default.ThumbUp,
                        title = stringResource(R.string.account_sync_liked),
                        count = syncState.likedVideosCount,
                        isActive = syncState.step == SyncStep.LIKED_VIDEOS,
                        isDone = syncState.step.ordinal > SyncStep.LIKED_VIDEOS.ordinal,
                    )
                }

                item {
                    SyncItemCard(
                        icon = Icons.Default.WatchLater,
                        title = stringResource(R.string.account_sync_watch_later),
                        count = syncState.watchLaterCount,
                        isActive = syncState.step == SyncStep.WATCH_LATER,
                        isDone = syncState.step.ordinal > SyncStep.WATCH_LATER.ordinal,
                    )
                }

                item {
                    SyncItemCard(
                        icon = Icons.Default.PlaylistPlay,
                        title = stringResource(R.string.account_sync_playlists),
                        count = syncState.playlistsCount,
                        isActive = syncState.step == SyncStep.PLAYLISTS,
                        isDone = syncState.step.ordinal > SyncStep.PLAYLISTS.ordinal,
                    )
                }

                item {
                    SyncItemCard(
                        icon = Icons.Default.Notifications,
                        title = stringResource(R.string.account_sync_notifications),
                        count = syncState.notificationsCount,
                        isActive = syncState.step == SyncStep.NOTIFICATIONS,
                        isDone = syncState.step == SyncStep.COMPLETED,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (syncState.step == SyncStep.COMPLETED) {
                        onBackClick()
                    } else {
                        viewModel.startSync()
                    }
                },
                enabled = !syncState.isSyncing,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
            ) {
                Text(
                    text = when {
                        syncState.isSyncing -> stringResource(R.string.account_sync_importing)
                        syncState.step == SyncStep.COMPLETED -> stringResource(R.string.account_sync_done)
                        else -> stringResource(R.string.account_sync_import)
                    },
                )
            }
        }
    }
}

@Composable
private fun SyncItemCard(
    icon: ImageVector,
    title: String,
    count: Int,
    isActive: Boolean,
    isDone: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (isActive || isDone) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (count > 0) {
                    Text(
                        text = "$count items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isActive) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            } else if (isDone) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
