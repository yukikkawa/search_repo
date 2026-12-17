package com.example.searchrepo.data.remote

import com.example.searchrepo.data.model.SearchRepositoriesResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * GitHub APIのエンドポイント定義
 */
interface GitHubApi {

    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String
    ): SearchRepositoriesResponse
}