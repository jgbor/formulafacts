package hu.formula.facts.feature.driver

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.formula.facts.data.datasource.FormulaOneRepository
import hu.formula.facts.data.util.orNull
import hu.formula.facts.domain.model.Driver
import hu.formula.facts.feature.base.ViewModelBase
import hu.formula.facts.navigation.CustomNavType
import hu.formula.facts.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.reflect.typeOf

@HiltViewModel
class DriverViewModel @Inject constructor(
    private val repository: FormulaOneRepository,
    savedStateHandle: SavedStateHandle
) : ViewModelBase() {
    private val _state = MutableStateFlow<DriverState>(DriverState.Loading)
    val state = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<DriverUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    private val args = savedStateHandle.toRoute<Routes.DriverRoute>(
        typeMap = mapOf(typeOf<Driver>() to CustomNavType.DriverType)
    )

    private var loading: Job? = null

    init {
        Firebase.analytics.logEvent(
            FirebaseAnalytics.Event.VIEW_ITEM,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.ITEM_ID, args.driver.id)
                putString(FirebaseAnalytics.Param.ITEM_NAME, args.driver.fullName)
                putString(FirebaseAnalytics.Param.CONTENT_TYPE, "driver")
            }
        )
        loadData()
    }

    fun onEvent(event: DriverEvent) {
        when (event) {
            is DriverEvent.ExpandCard -> loadRacesOfSeason(event.season)
            is DriverEvent.LoadStandings -> loadStandings(event.season)
        }
    }

    override fun loadData() {
        loading?.cancel()
        loading = viewModelScope.launch(Dispatchers.IO) {
            _state.update { DriverState.Loading }
            val driver = args.driver
            repository.getSeasonsOfDriver(driver).orNull().collect { seasons ->
                _state.update {
                    val loaded = it as? DriverState.Success ?: DriverState.Success(driver, null)
                    loaded.copy(seasons = seasons?.reversed())
                }
            }
        }
    }

    private fun loadStandings(year: Int) {
        val currentState = state.value as? DriverState.Success ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (currentState.standings[year] != null) {
                _uiEvent.emit(DriverUiEvent.LoadedStanding(year))
                return@launch
            }

            repository.getDriverStandings(year).orNull().collect { standings ->
                val standingInYear =
                    standings?.firstOrNull { it.driver?.id == currentState.driver.id }
                _state.update {
                    (it as? DriverState.Success)?.copy(
                        standings = it.standings + (year to standingInYear)
                    ) ?: it
                }
                _uiEvent.emit(DriverUiEvent.LoadedStanding(year))
            }
        }
    }

    private fun loadRacesOfSeason(year: Int) {
        val currentState = state.value as? DriverState.Success ?: return
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                repository.getRacesOfSeason(year).orNull(),
                repository.getRaceResultsOfSeason(
                    year,
                    driverId = currentState.driver.id
                ).orNull(),
            ) { races, results ->
                races?.map { race ->
                    race.copy(
                        raceResults = results?.find {
                            race.season == it.season && race.round == it.round
                        }?.raceResults
                    )
                }
            }.collect { resultsOfYear ->
                _state.update {
                    (it as? DriverState.Success)?.copy(
                        raceResults = it.raceResults + (year to resultsOfYear)
                    ) ?: it
                }
            }
        }
    }
}
