package com.yashlok.ytbyyashlok.discord

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DiscordFossIsolationTest {
    @Test
    fun `foss classpath excludes functional Discord implementation`() {
        val forbiddenClasses =
            listOf(
                "com.yashlok.ytbyyashlok.discord.DiscordTokenStore",
                "com.yashlok.ytbyyashlok.discord.DiscordAuthTokens",
                "com.yashlok.ytbyyashlok.discord.DiscordPlaybackSource",
                "com.yashlok.ytbyyashlok.discord.DiscordPresenceCoordinator",
                "com.yashlok.ytbyyashlok.discord.KizzyDiscordPresenceTransport",
                "com.yashlok.ytbyyashlok.discord.KizzyGatewayProtocol",
            )

        forbiddenClasses.forEach { className ->
            assertThat(runCatching { Class.forName(className) }.isFailure).isTrue()
        }
    }

    @Test
    fun `foss runtime reports Discord unavailable`() {
        assertThat(DiscordPresenceRuntime.settingsState.value.isAvailable).isFalse()
        assertThat(DiscordPresenceRuntime.settingsState.value.isEnabled).isFalse()
        assertThat(DiscordPresenceRuntime.settingsState.value.summary)
            .isEqualTo(DiscordSettingsSummary.UNAVAILABLE)
    }
}
