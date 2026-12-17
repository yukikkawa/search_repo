package com.example.searchrepo.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.example.searchrepo.ui.search.SearchViewModel

/**
 * APIパラメータとなるクエリ文字列を受け取れる Fragment
 */
class SearchFragment : Fragment() {

    private val viewModel: SearchViewModel by viewModels()

    companion object {
        private const val ARG_QUERY = "query"

        fun newInstance(query: String): SearchFragment {
            // Fragment に引数を渡す
            return SearchFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_QUERY, query)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Fragment に渡された引数を取得する
        val query = requireArguments().getString(ARG_QUERY).orEmpty()

        // ComposeView を生成する
        return ComposeView(requireContext()).apply {

            // Compose のライフサイクルを設定する
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )

            // Compose の画面を設定する
            setContent {
                SearchScreen(
                    query = query,
                    viewModel = viewModel
                )
            }
        }
    }
}