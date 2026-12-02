package com.download.manager.padm.domain.usecase

import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow

class GetDownloadsUseCase(private val repository: DownloadRepository) {
    operator fun invoke(): Flow<List<Download>> = repository.getAllDownloads()
}
