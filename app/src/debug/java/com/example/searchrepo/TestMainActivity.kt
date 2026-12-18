package com.example.searchrepo

import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.searchrepo.data.GitHubRepository
import com.example.searchrepo.ui.search.SearchFragment
import com.example.searchrepo.ui.search.SearchViewModel

class TestMainActivity : MainActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        supportFragmentManager.fragmentFactory =
            TestSearchFragmentFactory(repository)

        super.onCreate(savedInstanceState)
    }

    companion object {
        lateinit var repository: GitHubRepository
    }

    private class TestSearchFragmentFactory(
        private val repository: GitHubRepository
    ) : FragmentFactory() {

        override fun instantiate(
            classLoader: ClassLoader,
            className: String
        ): Fragment {
            if (className == SearchFragment::class.java.name) {
                return SearchFragment().apply {
                    viewModelFactory = object : ViewModelProvider.Factory {
                        override fun <T : ViewModel> create(
                            modelClass: Class<T>
                        ): T {
                            @Suppress("UNCHECKED_CAST")
                            return SearchViewModel(repository) as T
                        }
                    }
                }
            }

            return super.instantiate(classLoader, className)
        }
    }
}