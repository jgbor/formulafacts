package hu.formula.facts.network.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

@Serializable
data class JolpicaAnswer<T>(
    @SerialName("MRData")
    val data: MRData<T>
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MRData<T>(
    val xmlns: String? = null,
    val series: String = "f1",
    val url: String,
    val limit: String,
    val offset: String,
    val total: String,
    // Each endpoint names its table differently.
    @JsonNames("DriverTable", "ConstructorTable", "RaceTable", "StandingsTable", "SeasonTable")
    val table: T,
)
