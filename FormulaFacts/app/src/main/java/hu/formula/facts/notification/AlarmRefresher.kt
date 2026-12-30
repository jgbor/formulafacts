package hu.formula.facts.notification

import hu.formula.facts.data.datasource.FormulaOneRepository
import hu.formula.facts.data.settings.Settings
import hu.formula.facts.notification.scheduler.AlarmScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import javax.inject.Inject

class AlarmRefresher @Inject constructor(
    private val repository: FormulaOneRepository,
    private val settings: Settings,
    private val scheduler: AlarmScheduler,
) {
    suspend fun refresh() {
        if (!settings.isNotificationEnabled.first()) return
        val race = settings.raceEnabled.first()
        val qualifying = settings.qualifyingEnabled.first()
        val practice = settings.practiceEnabled.first()
        repository.getRacesOfSeason().last().forEach {
            if (race) scheduler.setRaceAlarm(it)
            if (qualifying) scheduler.setQualifyingAlarm(it)
            if (practice) scheduler.setPracticeAlarm(it)
        }
    }
}
