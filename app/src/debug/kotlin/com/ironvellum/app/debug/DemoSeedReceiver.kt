package com.ironvellum.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ironvellum.app.IronvellumApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Debug builds only. Replaces all training data with the archive at files/demo.json, through the same import a
 * lifter's backup uses, so store screenshots can be retaken from one script (tools/store_shots.py seed).
 * It DELETES what the app holds: emulator only, and adb's shell alone can reach it (DUMP permission).
 */
class DemoSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as IronvellumApp
                app.awaitRepositoryReady()
                val result = app.repository.importArchive(File(app.filesDir, "demo.json").readText()).getOrThrow()
                // Settled here, or the next launch opens on a "Deeds earned" sheet instead of Today.
                app.repository.reconcileTitles()
                Log.i("DemoSeed", "seeded ${result.sessions} sessions, ${result.sets} sets, ${result.problems.size} problems ${result.problems}")
            } catch (t: Throwable) {
                Log.e("DemoSeed", "seed failed", t)
            } finally {
                pending.finish()
            }
        }
    }
}
