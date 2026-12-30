package hu.formula.facts.feature.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.formula.facts.data.datasource.FormulaOneRepository
import hu.formula.facts.data.util.orNull
import hu.formula.facts.domain.model.Constructor
import hu.formula.facts.domain.model.Driver
import hu.formula.facts.domain.model.Season
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val repository: FormulaOneRepository
) : ViewModel() {
    private val _state = MutableStateFlow<F1DrawerState>(F1DrawerState.Closed)
    val state = _state.asStateFlow()

    fun onEvent(event: F1DrawerEvent) {
        when (event) {
            is F1DrawerEvent.OpenDrawer -> {
                loadData()
            }
        }
    }

    private fun loadData() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { F1DrawerState.Loading }
            combine(
                repository.getAllSeasons().orNull(),
                repository.getDriversOfSeason().orNull(),
                repository.getConstructorsOfSeason().orNull(),
            ) { seasons, drivers, teams ->
                F1DrawerState.Opened(seasons, drivers, teams)
            }.collect { loaded ->
                _state.value = loaded
            }
        }
    }
}
