package com.download.manager.padm.download.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.R
import com.download.manager.padm.download.engine.DownloadActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val downloadId = intent.getLongExtra(DownloadForegroundService.EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId == -1L) return

        val app = context.applicationContext as? DownloadApplication ?: return
        val engine = app.downloadEngine

        when (intent.action) {
            DownloadForegroundService.ACTION_PAUSE -> engine.pauseDownload(downloadId)
            DownloadForegroundService.ACTION_RESUME,
            DownloadForegroundService.ACTION_RETRY -> engine.resumeDownload(downloadId)
            DownloadForegroundService.ACTION_CANCEL -> engine.cancelDownload(downloadId)
            DownloadForegroundService.ACTION_OPEN,
            DownloadForegroundService.ACTION_INSTALL -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        val download = withContext(Dispatchers.IO) {
                            app.repository.getDownloadById(downloadId)
                        }
                        if (download == null) {
                            Toast.makeText(context, R.string.file_not_found, Toast.LENGTH_SHORT).show()
                        } else if (intent.action == DownloadForegroundService.ACTION_INSTALL) {
                            DownloadActions.install(context, download)
                        } else {
                            DownloadActions.openFile(context, download)
                        }
                    } catch (_: Exception) {
                        Toast.makeText(context, R.string.file_not_found, Toast.LENGTH_SHORT).show()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
