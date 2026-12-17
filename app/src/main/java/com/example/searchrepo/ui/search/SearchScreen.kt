
package com.example.searchrepo.ui.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.searchrepo.data.model.RepositoryItem

@Composable
/**
 * 検索結果画面を表示する
 *
 * @param query 検索したい文字列
 * @param viewModel ViewModel
 */
fun SearchScreen(
    query: String?,
    viewModel: SearchViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(query) {
        viewModel.search(query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        SearchHeader(query)

        Spacer(modifier = Modifier.height(16.dp))

        SearchContent(uiState)
    }
}

@Composable
private fun SearchHeader(query: String?) {
    val displayQuery = query ?: "未設定"
    Text(
        text = "検索キーワード：$displayQuery",
        style = MaterialTheme.typography.titleLarge
    )
}

@Composable
private fun SearchContent(uiState: SearchUiState) {
    when (uiState) {
        SearchUiState.Idle -> IdleContent()
        SearchUiState.Loading -> LoadingContent()
        is SearchUiState.Success -> SuccessContent(uiState.repositories)
        is SearchUiState.Error -> ErrorContent(uiState.message)
    }
}

@Composable
private fun IdleContent() {
    Text("検索待機中")
}

@Composable
private fun LoadingContent() {
    CircularProgressIndicator()
}

@Composable
private fun SuccessContent(repositories: List<RepositoryItem>) {
    Column {
        LazyColumn {
            items(
                items = repositories,
                key = { it.id }
            ) { repository ->
                RepositoryItemCard(repository)
            }
        }
    }
}

@Composable
private fun RepositoryItemCard(repository: RepositoryItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = repository.name,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun ErrorContent(message: String) {
    Text(
        text = "エラー：$message",
        color = MaterialTheme.colorScheme.error
    )
}
