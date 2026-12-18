# search_repo

GitHub REST APIを利用したリポジトリ検索結果画面を一覧表示する Android アプリ

## 機能要件

1. APIパラメータとなるクエリ文字列を受け取れること
2. 受け取ったクエリ文字列を画面に表示できること
3. GitHub REST APIのSearch APIを利用し、リポジトリの検索結果をリストで画面に表示できること

### 開発環境

| 項目 | 設定値 |
| --- | --- |
| `compileSdkVersion` | 34 |
| `minSdkVersion` | 26 |
| `targetSdkVersion` | 34 |
| UI フレームワーク | Jetpack Compose (Material 3 / `ComposeView`) |
| 言語 | Kotlin (`2.0.21`) |
| AGP / Gradle | `8.5.2` / `8.7` |
| 主なライブラリ | AndroidX Fragment (`1.8.5`), Lifecycle (`2.8.7`), Retrofit (`2.11.0`) + Gson |

---

## テスト要件

外部ネットワーク（GitHub API）に依存せず決定的に検証するため、`GitHubApi` を差し替え可能なフェイク実装（`FakeGitHubApi`）を用いて ViewModel・Compose UI・Fragment・Activity をテストしています。

### 1. ユニットテスト（`SearchViewModelTest`）

対象: `app/src/test/java/com/example/searchrepo/ui/search/SearchViewModelTest.kt`（15件）

| テストメソッド | テスト内容 | 受け入れ条件 |
| --- | --- | --- |
| `initialState_isIdle` | ViewModel 生成直後の初期状態を確認 | 検索実行前の `uiState` が `SearchUiState.Idle` であること |
| `search_success_updatesStateWithRepositoriesAndTrimsQuery` | 前後空白付きクエリでの検索成功を確認 | API へ前後空白除去済みクエリ（`"Android"`）が渡され、`uiState` が `SearchUiState.Success` になること |
| `search_sameQueryAfterSuccess_skipsDuplicateRequest` | 検索成功後の同一クエリ再実行（画面回転等）を確認 | API が再呼び出しされず（1回のみ）、`Success` 状態が維持されること |
| `search_sameQueryWhileLoading_skipsDuplicateRequest` | `Loading` 中の同一クエリ再実行を確認 | 二重の API 呼び出しが発生せず、進行中の通信完了後に `Success` へ遷移すること |
| `search_sameQueryWithForceRefresh_executesRequestAgain` | `forceRefresh = true` 指定時の再検索を確認 | 二重通信抑止をバイパスし、API が再呼び出しされること（2回） |
| `search_nullQuery_setsErrorWithoutCallingApi` | 引数未設定（`null`）時の挙動を確認 | API 通信を行わず、`Error("検索キーワードが指定されていません")` になること |
| `search_blankQuery_setsErrorWithoutCallingApi` | 空白のみのクエリ（`"   "`）時の挙動を確認 | API 通信を行わず、`Error("検索キーワードが空です")` になること |
| `search_apiFailure_setsErrorAndPreventsDuplicateRequestOnRetryWithoutForce` | API 例外発生時とその後の同一クエリ再実行を確認 | 例外メッセージ入りの `Error` になり、通常再実行では API が再呼び出しされないこと（1回） |
| `search_newQueryWhileLoading_cancelsPreviousRequestWithoutError` | `Loading` 中の別クエリ切り替えを確認 | 先行ジョブがキャンセルされて `Error` に上書きされず、後続クエリの `Success` になること |
| `search_emptyResults_updatesStateWithEmptyList` | API から検索結果 0 件（空リスト）が返却された場合を確認 | `uiState` が `SearchUiState.Success(emptyList())` になること |
| `search_apiFailureWithNullMessage_setsDefaultErrorMessage` | 例外メッセージが `null` の API 例外発生時を確認 | フォールバック文言 `Error("検索に失敗しました")` になること |
| `search_urlAndQueryParameterInjection_isSafelyEncodedAsSingleQueryParam` | URL・クエリパラメータインジェクションやパストラバーサルを含む文字列を検索クエリに指定 | エンドポイントのパスが維持され、追加パラメータやフラグメントが注入されず、入力全体が `q` の値として安全にエンコードされること |
| `search_crlfHeaderInjection_isBlockedWithoutApiCall` | CRLF（改行）を含む入力によるHTTPヘッダインジェクションを確認 | API通信前に入力が拒否され、所定のエラー状態になること |
| `search_sqlAndXssInjectionPayloads_areHandledAsLiteralStringsWithoutCrash` | SQLインジェクション・XSSを想定した文字列を検索クエリに指定 | 不正なコマンド実行やクラッシュが発生せず、文字列として扱われ、同一クエリの重複通信も抑止されること |
| `search_nullByteAndControlCharInjection_isBlockedWithoutApiCall` | NULLバイトや制御文字を含む入力を確認 | API通信前に入力が拒否され、所定のエラー状態になること |

### 2. Compose UI テスト（`SearchScreenTest`）

対象: `app/src/androidTest/java/com/example/searchrepo/ui/search/SearchScreenTest.kt`（6件）

| テストメソッド | テスト内容 | 受け入れ条件 |
| --- | --- | --- |
| `displaysQueryAndRepositoryNamesOnSuccess` | クエリ `"Android"` 指定での検索成功表示を確認 | `"検索キーワード：Android"` と取得した各リポジトリの `name` が画面に表示されること |
| `displaysLoadingIndicatorWhileFetching` | 通信待機中から完了までの表示遷移を確認 | 完了前はインジケータが表示され、完了後はリポジトリ名が表示されること |
| `displaysUnsetHeaderAndErrorWhenQueryIsNull` | 引数未設定（`null`）時の画面表示を確認 | `"検索キーワード：未設定"` と `"エラー：検索キーワードが指定されていません"` が表示されること |
| `displaysErrorWhenQueryIsBlank` | 空白クエリ（`"   "`）時の画面表示を確認 | `"エラー：検索キーワードが空です"` が表示されること |
| `displaysErrorWhenApiFails` | API 例外発生時の画面表示を確認 | `"エラー：API error"` が画面に表示されること |
| `displaysHeaderWithoutErrorWhenResultsAreEmpty` | 検索結果 0 件（空リスト）時の画面表示を確認 | エラーやインジケータが出ず、ヘッダー（`"検索キーワード：Android"`）が表示されること |

### 3. Fragment 結合テスト（`SearchFragmentTest`）

対象: `app/src/androidTest/java/com/example/searchrepo/ui/search/SearchFragmentTest.kt`（2件）

| テストメソッド | テスト内容 | 受け入れ条件 |
| --- | --- | --- |
| `newInstance_withAndroidQuery_displaysResultsAndSkipsDuplicateRequestOnRecreate` | `SearchFragment.newInstance("Android")` で起動し、`recreate()`（画面回転相当）を実行 | 引数 `"Android"` が取り出されて画面と検索結果が表示され、`recreate()` 後も二重通信せず表示が維持されること（API 呼び出し 1 回） |
| `launchWithoutArguments_displaysUnsetHeaderAndErrorWithoutCallingApi` | 引数なし（`fragmentArgs = null`）で `SearchFragment` を起動 | クラッシュせず API 通信も行われず、`"検索キーワード：未設定"` と `"エラー：検索キーワードが指定されていません"` が表示されること |

### 4. Activity 結合テスト（`MainActivityTest`）

対象: `app/src/androidTest/java/com/example/searchrepo/MainActivityTest.kt`（1件）

| テストメソッド | テスト内容 | 受け入れ条件 |
| --- | --- | --- |
| `launch_displaysSearchResultsAndSkipsDuplicateRequestOnRecreate` | テスト用 `TestMainActivity` から実際の `MainActivity` の起動処理を通し、Fragment の生成・表示と Activity の再生成を確認 | `MainActivity` 起動時に `SearchFragment` へ検索キーワード `"Android"` が渡され、Fake API の検索結果（`okhttp`、`retrofit`）が表示されること。Activity 再生成後も表示が維持され、API の二重通信が発生しないこと（呼び出し 1 回） |

`TestMainActivity` は `app/src/debug/java/com/example/searchrepo/` に配置し、`app/src/debug/AndroidManifest.xml` に登録します。これにより、テスト対象アプリと同じプロセスでテスト用 Activity を起動します。GitHub API への実通信は行わず、`FakeGitHubApi` を使用します。

### テスト実行コマンド

```bash
# ユニットテスト
./gradlew :app:testDebugUnitTest

# Compose UI / Fragment テスト（接続中の端末またはエミュレータが必要）
./gradlew :app:connectedDebugAndroidTest
```
