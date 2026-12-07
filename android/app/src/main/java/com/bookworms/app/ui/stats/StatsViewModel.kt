package com.bookworms.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.StatsRepository
import com.bookworms.app.data.UserStats
import com.bookworms.app.data.load
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StatsViewModel(
    private val repository: StatsRepository = StatsRepository(),
) : ViewModel() {

    private val _stats = MutableStateFlow<LoadState<UserStats>>(LoadState.Loading)
    val stats: StateFlow<LoadState<UserStats>> = _stats.asStateFlow()

    // Asked every time the screen opens: a book may have just been read or given back.
    // The numbers already on the screen stay while the server is asked again.
    fun refresh() {
        viewModelScope.launch {
            val fresh = load { repository.stats() }
            if (fresh is LoadState.Ready || _stats.value !is LoadState.Ready) _stats.value = fresh
        }
    }
}
