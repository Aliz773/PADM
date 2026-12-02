package com.download.manager.padm.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.repository.DownloadRepository
import com.download.manager.padm.download.engine.FileUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CategoryInfo(
    val category: FileUtils.FileCategory,
    val count: Int
)

class CategoriesViewModel(
    private val repository: DownloadRepository
) : ViewModel() {

    val categoryCounts: StateFlow<List<CategoryInfo>> = combine(
        FileUtils.FileCategory.entries.map { category ->
            repository.getCountByCategoryFlow(category.name).map { count ->
                CategoryInfo(category, count)
            }
        }
    ) { infos ->
        infos.toList()
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun getDownloadsByCategory(category: String): Flow<List<Download>> {
        return repository.getByCategoryFlow(category)
    }
}
