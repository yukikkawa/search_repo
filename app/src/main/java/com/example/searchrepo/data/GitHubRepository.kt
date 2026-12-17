package com.example.searchrepo.data

import com.example.searchrepo.data.model.SearchRepositoriesResponse
import com.example.searchrepo.data.remote.GitHubApi
import com.example.searchrepo.data.remote.RetrofitProvider

/**
 * GitHub APIへのアクセス
 */
class GitHubRepository(
    private val gitHubApi: GitHubApi = RetrofitProvider.gitHubApi
) {

    /**
     * 検索キーワードを受け取り、検索結果を返す
     *
     * @param query 検索キーワード
     * @return 検索結果
     */
    suspend fun searchRepositories(query: String): SearchRepositoriesResponse {
        return gitHubApi.searchRepositories(query)
    }
}
