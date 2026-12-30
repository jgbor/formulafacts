package hu.formula.facts.feature.constructor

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
import hu.formula.facts.domain.model.Constructor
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
class ConstructorViewModel @Inject constructor(
    private val repository: FormulaOneRepository,
    savedStateHandle: SavedStateHandle
) : ViewModelBase() {

    private val _state = MutableStateFlow<ConstructorState>(ConstructorState.Loading)
    val state = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<ConstructorUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    private val args = savedStateHandle.toRoute<Routes.ConstructorRoute>(
        typeMap = mapOf(typeOf<Constructor>() to CustomNavType.ConstructorType)
    )

    private var loading: Job? = null

    init {
        Firebase.analytics.logEvent(
            FirebaseAnalytics.Event.VIEW_ITEM,
            Bundle().apply {
                putString(FirebaseAnalytics.Param.ITEM_ID, args.constructor.id)
                putString(FirebaseAnalytics.Param.ITEM_NAME, args.constructor.name)
                putString(FirebaseAnalytics.Param.CONTENT_TYPE, "constructor")
            }
        )
        loadData()
    }

    fun onEvent(event: ConstructorEvent) {
        when (event) {
            is ConstructorEvent.ExpandCard -> loadRacesOfSeason(event.season)
            is ConstructorEvent.LoadStandings -> loadStandings(event.season)
        }
    }

    override fun loadData() {
        loading?.cancel()
        loading = viewModelScope.launch(Dispatchers.IO) {
            _state.update { ConstructorState.Loading }
            val constructor = args.constructor
            repository.getSeasonsOfConstructor(constructor).orNull().collect { seasons ->
                _state.update {
                    val loaded = it as? ConstructorState.Success ?: ConstructorState.Success(constructor, null)
                    loaded.copy(seasons = seasons?.reversed())
                }
            }
        }
    }

    private fun loadStandings(year: Int) {
        val currentState = state.value as? ConstructorState.Success ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (currentState.standings[year] != null) {
                _uiEvent.emit(ConstructorUiEvent.LoadedStanding(year))
                return@launch
            }

            repository.getConstructorStandings(year).orNull().collect { standings ->
                val standingInYear =
                    standings?.firstOrNull { it.constructor?.id == currentState.constructor.id }
                _state.update {
                    (it as? ConstructorState.Success)?.copy(
                        standings = it.standings + (year to standingInYear)
                    ) ?: it
                }
                _uiEvent.emit(ConstructorUiEvent.LoadedStanding(year))
            }
        }
    }

    private fun loadRacesOfSeason(year: Int) {
        val currentState = state.value as? ConstructorState.Success ?: return
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                repository.getRacesOfSeason(year).orNull(),
                repository.getRaceResultsOfSeason(
                    year,
                    constructorId = currentState.constructor.id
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
                    (it as? ConstructorState.Success)?.copy(
                        raceResults = it.raceResults + (year to resultsOfYear)
                    ) ?: it
                }
            }
        }
    }
}
