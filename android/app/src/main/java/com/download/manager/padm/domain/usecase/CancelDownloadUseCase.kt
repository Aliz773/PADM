package com.download.manager.padm.domain.usecase

import com.download.manager.padm.download.engine.DownloadEngine

class CancelDownloadUseCase(private val engine: DownloadEngine) {
    operator fun invoke(downloadId: Long) = engine.cancelDownload(downloadId)
}
