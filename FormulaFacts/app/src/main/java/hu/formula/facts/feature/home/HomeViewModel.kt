package hu.formula.facts.feature.home

import android.os.Bundle
import androidx.lifecycle.viewModelScope
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.formula.facts.data.datasource.FormulaOneRepository
import hu.formula.facts.data.settings.Settings
import hu.formula.facts.data.util.orNull
import hu.formula.facts.domain.util.SessionType
import hu.formula.facts.feature.base.ViewModelBase
import hu.formula.facts.notification.AlarmRefresher
import hu.formula.facts.notification.scheduler.AlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: FormulaOneRepository,
    private val settings: Settings,
    private val notificationAlarmScheduler: AlarmScheduler,
    private val alarmRefresher: AlarmRefresher
) : ViewModelBase() {
    private val _state = MutableStateFlow<HomeState>(HomeState.Loading)
    val state = _state.asStateFlow()

    private var loading: Job? = null

    init {
        refreshAlarms()
        loadData()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.ChangeNotification -> {
                if (event.enabled) {
                    setAlarms(event.type)
                } else {
                    cancelAlarms(event.type)
                }
            }

        }
    }

    override fun loadData() {
        loading?.cancel()
        loading = viewModelScope.launch(Dispatchers.IO) {
            _state.update { HomeState.Loading }
            combine(
                repository.getNextGrandPrix().orNull(),
                repository.getPreviousGrandPrix().orNull(),
                repository.getDriverStandings().orNull(),
                repository.getConstructorStandings().orNull(),
            ) { nextGp, previousGp, driverStandings, constructorStandings ->
                HomeState.Success(
                    nextGp = nextGp,
                    previousGp = previousGp,
                    driverStandings = driverStandings,
                    constructorStandings = constructorStandings,
                    raceNotification = settings.raceEnabled.first(),
                    practiceNotification = settings.practiceEnabled.first(),
                    qualifyingNotification = settings.qualifyingEnabled.first()
                )
            }.collect { loaded ->
                _state.value = loaded
            }
        }
    }

    private fun refreshAlarms() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { alarmRefresher.refresh() }
                .onFailure { Timber.e(it, "Refreshing the alarms failed") }
        }
    }

    private fun cancelAlarms(type: SessionType) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val season = repository.getRacesOfSeason().last()
                for (race in season) {
                    when (type) {
                        SessionType.PRACTICE -> notificationAlarmScheduler.cancelPracticeAlarm(race)
                        SessionType.QUALIFYING -> notificationAlarmScheduler.cancelQualifyingAlarm(race)
                        SessionType.RACE -> notificationAlarmScheduler.cancelRaceAlarm(race)
                    }
                }
                saveNotification(type, false)
            }.onFailure { Timber.e(it, "Cancelling the alarms failed") }
        }
    }

    private fun setAlarms(type: SessionType) {
        if (state.value is HomeState.Loading) return
        viewModelScope.launch(Dispatchers.IO) {
            Firebase.analytics.logEvent(
                "SetNotifications",
                Bundle().apply {
                    putString("SessionType", type.name)
                }
            )

            val season = repository.getRacesOfSeason().last()
            for (race in season) {
                when (type) {
                    SessionType.PRACTICE -> notificationAlarmScheduler.setPracticeAlarm(race)
                    SessionType.QUALIFYING -> notificationAlarmScheduler.setQualifyingAlarm(race)
                    SessionType.RACE -> notificationAlarmScheduler.setRaceAlarm(race)
                }
            }
            saveNotification(type, true)
        }
    }

    private suspend fun saveNotification(type: SessionType, enabled: Boolean) {
        when (type) {
            SessionType.PRACTICE -> settings.savePractice(enabled)
            SessionType.QUALIFYING -> settings.saveQualifying(enabled)
            SessionType.RACE -> settings.saveRace(enabled)
        }
        _state.update {
            val success = it as HomeState.Success
            when (type) {
                SessionType.PRACTICE -> success.copy(practiceNotification = enabled)
                SessionType.QUALIFYING -> success.copy(qualifyingNotification = enabled)
                SessionType.RACE -> success.copy(raceNotification = enabled)
            }
        }
    }
}
