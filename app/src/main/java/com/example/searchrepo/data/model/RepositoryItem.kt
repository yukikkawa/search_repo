package com.example.searchrepo.data.model

import com.google.gson.annotations.SerializedName

/**
 * GitHubリポジトリ1件のデータ
 */
data class RepositoryItem(
    val id: Long,
    val name: String,
)