package com.bookworms.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.StatsRepository
import com.bookworms.app.data.UserStats
import com.bookworms.app.data.load
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Year

class StatsViewModel(
    private val repository: StatsRepository = StatsRepository(),
) : ViewModel() {

    private val _stats = MutableStateFlow<LoadState<UserStats>>(LoadState.Loading)
    val stats: StateFlow<LoadState<UserStats>> = _stats.asStateFlow()

    // The year picked at the top of the screen. null = all time. Starts at this year.
    private val _year = MutableStateFlow<Int?>(Year.now().value)
    val year: StateFlow<Int?> = _year.asStateFlow()

    // true while the server is asked for another year – the old numbers stay on the screen until then.
    private val _updating = MutableStateFlow(false)
    val updating: StateFlow<Boolean> = _updating.asStateFlow()

    private var job: Job? = null

    fun selectYear(year: Int?) {
        if (year == _year.value) return
        _year.value = year
        refresh()
    }

    // Asked every time the screen opens: a book may have just been read or given back.
    // The numbers already on the screen stay while the server is asked again.
    fun refresh() {
        // Only the newest answer counts – a slow one for a year picked earlier mustn't come after it.
        job?.cancel()
        job = viewModelScope.launch {
            _updating.value = true
            val fresh = load { repository.stats(_year.value) }
            if (fresh is LoadState.Ready || _stats.value !is LoadState.Ready) _stats.value = fresh
            _updating.value = false
        }
    }
}
