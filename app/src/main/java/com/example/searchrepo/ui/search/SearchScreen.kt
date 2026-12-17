package com.example.searchrepo.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
/**
 * 検索結果画面を表示する
 *
 * @param query 検索したい文字列
 */
fun SearchScreen(query: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "検索クエリ",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = query,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}