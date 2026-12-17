package com.example.searchrepo.ui.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import androidx.fragment.app.testing.launchFragmentInContainer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.searchrepo.R
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import com.example.searchrepo.data.model.SearchRepositoriesResponse
import com.example.searchrepo.data.remote.GitHubApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [SearchFragment] の引数受け渡し（`newInstance("Android")` / 引数なし）および
 * Fragment 再生成（画面回転相当）時の動作を検証する結合 UI テスト
 */
@RunWith(AndroidJUnit4::class)
class SearchFragmentTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    /**
     * テスト内容: `SearchFragment.newInstance("Android")` で生成した引数を用いて Fragment を起動し、さらに再生成（画面回転相当）を行う。
     * 受け入れ条件:
     * - `newInstance("Android")` で設定された引数 `"Android"` が取り出され、`"検索キーワード：Android"` と取得したリポジトリ名が表示されること。
     * - `recreate()` 後も表示が維持され、API の二重通信が発生しないこと（リクエスト回数 1 回）。
     */
    @Test
    fun newInstance_withAndroidQuery_displaysResultsAndSkipsDuplicateRequestOnRecreate() {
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
        val args = SearchFragment.newInstance("Android").requireArguments()

        launchFragmentInContainer<SearchFragment>(
            fragmentArgs = args,
            themeResId = R.style.Theme_SearchRepo,
            factory = TestSearchFragmentFactory(GitHubRepository(fakeApi))
        ).use { scenario ->
            composeTestRule.onNodeWithText("検索キーワード：Android").assertIsDisplayed()
            composeTestRule.onNodeWithText("okhttp").assertIsDisplayed()
            composeTestRule.onNodeWithText("retrofit").assertIsDisplayed()
            assertEquals(listOf("Android"), fakeApi.requestedQueries)

            scenario.recreate()

            composeTestRule.onNodeWithText("検索キーワード：Android").assertIsDisplayed()
            composeTestRule.onNodeWithText("okhttp").assertIsDisplayed()
            assertEquals(1, fakeApi.requestedQueries.size)
        }
    }

    /**
     * テスト内容: 引数なし（`fragmentArgs = null`）で `SearchFragment` を起動した際の動作を確認する。
     * 受け入れ条件:
     * - 例外でクラッシュせず、API 通信も行われないこと。
     * - `"検索キーワード：未設定"` と `"エラー：検索キーワードが指定されていません"` が表示されること。
     */
    @Test
    fun launchWithoutArguments_displaysUnsetHeaderAndErrorWithoutCallingApi() {
        val fakeApi = FakeGitHubApi()

        launchFragmentInContainer<SearchFragment>(
            fragmentArgs = null,
            themeResId = R.style.Theme_SearchRepo,
            factory = TestSearchFragmentFactory(GitHubRepository(fakeApi))
        ).use {
            composeTestRule.onNodeWithText("検索キーワード：未設定").assertIsDisplayed()
            composeTestRule.onNodeWithText("エラー：検索キーワードが指定されていません").assertIsDisplayed()
            assertTrue(fakeApi.requestedQueries.isEmpty())
        }
    }

    private class TestSearchFragmentFactory(
        private val repository: GitHubRepository
    ) : FragmentFactory() {

        override fun instantiate(classLoader: ClassLoader, className: String): Fragment {
            if (className == SearchFragment::class.java.name) {
                return SearchFragment().apply {
                    viewModelFactory = object : ViewModelProvider.Factory {
                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                            @Suppress("UNCHECKED_CAST")
                            return SearchViewModel(repository) as T
                        }
                    }
                }
            }
            return super.instantiate(classLoader, className)
        }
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
        val requestedQueries = mutableListOf<String>()

        override suspend fun searchRepositories(query: String): SearchRepositoriesResponse {
            requestedQueries.add(query)
            return onSearch(query)
        }
    }
}
