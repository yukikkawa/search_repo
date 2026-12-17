package com.example.searchrepo.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment

/**
 * APIパラメータとなるクエリ文字列を受け取れる Fragment
 */
class SearchFragment : Fragment() {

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

        // ComposeView を返し Compose の画面を表示する
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )

            // query を SearchScreen に渡す
            setContent {
                SearchScreen(query = query)
            }
        }
    }
}