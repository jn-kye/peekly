package com.peekly.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()
    private val needsAnotherPass = AtomicBoolean(false)

    suspend fun updateAll() {
        WidgetSnapshotCache.invalidate()
        needsAnotherPass.set(true)
        if (!mutex.tryLock()) return
        try {
            while (needsAnotherPass.getAndSet(false)) {
                runCatching {
                    PeeklyGlanceWidget().updateAll(context)
                }
            }
        } finally {
            mutex.unlock()
        }
    }
}
