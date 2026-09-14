# YouTube Account Integration — Implementation Plan

## 1. Objective

Add first-class Google/YouTube account support to **YT by Yashlok** while preserving the current anonymous playback experience.

The authenticated experience should let a user use the app as their normal YouTube account rather than creating a second local identity.

The existing project is an Android Kotlin/Jetpack Compose/Material 3 application using Media3/ExoPlayer and a native InnerTube client with a NewPipe-based extraction fallback. The repository also already has local subscriptions, local watch history, favorites/custom playlists, downloads, casting, lyrics, and an on-device recommendation engine. See `AGENTS.md` and the existing README for project constraints and current product scope.

## 2. Critical feasibility boundary

Do **not** assume that every YouTube-account feature is available through the public YouTube Data API.

The public API provides OAuth-based access to user data and supports resources such as channels, subscriptions, playlists, playlist items, ratings, videos, comments, and activities. It does **not** expose a general-purpose endpoint that simply reproduces the official YouTube Home feed or the user's notification inbox exactly as the official client does.

Therefore the implementation must use two clearly separated layers:

1. **Official Google OAuth + YouTube Data API** for account identity and supported private/account operations.
2. **Existing InnerTube/YouTube playback/data path** only where the current architecture already depends on it, with authenticated/private-session functionality treated as a separate compatibility layer rather than silently mixing credentials into anonymous requests.

Never build the feature around scraping Google cookies, extracting browser cookies, storing `SAPISID`/`__Secure-*` cookies, bypassing OAuth consent, or impersonating the official Android client. Those approaches are brittle, security-sensitive, and not an acceptable foundation for an account feature.

## 3. User requirements mapped to engineering work

### 3.1 Sign in

Requirements:
- Sign in with a Google account from inside the app.
- Correct OAuth 2.0 consent flow.
- Persist authenticated session securely.
- Restore the session after app restart.
- Refresh expired access tokens without forcing the user to log in repeatedly.
- Sign out completely and revoke/clear local account state.
- Support cancellation and partial-consent/error states.

Engineering:
- Add an `Account`/`YouTubeAccount` domain model.
- Add an OAuth credential abstraction instead of passing raw tokens through UI classes.
- Keep Google client credentials out of source-controlled secrets.
- Use Android-safe OAuth architecture suitable for native apps.
- Never persist access tokens in plain SharedPreferences or Room.
- Store the minimum required credential material in Android Keystore-backed secure storage.
- Keep account lifecycle independent from playback lifecycle.

Expected account state:
- SignedOut
- Authorizing
- SignedIn
- Refreshing
- SessionExpired
- AuthorizationRequired
- SignOutInProgress
- Error

### 3.2 Subscriptions

User requirement: all subscriptions should appear.

Implementation:
- Fetch the authenticated user's subscriptions with `subscriptions.list(mine=true)`.
- Follow `nextPageToken` until completion or until a bounded sync policy says to stop.
- Store channel IDs plus presentation metadata in the existing local subscription cache.
- Replace/merge the local anonymous subscription model carefully; do not duplicate channels.
- Expose refresh and background synchronization.
- On subscribe/unsubscribe actions, call the authorized YouTube API and update local state optimistically only when rollback is available.
- Handle private/unavailable channels and removed subscriptions gracefully.

Important distinction:
- "My subscriptions" means channels the account follows.
- "My subscribers" is a different API concept and should not be confused with the user's subscriptions.

### 3.3 Personalized Home/Feed

User requirement: feed should behave like the normal YouTube account.

This is the largest architectural gap.

The public YouTube Data API does not provide a single "give me the exact authenticated Home feed" endpoint. Do not claim exact parity unless verified experimentally against the currently supported APIs.

Implementation strategy:
- Create a `PersonalizedFeedRepository` interface.
- Keep the current on-device recommendation engine as the offline/local fallback.
- Add an authenticated feed source abstraction.
- Prefer supported first-party API data that can approximate account-aware discovery, such as subscription activity, channel activity, search, related video metadata, and other supported resources.
- If the existing InnerTube stack can provide the necessary signed-in surface without unsafe credential handling, isolate that implementation behind the same repository boundary.
- The UI must not know whether a feed item came from API, InnerTube, local recommendations, or cached data.
- Clearly define feature degradation if an exact official feed cannot be reproduced.

Acceptance criterion:
- The signed-in Home screen must materially reflect the account's subscriptions and current user signals.
- Do not label an approximation as "official YouTube Home" internally or in product copy unless verified.

### 3.4 Liked videos

User requirement: import all liked videos.

Implementation:
- Use authenticated `videos.list(myRating=like)` or the authenticated channel's liked-videos playlist when available.
- Paginate.
- Normalize video IDs into the existing local media model.
- Preserve current ordering when the API provides it.
- Sync deltas instead of clearing and re-importing the whole collection every app launch.
- Map local like/unlike actions to the authorized YouTube rating endpoint.
- Treat API quota as a first-class constraint.

### 3.5 Saved videos / Watch Later

Do **not** promise that Watch Later can be imported through the public API.

The public API documentation explicitly reports `watchLaterNotAccessible` for `playlistItems.list`, and Watch History is similarly inaccessible through that API path.

Therefore:
- Add a capability check for Watch Later import.
- Keep a separate internal `RemoteCollectionCapability` status.
- If the official API path remains unavailable, do not fabricate an import result.
- Preserve the current local save/favorite system.
- Optionally support a future authenticated data path only after it is validated and approved.

### 3.6 User playlists

Requirement: all playlists should be imported.

Implementation:
- Call `playlists.list` for the authenticated user.
- Include private playlists that the OAuth credentials permit.
- Paginate all playlists.
- For each playlist, fetch items with `playlistItems.list` and paginate.
- Preserve title, description, privacy, playlist ID, item order, item metadata, and unavailable/deleted item states where possible.
- Do not download playlist media just to display the playlist.
- Maintain a remote-ID-to-local-ID mapping.
- Support refresh, offline cache, and incremental synchronization.
- Support playlist create/update/delete only after the read path is stable.

### 3.7 Notifications

Requirement: import notifications and make them work.

This needs a strict scope definition.

The public YouTube Data API does not expose a general endpoint that mirrors the user's complete YouTube notification inbox.

Therefore the implementation must distinguish:
- **Notification-like events that can be derived from supported data sources.**
- **True YouTube inbox notifications**, which cannot be assumed to be available via the public Data API.

For actionable subscription updates:
- Track subscribed channels.
- Use supported channel/video update mechanisms where appropriate.
- If server-side push is used, implement the YouTube PubSubHubbub/WebSub callback on a backend, not inside the Android client.
- Convert backend events into app notifications using the app's existing notification architecture.

Do not market this as a complete clone of the official YouTube notification inbox unless that capability is verified.

### 3.8 Comments

Requirement: comment with the signed-in account.

Implementation:
- Load comments using `commentThreads.list`.
- Post top-level comments with `commentThreads.insert`.
- Add replies with `comments.insert`.
- Edit/delete the user's own comments where supported and permitted.
- Use `youtube.force-ssl` only where needed for write operations; request the narrowest scope that supports the intended feature set.
- Handle comments-disabled videos, moderation/forbidden states, rate/quota failures, and account eligibility errors.
- Associate pending local comments with remote IDs so retries do not duplicate posts.
- Use idempotent UI state: sending, sent, failed, retrying.

### 3.9 Members-only videos

Requirement: members-only videos should work when the user's account is a member.

This requirement is **not proven by YouTube Data API support alone**.

The public `members` endpoint is for creators managing their own membership program and requires channel-level authorization/allowlisting. It is not a general endpoint for a viewer to ask "which creators am I a paid member of?".

Therefore:
- Do not implement a fake membership check with the creator-facing `members` API.
- First validate whether the current authenticated playback/data path can access member-only content for a normal viewer session.
- If the answer depends on an authenticated playback session handled by InnerTube, isolate it behind a dedicated authenticated playback capability.
- Do not expose or store browser cookies as a workaround.
- Define a clear fallback: show "membership-required / unavailable in this client" rather than silently retrying indefinitely.

## 4. Additional account features that should be considered

The requested list is incomplete for a "normal YouTube account" experience. Plan these capabilities explicitly, even if some ship later:

- Account/channel profile information and avatar.
- Multiple Google/YouTube accounts and account switching.
- Subscribe/unsubscribe channel actions.
- Like/dislike actions and state synchronization.
- Share/copy-link actions associated with account state where applicable.
- Comment replies and comment editing/deletion.
- Playlist creation, rename, reorder, add/remove, privacy changes where supported.
- Watch Later capability detection.
- Watch-history strategy and resume-position synchronization. The public API does not provide general watch-history retrieval, so this must be designed as a capability boundary rather than assumed.
- "Not interested" / recommendation feedback, only if supported by the chosen data path.
- Search history synchronization should not be assumed available through the public Data API.
- Channel memberships state and gated-content handling.
- Live stream interactions, premieres, and chat if these become product requirements.
- Account-specific autoplay/quality behavior only if independently supportable.
- Data export/import and account disconnect cleanup.
- Privacy/security dashboard for permissions and stored session state.

## 5. OAuth scope strategy

Start with the smallest scope set required for the actual shipped features.

Likely read scope:
- `https://www.googleapis.com/auth/youtube.readonly`

Write scope:
- `https://www.googleapis.com/auth/youtube.force-ssl`

Do not request broad write access on day one merely because it may be useful later.

The sign-in flow should explain why a scope is requested. If Google requires verification or additional consent for sensitive/restricted access, the project must account for that before release.

## 6. Proposed architecture

### Layer A — Account/Auth

`YouTubeAuthManager`
- Starts OAuth.
- Restores credential state.
- Refreshes access tokens.
- Signs out.
- Emits account state.

`YouTubeCredentialStore`
- Secure persistence only.
- Android Keystore backed.
- No credential access from Composables.

`YouTubeAccountRepository`
- Resolves the authenticated channel/account.
- Caches profile summary and channel IDs.

### Layer B — API client

`YouTubeApiClient`
- One network boundary for YouTube Data API requests.
- Injected into repositories.
- Centralized auth header/token handling.
- Centralized error mapping.
- Centralized quota/retry/backoff handling.

`YouTubeApiErrorMapper`
- Maps HTTP/API errors to domain errors.

### Layer C — domain repositories

Separate repositories by responsibility:

- `YouTubeSubscriptionsRepository`
- `YouTubeFeedRepository`
- `YouTubeLikedVideosRepository`
- `YouTubePlaylistsRepository`
- `YouTubeCommentsRepository`
- `YouTubeNotificationsRepository`
- `YouTubeMembershipRepository`
- `YouTubeProfileRepository`

Do not create a single 1,000-line `YouTubeRepository`.

### Layer D — synchronization

`YouTubeAccountSyncCoordinator`
- Runs the initial import after login.
- Runs incremental refreshes later.
- Tracks per-domain progress and last successful sync.
- Does not block first-frame startup.

Each sync domain should expose:
- NotStarted
- Running
- Complete
- Partial
- Failed

A failure importing playlists must not prevent subscriptions from appearing.

### Layer E — existing local data

Do not replace the existing local recommendation engine or playback architecture.

Instead:
- Remote data is normalized into existing domain models.
- Local caches remain usable offline.
- Remote account state wins when the two conflict for account-owned data.
- Anonymous/local-only data remains distinguishable from remote account data.

## 7. Account data model

Minimum conceptual model:

```text
YouTubeAccount
  accountId / channelId
  title
  avatarUrl
  linkedGoogleIdentityId (opaque/local reference only)
  isActive
  lastSyncedAt

RemoteSubscription
  subscriptionId
  channelId
  title
  thumbnailUrl
  publishedAt
  lastSeenAt

RemotePlaylist
  playlistId
  title
  description
  privacyStatus
  itemCount
  lastSyncedAt

RemotePlaylistItem
  playlistId
  videoId
  position
  title
  channelId
  availability

RemoteVideoState
  videoId
  rating
  savedState
  source

RemoteComment
  commentId
  threadId
  videoId
  authorChannelId
  text
  publishedAt
  updatedAt
  replyCount
  isMine
```

Use existing models where they already represent these concepts. Do not create duplicate versions of existing video/channel/playlist models without a real boundary.

## 8. Synchronization strategy

### First login

1. Complete OAuth.
2. Resolve account/channel identity.
3. Persist secure credentials.
4. Show the user as signed in immediately.
5. Start background account import.
6. Import subscriptions first because they provide immediate feed value.
7. Import playlists and liked videos in parallel with bounded concurrency.
8. Resolve account-specific video state as needed.
9. Refresh the signed-in feed.
10. Surface partial import status instead of showing a blocking full-screen spinner.

### Refresh

Use incremental refresh, not full re-imports.

Rules:
- Prefer ETags where supported.
- Respect `nextPageToken`.
- Apply bounded concurrency.
- Back off on `429` and transient `5xx` errors.
- Do not busy-loop.
- Never perform API calls on the main thread.

## 9. Quota management

YouTube Data API quota must be treated as an architectural constraint.

Requirements:
- Centralize quota-sensitive calls.
- Avoid repeated metadata requests for every item.
- Batch video IDs where the endpoint supports it.
- Cache stable channel/video metadata.
- Never poll aggressively for notifications.
- Track quota-heavy operations in debug telemetry/logging without collecting user content.

The initial import must be designed so a large account does not explode quota usage by repeatedly resolving the same videos and channels.

## 10. Security requirements

Absolute rules:

- Never log OAuth access tokens, refresh tokens, authorization codes, cookies, or Authorization headers.
- Never store Google cookies.
- Never put client secrets in the APK.
- Never send account credentials through the existing anonymous InnerTube request path unless a reviewed authenticated transport explicitly requires it.
- Restrict credential access to the auth/data layer.
- Clear credentials on sign-out.
- Handle token refresh failure without infinite retry.
- Sanitize logs and crash reports.

## 11. UI requirements

Add:

- Account entry point in the existing account/profile area.
- Sign-in screen using existing Material 3 conventions.
- Account profile header after sign-in.
- Sync status indicator.
- Per-feature unavailable messages when the public API cannot provide a feature.
- Account switcher groundwork even if only one account is initially supported.
- Sign-out confirmation.
- Re-authentication state when permissions expire or are revoked.

Do not create a second design system.

All new user-visible strings go into the default English `strings.xml`.

## 12. Offline behavior

Signed-in mode must still work when offline using cached account data.

Expected behavior:
- Cached subscriptions remain visible.
- Cached playlists remain visible.
- Cached liked videos remain visible.
- Comments already cached remain readable.
- Pending account writes are queued only for operations where conflict resolution is safe.
- Do not queue destructive account writes blindly.

## 13. Failure and recovery model

Every remote operation must distinguish:

- Authentication failure
- Permission/scope failure
- Quota exceeded
- Rate limited
- Network offline
- Timeout
- Content unavailable/private/deleted
- Comments disabled
- Membership-gated content
- API capability not supported
- Transient server error

The UI should show the smallest useful recovery action: re-authenticate, retry, refresh, or continue offline.

## 14. Testing plan

### Unit tests

- OAuth state transitions.
- Token refresh success/failure.
- Subscription pagination.
- Playlist pagination.
- Playlist item ordering.
- Like/unlike state mapping.
- Comment post/reply/edit/delete state mapping.
- API error mapping.
- Sync checkpoint/resume behavior.
- Duplicate prevention.

### Integration tests

- Hilt graph creates the auth/API/repository chain correctly.
- Credential store reads/writes via the intended abstraction.
- Account sync coordinator runs without main-thread I/O.
- Logout clears account-specific cached data correctly.

### Device/manual tests

- Fresh install → login.
- Login cancellation.
- Login with no network.
- Token expiration and refresh.
- Sign out and sign back in.
- Large subscription account.
- Large playlist collection.
- Private playlist.
- Deleted/private video inside a playlist.
- Comments disabled.
- Comment posting failure and retry.
- Membership-gated video behavior.
- Background playback while signed in.
- PiP while signed in.
- Process death during synchronization.
- Configuration change during login/sync.

## 15. Definition of Done

The feature is not done when "login works." It is done when:

- OAuth is secure and persistent.
- Signed-in account identity appears correctly.
- Subscriptions sync and display.
- Liked videos sync.
- Playlists sync with ordering and privacy metadata.
- Account-aware feed has a clearly defined supported data source and fallback.
- Comments can be read and posted using the account.
- Membership-gated playback has been experimentally validated or explicitly marked unsupported.
- Notification behavior is based only on capabilities that are actually available.
- Offline cached account data remains usable.
- Logout removes account secrets and isolates account-owned cache.
- No duplicate repository/service/player instances were introduced.
- No large monolithic files were added.
- No unrelated code was reformatted or rewritten.
- Tests pass for the affected paths.
- Relevant GitHub/FOSS flavor compilation remains healthy.

## 16. Implementation order

### Phase 0 — Capability audit

- Identify existing account/profile UI.
- Identify existing network client and API abstractions.
- Identify all existing subscription/playlist/video/comment models and repositories.
- Map graph relationships before adding new classes.
- Verify current InnerTube authentication support, if any.
- Verify current database schema and synchronization conventions.

Deliverable: architecture map and a small list of integration points.

### Phase 1 — OAuth foundation

- Secure credential store.
- Auth manager.
- Account state.
- Sign-in/sign-out UI.
- Profile resolution.
- Tests.

### Phase 2 — Subscriptions + playlists

- Subscription sync.
- Playlist sync.
- Playlist item sync.
- Merge into existing Library/Subscriptions UI.
- Incremental refresh.

### Phase 3 — Likes + write actions

- Liked videos.
- Like/unlike.
- Subscribe/unsubscribe.
- Playlist writes if supported and needed.

### Phase 4 — Comments

- Read threads.
- Post comment.
- Reply.
- Edit/delete.
- Error/retry model.

### Phase 5 — Feed

- Authenticated feed abstraction.
- Account-aware ranking inputs.
- Existing on-device engine as fallback.
- Offline behavior.

### Phase 6 — Notifications

- Define exactly which notification events are supportable.
- Add backend push infrastructure only if needed.
- Android notification integration.

### Phase 7 — Membership-gated playback

- Capability investigation.
- Authenticated playback path if supportable.
- Explicit unsupported state otherwise.
- End-to-end validation against real member-only content.

### Phase 8 — Hardening

- Quota optimization.
- Security audit.
- Token/logging audit.
- Process-death testing.
- Large-account testing.
- Performance profiling.

## 17. Coding discipline

This project should be changed surgically.

Rules for every implementation task:

1. Read the target files before editing them.
2. Search for existing functionality before creating anything new.
3. Reuse existing models, repositories, UI components, and networking where they already fit.
4. Add the smallest correct abstraction at the real boundary.
5. Do not create speculative wrappers that are never reused.
6. Do not rewrite whole files to change one function.
7. Do not reformat unrelated code.
8. Do not duplicate API parsing in multiple repositories.
9. Keep screens, ViewModels, and repositories focused.
10. Add tests with the feature rather than after a giant refactor.
11. Preserve existing playback behavior.
12. Do not modify the Room schema unless a migration is deliberately planned and approved.
13. Do not bump the app version.
14. Use constructor injection for new app-owned classes.
15. Use the repository's required flavor-prefixed build commands.

## 18. Known API capability limitations to keep visible in the code

The implementation should encode these as capabilities, not tribal knowledge:

| Capability | Public YouTube API status | Product handling |
|---|---|---|
| Google/YouTube OAuth | Supported | Implement |
| My subscriptions | Supported | Implement |
| My playlists | Supported | Implement |
| Playlist items | Supported for accessible playlists | Implement |
| Liked videos | Supported | Implement |
| Watch Later import | Not accessible through `playlistItems.list` | Capability-gate |
| Watch history import | Not accessible through `playlistItems.list` | Capability-gate |
| Comment read | Supported | Implement |
| Comment write | Supported with write scope | Implement |
| Exact official Home feed | No single public API endpoint | Define approximation/fallback |
| General YouTube notification inbox | No general public Data API endpoint | Define alternative event model |
| Viewer membership lookup | Creator-facing membership endpoints do not solve this | Validate authenticated playback/data path |
| Member-only playback | Must be validated separately from public Data API | Experimental capability gate |

## 19. References

Official documentation used for this plan:

- YouTube OAuth 2.0 authentication: https://developers.google.com/youtube/v3/guides/authentication
- YouTube Data API overview/reference: https://developers.google.com/youtube/v3/getting-started and https://developers.google.com/youtube/v3/docs
- Subscriptions: https://developers.google.com/youtube/v3/guides/implementation/subscriptions
- Playlists: https://developers.google.com/youtube/v3/docs/playlists
- Playlist items: https://developers.google.com/youtube/v3/docs/playlistItems/list
- Ratings / liked videos: https://developers.google.com/youtube/v3/guides/implementation/ratings
- Comments / comment threads: https://developers.google.com/youtube/v3/docs/commentThreads
- Notifications/push updates: https://developers.google.com/youtube/v3/guides/push_notifications
- Memberships API: https://developers.google.com/youtube/v3/docs/members

## 20. Final engineering position

The goal is **account integration**, not a giant rewrite of the app around YouTube APIs.

The safest design is a small authenticated boundary that plugs into the existing architecture:

`Google OAuth → secure credentials → YouTube API client → focused repositories → existing domain/cache/UI`

with a separate, explicitly reviewed authenticated playback/data path for capabilities the public Data API cannot provide.

Any feature that cannot be delivered through an official supported interface must be marked as a capability limitation rather than being implemented with cookie extraction, scraping, or undocumented credential theft-style workarounds.
