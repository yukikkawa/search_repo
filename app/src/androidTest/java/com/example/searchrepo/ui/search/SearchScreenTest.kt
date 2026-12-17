package com.example.searchrepo.ui.search

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import com.example.searchrepo.data.model.SearchRepositoriesResponse
import com.example.searchrepo.data.remote.GitHubApi
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test

/**
 * [SearchScreen] の各 UI 状態（成功・通信中・引数未設定・空クエリ・エラー）の表示を検証する Compose UI テスト
 */
class SearchScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    /**
     * テスト内容: クエリ "Android" を渡して検索が成功した際の画面表示を確認する。
     * 受け入れ条件:
     * - 受け取ったクエリ文字列（"検索キーワード：Android"）が画面に表示されること。
     * - 取得したリポジトリ名（name のみ）がリスト上にすべて表示されること。
     */
    @Test
    fun displaysQueryAndRepositoryNamesOnSuccess() {
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = 2,
                incompleteResults = false,
                items = listOf(
                    RepositoryItem(id = 1L, name = "okhttp"),
                    RepositoryItem(id = 2L, name = "retrofit")
                )
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        composeTestRule.setContent {
            SearchScreen(
                query = "Android",
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("検索キーワード：Android").assertIsDisplayed()
        composeTestRule.onNodeWithText("okhttp").assertIsDisplayed()
        composeTestRule.onNodeWithText("retrofit").assertIsDisplayed()
    }

    /**
     * テスト内容: API 通信の待機中から完了までの画面表示遷移を確認する。
     * 受け入れ条件:
     * - 通信完了前は不確定型のプログレスインジケータ（Loading）が表示されること。
     * - 通信完了後は取得したリポジトリ名（"compose"）が画面に表示されること。
     */
    @Test
    fun displaysLoadingIndicatorWhileFetching() {
        val deferred = CompletableDeferred<SearchRepositoriesResponse>()
        val fakeApi = FakeGitHubApi { deferred.await() }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        composeTestRule.setContent {
            SearchScreen(
                query = "Android",
                viewModel = viewModel
            )
        }

        composeTestRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertIsDisplayed()

        deferred.complete(
            SearchRepositoriesResponse(
                totalCount = 1,
                incompleteResults = false,
                items = listOf(RepositoryItem(id = 1L, name = "compose"))
            )
        )

        composeTestRule.onNodeWithText("compose").assertIsDisplayed()
    }

    /**
     * テスト内容: クエリ引数が未設定（null）の状態で SearchScreen を表示した際の挙動を確認する。
     * 受け入れ条件:
     * - ヘッダーに "検索キーワード：未設定" が表示されること。
     * - "エラー：検索キーワードが指定されていません" が表示されること。
     */
    @Test
    fun displaysUnsetHeaderAndErrorWhenQueryIsNull() {
        val viewModel = SearchViewModel(GitHubRepository(FakeGitHubApi()))

        composeTestRule.setContent {
            SearchScreen(
                query = null,
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("検索キーワード：未設定").assertIsDisplayed()
        composeTestRule.onNodeWithText("エラー：検索キーワードが指定されていません").assertIsDisplayed()
    }

    /**
     * テスト内容: 空白のみのクエリ（"   "）で SearchScreen を表示した際の挙動を確認する。
     * 受け入れ条件: API 通信を行わず "エラー：検索キーワードが空です" が表示されること。
     */
    @Test
    fun displaysErrorWhenQueryIsBlank() {
        val viewModel = SearchViewModel(GitHubRepository(FakeGitHubApi()))

        composeTestRule.setContent {
            SearchScreen(
                query = "   ",
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("エラー：検索キーワードが空です").assertIsDisplayed()
    }

    /**
     * テスト内容: API 通信で例外が発生した際のエラー表示を確認する。
     * 受け入れ条件: 例外メッセージを含むエラー表示（"エラー：API error"）が画面に表示されること。
     */
    @Test
    fun displaysErrorWhenApiFails() {
        val fakeApi = FakeGitHubApi {
            throw RuntimeException("API error")
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        composeTestRule.setContent {
            SearchScreen(
                query = "Android",
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("エラー：API error").assertIsDisplayed()
    }

    /**
     * テスト内容: 検索結果が 0 件（空リスト）の状態で SearchScreen を表示した際の挙動を確認する。
     * 受け入れ条件:
     * - エラーにならずヘッダー（"検索キーワード：Android"）が表示されること。
     * - インジケータやエラー表示が出ないこと。
     */
    @Test
    fun displaysHeaderWithoutErrorWhenResultsAreEmpty() {
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = 0,
                incompleteResults = false,
                items = emptyList()
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        composeTestRule.setContent {
            SearchScreen(
                query = "Android",
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("検索キーワード：Android").assertIsDisplayed()
        composeTestRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertDoesNotExist()
        composeTestRule.onNodeWithText("エラー：", substring = true).assertDoesNotExist()
    }

    private class FakeGitHubApi(
        private val onSearch: suspend (String) -> SearchRepositoriesResponse = {
            SearchRepositoriesResponse(
                totalCount = 0,
                incompleteResults = false,
                items = emptyList()
            )
        }
    ) : GitHubApi {
        override suspend fun searchRepositories(query: String): SearchRepositoriesResponse {
            return onSearch(query)
        }
    }
}
