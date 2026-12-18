package com.example.searchrepo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import com.example.searchrepo.data.model.SearchRepositoriesResponse
import com.example.searchrepo.data.remote.GitHubApi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.com.example.searchrepo.TestMainActivity

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun launch_displaysSearchResultsAndSkipsDuplicateRequestOnRecreate() {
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

        TestMainActivity.repository = GitHubRepository(fakeApi)

        ActivityScenario.launch(TestMainActivity::class.java).use { scenario ->

            // MainActivityから起動したFragmentの表示を確認
            composeTestRule.onNodeWithText(
                "検索キーワード：Android"
            ).assertIsDisplayed()

            composeTestRule.onNodeWithText("okhttp").assertIsDisplayed()
            composeTestRule.onNodeWithText("retrofit").assertIsDisplayed()

            assertEquals(listOf("Android"), fakeApi.requestedQueries)

            // Activity再生成後も表示が維持されることを確認
            scenario.recreate()

            composeTestRule.onNodeWithText(
                "検索キーワード：Android"
            ).assertIsDisplayed()

            composeTestRule.onNodeWithText("okhttp").assertIsDisplayed()
            composeTestRule.onNodeWithText("retrofit").assertIsDisplayed()

            // APIが二重に呼び出されないことを確認
            assertEquals(1, fakeApi.requestedQueries.size)
        }
    }

    private class FakeGitHubApi(
        private val onSearch: suspend (String) -> SearchRepositoriesResponse
    ) : GitHubApi {

        val requestedQueries = mutableListOf<String>()

        override suspend fun searchRepositories(
            query: String
        ): SearchRepositoriesResponse {
            requestedQueries.add(query)
            return onSearch(query)
        }
    }
}
