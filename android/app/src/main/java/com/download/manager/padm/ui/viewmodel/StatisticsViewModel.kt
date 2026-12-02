package com.download.manager.padm.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DownloadStatistics(
    val totalDownloadedBytes: Long,
    val completedDownloadsCount: Int,
    val totalDownloadsCount: Int
)

class StatisticsViewModel(
    private val repository: DownloadRepository
) : ViewModel() {

    val statistics: StateFlow<DownloadStatistics> = combine(
        repository.getTotalDownloadedBytesFlow(),
        repository.getCompletedCountFlow(),
        repository.getAllDownloads().map { it.size }
    ) { totalBytes, completedCount, totalCount ->
        DownloadStatistics(
            totalDownloadedBytes = totalBytes ?: 0L,
            completedDownloadsCount = completedCount,
            totalDownloadsCount = totalCount
        )
    }.stateIn(
        viewModelScope, 
        SharingStarted.Lazily, 
        DownloadStatistics(0, 0, 0)
    )
}
