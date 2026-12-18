package com.example.searchrepo.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
class SearchViewModel(
    private val repository: GitHubRepository
) : ViewModel() {

    constructor() : this(GitHubRepository())

    private val _uiState =
        MutableStateFlow<SearchUiState>(SearchUiState.Idle)

    val uiState: StateFlow<SearchUiState> =
        _uiState.asStateFlow()

    private var currentQuery: String? = null
    private var searchJob: Job? = null

    fun search(query: String?, forceRefresh: Boolean = false) {
        val normalizedQuery = query?.trim()

        // 画面回転などで同一クエリの再検索が要求された場合は二重通信を防ぐ
        if (!forceRefresh && currentQuery == normalizedQuery && _uiState.value !is SearchUiState.Idle) {
            return
        }

        currentQuery = normalizedQuery
        searchJob?.cancel()

        // 引数未設定時はAPI通信を行わずエラー状態にする
        if (normalizedQuery == null) {
            _uiState.value = SearchUiState.Error("検索キーワードが指定されていません")
            return
        }

        // 空または空白のみのクエリはAPIエラー(422)になるため通信を行わない
        if (normalizedQuery.isEmpty()) {
            _uiState.value = SearchUiState.Error("検索キーワードが空です")
            return
        }

        // 制御文字（CRLF・NULLバイト等）を含むクエリはインジェクション対策として拒否する
        if (normalizedQuery.any { it.isISOControl() }) {
            _uiState.value = SearchUiState.Error("検索キーワードに不正な文字が含まれています")
            return
        }

        searchJob = viewModelScope.launch {
            _uiState.value = SearchUiState.Loading

            try {
                val response = repository.searchRepositories(normalizedQuery)

                _uiState.value =
                    SearchUiState.Success(response.items)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                _uiState.value = SearchUiState.Error(
                    e.message ?: "検索に失敗しました"
                )
            }
        }
    }
}
