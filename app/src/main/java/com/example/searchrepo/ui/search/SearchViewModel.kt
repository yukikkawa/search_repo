package com.example.searchrepo.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import kotlinx.coroutines.launch

/**
 * 検索処理と画面の状態
 */
sealed interface SearchUiState {
    /**
     * 待機状態
     */
    data object Idle : SearchUiState

    /**
     * API通信中の状態
     */
    data object Loading : SearchUiState

    /**
     * 検索成功(結果を保持)
     */
    data class Success(
        val repositories: List<RepositoryItem>
    ) : SearchUiState

    /**
     * 検索失敗(エラーメッセージを保持)
     */
    data class Error(
        val message: String
    ) : SearchUiState
}

/**
 * 検索処理・画面状態の管理
 */
class SearchViewModel : ViewModel() {

    private val repository = GitHubRepository()

    var uiState: SearchUiState = SearchUiState.Idle
        private set

    fun search(query: String) {
        viewModelScope.launch {
            uiState = SearchUiState.Loading

            try {
                val response = repository.searchRepositories(query)
                uiState = SearchUiState.Success(response.items)
            } catch (e: Exception) {
                uiState = SearchUiState.Error(
                    e.message ?: "検索に失敗しました"
                )
            }
        }
    }
}
