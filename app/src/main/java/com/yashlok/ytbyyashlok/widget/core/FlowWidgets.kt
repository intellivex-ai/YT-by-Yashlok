package com.yashlok.ytbyyashlok.widget.core

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.yashlok.ytbyyashlok.widget.downloads.DownloadsWidget
import com.yashlok.ytbyyashlok.widget.nowplaying.NowPlayingWidget
import com.yashlok.ytbyyashlok.widget.onrepeat.OnRepeatWidget
import com.yashlok.ytbyyashlok.widget.quickactions.QuickActionsWidget
import com.yashlok.ytbyyashlok.widget.recent.RecentlyPlayedWidget
import com.yashlok.ytbyyashlok.widget.recognize.RecognizeWidget
import com.yashlok.ytbyyashlok.widget.turntable.TurntableWidget

/** Registry of every Flow widget — used to re-render all of them on app theme changes. */
object FlowWidgets {
    suspend fun updateAll(context: Context) {
        NowPlayingWidget().updateAll(context)
        TurntableWidget().updateAll(context)
        QuickActionsWidget().updateAll(context)
        RecognizeWidget().updateAll(context)
        RecentlyPlayedWidget().updateAll(context)
        DownloadsWidget().updateAll(context)
        OnRepeatWidget().updateAll(context)
    }
}
