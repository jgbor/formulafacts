package hu.formula.facts.data.datasource

import hu.formula.facts.domain.model.Constructor
import hu.formula.facts.domain.model.Driver
import hu.formula.facts.domain.model.GrandPrix
import hu.formula.facts.domain.model.Season
import hu.formula.facts.domain.model.Standing
import kotlinx.coroutines.flow.Flow

interface FormulaOneRepository {
    fun getNextGrandPrix(): Flow<GrandPrix?>

    fun getPreviousGrandPrix(): Flow<GrandPrix?>

    fun getDriverStandings(year: Int? = null): Flow<List<Standing>>

    fun getConstructorStandings(year: Int? = null): Flow<List<Standing>>

    fun getRacesOfSeason(year: Int? = null): Flow<List<GrandPrix>>

    fun getRaceResultsOfSeason(
        year: Int? = null,
        driverId: String? = null,
        constructorId: String? = null
    ): Flow<List<GrandPrix>>

    fun getAllSeasons(): Flow<List<Season>>

    fun getDriversOfSeason(year: Int? = null): Flow<List<Driver>>

    fun getConstructorsOfSeason(year: Int? = null): Flow<List<Constructor>>

    fun getResultsOfGrandPrix(
        year: Int,
        round: Int,
        driverId: String? = null,
        constructorId: String? = null
    ): Flow<GrandPrix?>

    fun getSeasonsOfDriver(driver: Driver): Flow<List<Season>>

    fun getSeasonsOfConstructor(constructor: Constructor): Flow<List<Season>>
}
