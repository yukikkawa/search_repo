package com.example.searchrepo.ui.search

import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.data.model.RepositoryItem
import com.example.searchrepo.data.model.SearchRepositoriesResponse
import com.example.searchrepo.data.remote.GitHubApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit
import okhttp3.Dispatcher
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * [SearchViewModel] の検索処理・状態遷移・異常系制御を検証するユニットテスト
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * テスト内容: ViewModel 生成直後の初期状態を確認する。
     * 受け入れ条件: 検索実行前の uiState が SearchUiState.Idle であること。
     */
    @Test
    fun initialState_isIdle() {
        val fakeApi = FakeGitHubApi()
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        assertEquals(SearchUiState.Idle, viewModel.uiState.value)
    }

    /**
     * テスト内容: 前後に空白を含むクエリで検索を実行し、API レスポンスを取得する。
     * 受け入れ条件:
     * - API には前後空白を除去したクエリ（"Android"）が渡されること。
     * - uiState が SearchUiState.Success となり、取得したリポジトリ一覧を保持すること。
     */
    @Test
    fun search_success_updatesStateWithRepositoriesAndTrimsQuery() = runTest(testDispatcher) {
        val items = listOf(
            RepositoryItem(id = 1L, name = "okhttp"),
            RepositoryItem(id = 2L, name = "retrofit")
        )
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = items.size,
                incompleteResults = false,
                items = items
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("  Android  ")
        advanceUntilIdle()

        assertEquals(listOf("Android"), fakeApi.requestedQueries)
        assertEquals(SearchUiState.Success(items), viewModel.uiState.value)
    }

    /**
     * テスト内容: 検索成功後に同一クエリで再度 search() が呼ばれた場合（画面回転等）の挙動を確認する。
     * 受け入れ条件:
     * - API が再呼び出しされないこと（リクエスト回数 1 回）。
     * - uiState が既存の SearchUiState.Success のまま維持されること。
     */
    @Test
    fun search_sameQueryAfterSuccess_skipsDuplicateRequest() = runTest(testDispatcher) {
        val items = listOf(RepositoryItem(id = 1L, name = "compose"))
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = 1,
                incompleteResults = false,
                items = items
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("Android")
        advanceUntilIdle()

        viewModel.search("Android")
        advanceUntilIdle()

        assertEquals(1, fakeApi.requestedQueries.size)
        assertEquals(SearchUiState.Success(items), viewModel.uiState.value)
    }

    /**
     * テスト内容: API 通信中（Loading 中）に同一クエリで再度 search() が呼ばれた場合（通信中の画面回転等）の挙動を確認する。
     * 受け入れ条件:
     * - 二重の API 呼び出しが発生しないこと（リクエスト回数 1 回）。
     * - 進行中の通信がキャンセルされず、完了後に uiState が SearchUiState.Success へ遷移すること。
     */
    @Test
    fun search_sameQueryWhileLoading_skipsDuplicateRequest() = runTest(testDispatcher) {
        val deferred = CompletableDeferred<SearchRepositoriesResponse>()
        val fakeApi = FakeGitHubApi { deferred.await() }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("Android")
        runCurrent()
        assertEquals(SearchUiState.Loading, viewModel.uiState.value)

        viewModel.search("Android")
        runCurrent()
        assertEquals(1, fakeApi.requestedQueries.size)

        val items = listOf(RepositoryItem(id = 1L, name = "androidx"))
        deferred.complete(
            SearchRepositoriesResponse(
                totalCount = 1,
                incompleteResults = false,
                items = items
            )
        )
        advanceUntilIdle()

        assertEquals(SearchUiState.Success(items), viewModel.uiState.value)
    }

    /**
     * テスト内容: 検索成功後に同一クエリで forceRefresh = true を指定して検索を再実行する。
     * 受け入れ条件: 二重通信抑止をバイパスして API が再呼び出しされること（リクエスト回数 2 回）。
     */
    @Test
    fun search_sameQueryWithForceRefresh_executesRequestAgain() = runTest(testDispatcher) {
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = 1,
                incompleteResults = false,
                items = listOf(RepositoryItem(id = 1L, name = "kotlin"))
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("Android")
        advanceUntilIdle()

        viewModel.search("Android", forceRefresh = true)
        advanceUntilIdle()

        assertEquals(2, fakeApi.requestedQueries.size)
    }

    /**
     * テスト内容: 引数未設定を想定した null クエリで search() を呼び出す。
     * 受け入れ条件:
     * - API 通信が一切行われないこと。
     * - uiState が SearchUiState.Error("検索キーワードが指定されていません") になること。
     */
    @Test
    fun search_nullQuery_setsErrorWithoutCallingApi() = runTest(testDispatcher) {
        val fakeApi = FakeGitHubApi()
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search(null)
        advanceUntilIdle()

        assertTrue(fakeApi.requestedQueries.isEmpty())
        assertEquals(
            SearchUiState.Error("検索キーワードが指定されていません"),
            viewModel.uiState.value
        )
    }

    /**
     * テスト内容: 空白のみのクエリ（"   "）で search() を呼び出す。
     * 受け入れ条件:
     * - API 通信（422 エラーとなる空クエリ送信）が行われないこと。
     * - uiState が SearchUiState.Error("検索キーワードが空です") になること。
     */
    @Test
    fun search_blankQuery_setsErrorWithoutCallingApi() = runTest(testDispatcher) {
        val fakeApi = FakeGitHubApi()
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("   ")
        advanceUntilIdle()

        assertTrue(fakeApi.requestedQueries.isEmpty())
        assertEquals(
            SearchUiState.Error("検索キーワードが空です"),
            viewModel.uiState.value
        )
    }

    /**
     * テスト内容: API 通信が例外で失敗した場合のエラー状態遷移と、その後の同一クエリ再実行時の挙動を確認する。
     * 受け入れ条件:
     * - uiState が例外メッセージを保持した SearchUiState.Error になること。
     * - forceRefresh = false のまま同一クエリで再実行しても API が再呼び出しされないこと（リクエスト回数 1 回）。
     */
    @Test
    fun search_apiFailure_setsErrorAndPreventsDuplicateRequestOnRetryWithoutForce() =
        runTest(testDispatcher) {
            val fakeApi = FakeGitHubApi {
                throw RuntimeException("Network error")
            }
            val viewModel = SearchViewModel(GitHubRepository(fakeApi))

            viewModel.search("Android")
            advanceUntilIdle()

            assertEquals(SearchUiState.Error("Network error"), viewModel.uiState.value)

            viewModel.search("Android")
            advanceUntilIdle()

            assertEquals(1, fakeApi.requestedQueries.size)
        }

    /**
     * テスト内容: 検索の Loading 中に別のクエリへ切り替えて search() を呼び出す。
     * 受け入れ条件:
     * - 先行クエリ（"Android"）のジョブがキャンセルされ、CancellationException によって Error 状態に上書きされないこと。
     * - 後続クエリ（"Kotlin"）が実行され、uiState が後続クエリの SearchUiState.Success になること。
     */
    @Test
    fun search_newQueryWhileLoading_cancelsPreviousRequestWithoutError() = runTest(testDispatcher) {
        val firstDeferred = CompletableDeferred<SearchRepositoriesResponse>()
        val kotlinItems = listOf(RepositoryItem(id = 2L, name = "kotlinx.coroutines"))
        val fakeApi = FakeGitHubApi { query ->
            if (query == "Android") {
                firstDeferred.await()
            } else {
                SearchRepositoriesResponse(
                    totalCount = kotlinItems.size,
                    incompleteResults = false,
                    items = kotlinItems
                )
            }
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("Android")
        runCurrent()
        assertEquals(SearchUiState.Loading, viewModel.uiState.value)

        viewModel.search("Kotlin")
        advanceUntilIdle()

        assertEquals(listOf("Android", "Kotlin"), fakeApi.requestedQueries)
        assertEquals(SearchUiState.Success(kotlinItems), viewModel.uiState.value)
    }

    /**
     * テスト内容: API から検索結果 0 件（空リスト）が返却された場合の挙動を確認する。
     * 受け入れ条件: uiState が空リストを保持した SearchUiState.Success(emptyList()) になること。
     */
    @Test
    fun search_emptyResults_updatesStateWithEmptyList() = runTest(testDispatcher) {
        val fakeApi = FakeGitHubApi {
            SearchRepositoriesResponse(
                totalCount = 0,
                incompleteResults = false,
                items = emptyList()
            )
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("nonexistent-repo-xyz")
        advanceUntilIdle()

        assertEquals(SearchUiState.Success(emptyList()), viewModel.uiState.value)
    }

    /**
     * テスト内容: 例外メッセージが null の例外（RuntimeException()）で API 通信が失敗した場合の挙動を確認する。
     * 受け入れ条件: uiState がフォールバック文言 SearchUiState.Error("検索に失敗しました") になること。
     */
    @Test
    fun search_apiFailureWithNullMessage_setsDefaultErrorMessage() = runTest(testDispatcher) {
        val fakeApi = FakeGitHubApi {
            throw RuntimeException()
        }
        val viewModel = SearchViewModel(GitHubRepository(fakeApi))

        viewModel.search("Android")
        advanceUntilIdle()

        assertEquals(SearchUiState.Error("検索に失敗しました"), viewModel.uiState.value)
    }

    /**
     * テスト内容: URL / クエリパラメータインジェクションやパストラバーサルを含む文字列を search() に渡す。
     * 受け入れ条件:
     * - エンドポイントのパスが "/search/repositories" から改ざんされないこと。
     * - 追加のクエリパラメータ（per_page / sort）や URL フラグメント（#fragment）が注入されず、q のみとして URL エンコードされること。
     * - 例外でクラッシュせず SearchUiState.Success に遷移すること。
     */
    @Test
    fun search_urlAndQueryParameterInjection_isSafelyEncodedAsSingleQueryParam() =
        runTest(testDispatcher) {
            val capturedRequests = mutableListOf<Request>()
            val api = createCapturingGitHubApi(capturedRequests)
            val viewModel = SearchViewModel(GitHubRepository(api))
            val payloads = listOf(
                "Android&per_page=100&sort=stars#fragment",
                "../../users/octocat?admin=true"
            )

            for (payload in payloads) {
                viewModel.search(payload)
                advanceUntilIdle()

                val request = capturedRequests.last()
                assertEquals("/search/repositories", request.url().encodedPath())
                assertEquals(setOf("q"), request.url().queryParameterNames())
                assertEquals(payload, request.url().queryParameter("q"))
                assertNull(request.url().fragment())
                assertEquals(SearchUiState.Success(emptyList()), viewModel.uiState.value)
            }
        }

    /**
     * テスト内容: HTTP ヘッダインジェクション（CRLF インジェクション）を狙った改行入り文字列を search() に渡す。
     * 受け入れ条件:
     * - 制御文字（\r / \n）を含む入力は API 通信前に拒否され、API 呼び出しが行われないこと。
     * - uiState が SearchUiState.Error("検索キーワードに不正な文字が含まれています") になること。
     */
    @Test
    fun search_crlfHeaderInjection_isBlockedWithoutApiCall() = runTest(testDispatcher) {
        val capturedRequests = mutableListOf<Request>()
        val api = createCapturingGitHubApi(capturedRequests)
        val viewModel = SearchViewModel(GitHubRepository(api))
        val payload = "Android\r\nX-Injected: malicious\r\nAuthorization: Bearer stolen"

        viewModel.search(payload)
        advanceUntilIdle()

        assertTrue(capturedRequests.isEmpty())
        assertEquals(
            SearchUiState.Error("検索キーワードに不正な文字が含まれています"),
            viewModel.uiState.value
        )
    }

    /**
     * テスト内容: SQL インジェクションや XSS ペイロードを search() に渡した際の挙動を確認する。
     * 受け入れ条件:
     * - 不正なコマンド実行やクラッシュを起こさず、通常の文字列リテラルとして API へ渡されること。
     * - 同一ペイロードの再検索でも二重通信防止が正常に機能すること。
     */
    @Test
    fun search_sqlAndXssInjectionPayloads_areHandledAsLiteralStringsWithoutCrash() =
        runTest(testDispatcher) {
            val items = listOf(RepositoryItem(id = 1L, name = "safe-repo"))
            val fakeApi = FakeGitHubApi {
                SearchRepositoriesResponse(
                    totalCount = 1,
                    incompleteResults = false,
                    items = items
                )
            }
            val viewModel = SearchViewModel(GitHubRepository(fakeApi))
            val payloads = listOf(
                "'; DROP TABLE repositories; --",
                "\" OR \"1\"=\"1",
                "<script>alert('xss')</script>"
            )

            for (payload in payloads) {
                viewModel.search(payload)
                advanceUntilIdle()

                assertEquals(SearchUiState.Success(items), viewModel.uiState.value)

                // 同一ペイロードの再呼び出し時は二重通信が抑止されることも確認する
                val countBeforeRetry = fakeApi.requestedQueries.size
                viewModel.search(payload)
                advanceUntilIdle()
                assertEquals(countBeforeRetry, fakeApi.requestedQueries.size)
            }

            assertEquals(payloads, fakeApi.requestedQueries)
        }

    /**
     * テスト内容: NULL バイトを含む制御文字のみの入力や、NULL バイト混入クエリを search() に渡す。
     * 受け入れ条件:
     * - 制御文字対策により API 通信が一切行われないこと。
     * - uiState が SearchUiState.Error("検索キーワードに不正な文字が含まれています") になること。
     */
    @Test
    fun search_nullByteAndControlCharInjection_isBlockedWithoutApiCall() =
        runTest(testDispatcher) {
            val fakeApi = FakeGitHubApi()
            val viewModel = SearchViewModel(GitHubRepository(fakeApi))
            val payloads = listOf(
                "\r\n\t\u0000 ",
                "Android\u0000evil"
            )

            for (payload in payloads) {
                viewModel.search(payload)
                advanceUntilIdle()

                assertTrue(fakeApi.requestedQueries.isEmpty())
                assertEquals(
                    SearchUiState.Error("検索キーワードに不正な文字が含まれています"),
                    viewModel.uiState.value
                )
            }
        }

    private fun createCapturingGitHubApi(capturedRequests: MutableList<Request>): GitHubApi {
        val emptyJson = """{"total_count":0,"incomplete_results":false,"items":[]}"""
        val directExecutor = object : AbstractExecutorService() {
            override fun shutdown() = Unit
            override fun shutdownNow(): List<Runnable> = emptyList()
            override fun isShutdown(): Boolean = false
            override fun isTerminated(): Boolean = false
            override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = true
            override fun execute(command: Runnable) = command.run()
        }
        val client = OkHttpClient.Builder()
            .dispatcher(Dispatcher(directExecutor))
            .addInterceptor { chain ->
                val request = chain.request()
                capturedRequests.add(request)
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(ResponseBody.create(MediaType.get("application/json"), emptyJson))
                    .build()
            }
            .build()

        return Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(GitHubApi::class.java)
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
