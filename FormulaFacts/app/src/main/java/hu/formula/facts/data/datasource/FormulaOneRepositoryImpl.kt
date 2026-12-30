package hu.formula.facts.data.datasource

import android.content.Context
import hu.formula.facts.connectivity.ConnectionState
import hu.formula.facts.connectivity.observeConnectivityAsFlow
import hu.formula.facts.data.room.repository.constructor.ConstructorLocalRepository
import hu.formula.facts.data.room.repository.driver.DriverLocalRepository
import hu.formula.facts.data.room.repository.grandPrix.GrandPrixLocalRepository
import hu.formula.facts.data.room.repository.season.SeasonLocalRepository
import hu.formula.facts.domain.model.Constructor
import hu.formula.facts.domain.model.Driver
import hu.formula.facts.domain.model.GrandPrix
import hu.formula.facts.domain.model.Season
import hu.formula.facts.domain.model.Standing
import hu.formula.facts.network.f1.FormulaService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toLocalDateTime
import java.time.LocalDate

class FormulaOneRepositoryImpl(
    private val driverLocalRepository: DriverLocalRepository,
    private val constructorLocalRepository: ConstructorLocalRepository,
    private val grandPrixLocalRepository: GrandPrixLocalRepository,
    private val seasonLocalRepository: SeasonLocalRepository,
    private val formulaService: FormulaService,
    private val context: Context
) : FormulaOneRepository {
    private fun <T> getData(
        networkCall: suspend () -> T,
        localCall: suspend () -> Flow<T>,
        saveLocally: suspend (T) -> Unit,
        showStoredFirst: Boolean = true,
    ): Flow<T> = cacheThenNetwork(
        isOnline = { context.observeConnectivityAsFlow().first() == ConnectionState.Available },
        local = { localCall().first() },
        network = networkCall,
        save = saveLocally,
        showStoredFirst = showStoredFirst,
    ).flowOn(Dispatchers.IO)

    private fun GrandPrix.sortResults(): GrandPrix {
        return this.copy(
            raceResults = this.raceResults?.sortedBy { it.position },
            qualifyingResults = this.qualifyingResults?.sortedBy { it.position },
            sprintResults = this.sprintResults?.sortedBy { it.position }
        )
    }

    private fun List<GrandPrix>.sortSeason(): List<GrandPrix> {
        return this.sortedBy { it.round }.map { it.sortResults() }
    }

    // Without a year the latest stored season counts: a new year starts before its standings.
    private fun localStandings(
        year: Int?,
        load: (Int) -> Flow<List<Standing>>,
    ): Flow<List<Standing>> = flow {
        val thisYear = LocalDate.now().year
        var standings = load(year ?: thisYear).first()
        if (standings.isEmpty() && year == null) standings = load(thisYear - 1).first()
        emit(standings.sortedBy { it.position })
    }

    override fun getNextGrandPrix(): Flow<GrandPrix?> {
        val today = LocalDate.now().toKotlinLocalDate()
        return getRacesOfSeason().map { season ->
            season.sortedBy { it.startTime }
                .firstOrNull { it.date() >= today }
                ?.sortResults()
        }
    }

    override fun getPreviousGrandPrix(): Flow<GrandPrix?> = flow {
        val today = LocalDate.now().toKotlinLocalDate()
        getRacesOfSeason().collect { season ->
            val previous = season.sortedByDescending { it.startTime }
                .firstOrNull { it.date() < today }
            if (previous != null) {
                emit(previous.sortResults())
            } else {
                // Before the first race of a year the last one of the year before is shown.
                emitAll(getRacesOfSeason(today.year - 1).map { races ->
                    races.maxByOrNull { it.startTime }?.sortResults()
                })
            }
        }
    }

    private fun GrandPrix.date() =
        startTime.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date

    override fun getDriverStandings(year: Int?): Flow<List<Standing>> {
        return getData(
            networkCall = { formulaService.getDriverStandings(year) },
            localCall = {
                localStandings(year) { seasonLocalRepository.getDriverStandings(it) }
            },
            saveLocally = { standings ->
                val season = year ?: standings.firstOrNull()?.season
                season?.let { seasonLocalRepository.saveDriverStandings(it, standings) }
            }
        )
    }

    override fun getConstructorStandings(year: Int?): Flow<List<Standing>> {
        return getData(
            networkCall = { formulaService.getConstructorStandings(year) },
            localCall = {
                localStandings(year) { seasonLocalRepository.getConstructorStandings(it) }
            },
            saveLocally = { standings ->
                val season = year ?: standings.firstOrNull()?.season
                season?.let { seasonLocalRepository.saveConstructorStandings(it, standings) }
            }
        )
    }

    override fun getRacesOfSeason(year: Int?): Flow<List<GrandPrix>> {
        val today = LocalDate.now().toKotlinLocalDate()
        return getData(
            networkCall = { formulaService.getRacesOfSeason(year) },
            localCall = {
                grandPrixLocalRepository.getRacesOfSeason(year ?: today.year).map {
                    it.sortSeason()
                }
            },
            saveLocally = { races ->
                grandPrixLocalRepository.saveRacesOfSeason(
                    races
                )
            }
        )
    }

    override fun getRaceResultsOfSeason(
        year: Int?,
        driverId: String?,
        constructorId: String?
    ): Flow<List<GrandPrix>> {
        val today = LocalDate.now().toKotlinLocalDate()
        return getData(
            networkCall = { formulaService.getRaceResultsOfSeason(year, driverId, constructorId) },
            localCall = {
                seasonLocalRepository.getResultsOfSeason(
                    year ?: today.year,
                    driverId,
                    constructorId
                ).map {
                    it.sortSeason()
                }
            },
            saveLocally = { results ->
                seasonLocalRepository.saveResultsOfSeason(
                    year = year ?: today.year,
                    results
                )
            }
        )
    }

    override fun getAllSeasons(): Flow<List<Season>> {
        return getData(
            networkCall = { formulaService.getSeasons() },
            localCall = { seasonLocalRepository.getAllSeasons() },
            saveLocally = { seasons ->
                seasonLocalRepository.saveSeasons(seasons)
            }
        )
    }

    override fun getDriversOfSeason(year: Int?): Flow<List<Driver>> {
        val today = LocalDate.now().toKotlinLocalDate()
        return getData(
            networkCall = { formulaService.getDriversInSeason(year) },
            localCall = { seasonLocalRepository.getDriversBySeason(year ?: today.year) },
            saveLocally = { drivers ->
                val season = formulaService.getSeasons().first { it.year == (year ?: today.year) }
                seasonLocalRepository.saveParticipantsForSeason(season, drivers = drivers)
            }
        )
    }

    override fun getConstructorsOfSeason(year: Int?): Flow<List<Constructor>> {
        val today = LocalDate.now().toKotlinLocalDate()
        return getData(
            networkCall = { formulaService.getConstructorsInSeason(year) },
            localCall = { seasonLocalRepository.getConstructorsBySeason(year ?: today.year) },
            saveLocally = { constructors ->
                val season = formulaService.getSeasons().first { it.year == (year ?: today.year) }
                seasonLocalRepository.saveParticipantsForSeason(season, constructors = constructors)
            }
        )
    }

    override fun getResultsOfGrandPrix(
        year: Int,
        round: Int,
        driverId: String?,
        constructorId: String?,
    ): Flow<GrandPrix?> {
        return getData(
            networkCall = {
                val race = formulaService.getRaceResults(year, round, driverId, constructorId)
                val sprint = formulaService.getSprintResults(year, round, driverId, constructorId)
                val qualifying =
                    formulaService.getQualifyingResults(year, round, driverId, constructorId)
                race?.copy(
                    sprintResults = sprint?.sprintResults,
                    qualifyingResults = qualifying?.qualifyingResults
                ) ?: sprint?.copy(
                    qualifyingResults = qualifying?.qualifyingResults
                ) ?: qualifying
            },
            localCall = {
                if (driverId != null) {
                    grandPrixLocalRepository.getGpResultOfDriver(year, round, driverId).map {
                        it.sortResults()
                    }
                } else if (constructorId != null) {
                    grandPrixLocalRepository.getGpResultOfConstructor(year, round, constructorId)
                        .map {
                            it.sortResults()
                        }
                } else {
                    grandPrixLocalRepository.getResultsOfGP(year, round).map {
                        it?.sortResults()
                    }
                }
            },
            saveLocally = { grandPrix ->
                grandPrix?.let { grandPrixLocalRepository.saveResultsOfGrandPrix(it) }
            }
        )
    }

    override fun getSeasonsOfDriver(driver: Driver): Flow<List<Season>> {
        return getData(
            networkCall = { formulaService.getDriverSeasons(driver.id) },
            localCall = { driverLocalRepository.getSeasonsOfDriver(driver.id) },
            saveLocally = { seasons ->
                driverLocalRepository.saveSeasonsOfDriver(driver, seasons)
            },
            // Loading a season's drivers stores that single season for each of them.
            showStoredFirst = false
        )
    }

    override fun getSeasonsOfConstructor(constructor: Constructor): Flow<List<Season>> {
        return getData(
            networkCall = { formulaService.getConstructorSeasons(constructor.id) },
            localCall = { constructorLocalRepository.getSeasonsOfConstructor(constructor.id) },
            saveLocally = { seasons ->
                constructorLocalRepository.saveSeasonsOfConstructor(constructor, seasons)
            },
            showStoredFirst = false
        )
    }
}
