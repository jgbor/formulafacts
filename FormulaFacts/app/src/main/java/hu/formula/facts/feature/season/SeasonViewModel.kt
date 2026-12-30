package hu.formula.facts.feature.season

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.formula.facts.data.datasource.FormulaOneRepository
import hu.formula.facts.data.util.orNull
import hu.formula.facts.feature.base.ViewModelBase
import hu.formula.facts.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SeasonViewModel @Inject constructor(
    private val repository: FormulaOneRepository,
    savedStateHandle: SavedStateHandle
) : ViewModelBase() {
    private val _state = MutableStateFlow<SeasonState>(SeasonState.Loading)
    val state = _state.asStateFlow()

    private val args = savedStateHandle.toRoute<Routes.SeasonRoute>()

    private var loading: Job? = null

    init {
        Firebase.analytics.logEvent(
            FirebaseAnalytics.Event.VIEW_ITEM,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.ITEM_ID, args.year.toString())
                putString(FirebaseAnalytics.Param.ITEM_NAME, args.year.toString())
                putString(FirebaseAnalytics.Param.CONTENT_TYPE, "season")
            }
        )
        loadData()
    }

    override fun loadData() {
        loading?.cancel()
        loading = viewModelScope.launch(Dispatchers.IO) {
            _state.update { SeasonState.Loading }

            val year = args.year
            combine(
                repository.getAllSeasons().orNull(),
                repository.getRacesOfSeason(year).orNull(),
                repository.getRaceResultsOfSeason(year).orNull(),
                repository.getDriverStandings(year).orNull(),
                repository.getConstructorStandings(year).orNull(),
            ) { seasons, races, raceResults, driverStandings, constructorStandings ->
                val racesWithResults = races?.map { race ->
                    race.copy(
                        raceResults = raceResults?.find {
                            race.season == it.season && race.round == it.round
                        }?.raceResults
                    )
                }
                SeasonState.Success(
                    seasons?.firstOrNull { it.year == year },
                    racesWithResults?.takeIf { it.isNotEmpty() },
                    driverStandings?.takeIf { it.isNotEmpty() },
                    constructorStandings?.takeIf { it.isNotEmpty() }
                )
            }.collect { loaded ->
                _state.value = loaded
            }
        }
    }
}
