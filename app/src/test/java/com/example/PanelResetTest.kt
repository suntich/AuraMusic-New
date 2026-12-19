package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aura.music.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class PanelResetTest {
  @Test fun appearanceResetPreservesHistoryAndPlaybackPreferences() = runBlocking {
    val repository=AuraPreferencesRepository(ApplicationProvider.getApplicationContext<Context>())
    repository.recordSearch("saved query");repository.setMiniSwipe(false);repository.setGlassLevel(.9f);repository.setAppFont("family:serif")
    assertEquals("family:serif",repository.settingsFlow.first().appFont)
    repository.setReduceTransparency(true);repository.resetPanel(ResettablePanel.APPEARANCE)
    val settings=repository.settingsFlow.first()
    assertEquals("system",settings.appFont);assertEquals(.5f,settings.glassLevel,0f);assertFalse(settings.reduceTransparency)
    assertFalse(settings.swipeMiniTracks);assertTrue("saved query" in repository.searchLog.first())
  }
}
