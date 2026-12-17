package com.example.searchrepo.data.model

import com.google.gson.annotations.SerializedName

/**
 * GitHubリポジトリ1件のデータ
 */
data class GitHubRepository(
    val id: Long,
    val name: String,

    @SerializedName("full_name")
    val fullName: String,

    @SerializedName("html_url")
    val htmlUrl: String,

    val description: String?,

    @SerializedName("stargazers_count")
    val stargazersCount: Int,

    val language: String?
)