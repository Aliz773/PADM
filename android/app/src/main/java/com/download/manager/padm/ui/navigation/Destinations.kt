package com.download.manager.padm.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class Downloads(val url: String? = null) : NavKey

@Serializable
data object Browser : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data object Queue : NavKey

@Serializable
data object Categories : NavKey

@Serializable
data object Statistics : NavKey

@Serializable
data class DownloadDetail(val downloadId: Long) : NavKey

@Serializable
data class CategoryDetail(val category: String) : NavKey
