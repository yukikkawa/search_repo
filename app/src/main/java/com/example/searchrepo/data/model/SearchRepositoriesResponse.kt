package com.example.searchrepo.data.model

import com.google.gson.annotations.SerializedName

/**
 * 検索APIのレスポンス全体
 */
data class SearchRepositoriesResponse(
    @SerializedName("total_count")
    val totalCount: Int,

    @SerializedName("incomplete_results")
    val incompleteResults: Boolean,

    val items: List<GitHubRepository>
)