package com.download.manager.padm.domain.usecase

import com.download.manager.padm.download.engine.DownloadEngine

class ResumeDownloadUseCase(private val engine: DownloadEngine) {
    operator fun invoke(downloadId: Long) = engine.resumeDownload(downloadId)
}
