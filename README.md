## Formula Facts

![App icon](./assets/icon.png)

**English** · [Magyar](#magyar)

## Introduction

A new Formula 1 season is about to start, which gave me the idea of an app that makes it easy to follow the results and to look up the data of earlier years, drivers and races. It is also good to always know when there is a Grand Prix on the weekend, and to be notified about it. Among the [public APIs](https://github.com/public-apis/public-apis) I found the Ergast F1 API, which is deprecated, so the app uses its successor, [jolpica-f1](https://github.com/jolpica/jolpica-f1).

## Download

Signed APKs are on the [Releases](https://github.com/jgbor/formulafacts/releases) page. Android 12 or later is required. The app collects usage data (Firebase Analytics) and crash reports (Firebase Crashlytics).

## Features

- Current driver and constructor standings
- Data of past seasons, constructors and drivers
- Race and qualifying results
- Notifications about the time of the next Grand Prix
- Offline mode: previously downloaded data stays available without a connection

Actors:

- User: the person using the app, presumably an F1 fan

User stories:

- The user wants to see the current driver and constructor standings
- The user wants to be notified when the next Grand Prix and its qualifying start
- The user wants to see the latest results to catch up on what they missed
- The user feels nostalgic and wants to look back at the results, drivers and constructors of earlier years

Use case diagram:

![Use case diagram](./assets/F1_app_use_case.png)

## Screen designs

### Home:

![Main screen A](./assets/MainScreenA.png)
![Main screen B](./assets/MainScreenB.png)
![Navigation drawer](./assets/NavDrawer.png)

### Season screen:

![Season screen](./assets/SeasonScreen.png)

### Race screen:

![GP Screen](./assets/NextGPScreen.png)

### Driver screen:

![Driver screen](./assets/DriverScreen.png)

### Constructor screen:

![Constructor screen](./assets/ConstructorScreen.png)

## Architecture

The app follows the MVI architecture: every screen has a state, exposed by its view model as a `StateFlow`, and user actions go back to the view model as events. The one-way data flow keeps the state predictable and easy to maintain. Dependencies are managed and injected with Hilt, the standard solution on Android.

Network communication goes through the `FormulaService` interface, implemented with Retrofit. Previously downloaded data can be shown offline; it is stored in a Room database. `FormulaOneRepository` joins the two: it serves the view models and decides which data source to use based on the network connection.

A DataStore keeps whether the user wants notifications about the next Grand Prix. Notifications are handled by a `BroadcastReceiver` and scheduled by the `NotificationAlarmScheduler` class. Alarms can be lost on restart, so `BootCompletedReceiver` sets them again.

## Commits on the branches

![Commits](./assets/branches.png)

## GitHub Actions

![GitHub Action](./assets/github_action.png)

## Networking

The API documentation is [here](https://github.com/jolpica/jolpica-f1/blob/main/docs/README.md). It has no public API description, so I wrote [openapi.yaml](openapi.yaml), which covers only the endpoints the app uses. The API always sends a response of the same shape, with several properties that are always present and the relevant data in optional elements. The `JolpicaAnswer` class represents these responses. It contains `MRData`, which holds the various results as nullable properties, so only the currently relevant one has a value.

The `JolpicaAPIRetrofit` interface contains the API endpoints and is implemented with Retrofit. The `FormulaService` interface contains the functions that start the network requests, implemented in `JolpicaApi`. This class maps the DTOs to domain models and, since the number of returned objects is limited, requests the rest when needed.

## Local database

The local database uses Room and stores:

- Drivers (`DriverEntity`)
- Constructors (`ConstructorEntity`)
- Race information (`RaceEntity`)
- Race results (`RaceResultEntity`)
- Qualifying results (`QualifyingResultEntity`)
- Seasons (`SeasonEntity`). A driver or constructor can compete in several seasons, so there are cross-reference tables (`DriverSeasonCrossRef`, `ConstructorSeasonCrossRef`).
- Driver standings (`DriverStandingEntity`). A driver can race for several teams in one year, so there is a cross-reference table between drivers and teams (`DriverStandingConstructorCrossRef`).
- Constructor standings (`ConstructorStandingEntity`)

Each main entity has a DAO with its queries and modifications (`ConstructorDao`, `DriverDao`, `RaceDao`, `SeasonDao`, `StandingDao`). Four type converters make it possible to store non-primitive types:

- `RaceTypeConverter`: converts the type of the race result (sprint, Grand Prix)
- `LocalDateConverter`: converts `LocalDate` values to `Long`
- `InstantConverter`: converts `Instant` values to `Long`
- `StandingKeyConverter`: converts the keys of the standings to `String`; a key combines the year and the position (for example 2023-1, 2023-2)

All of these are added to the abstract `FormulaOneDatabase` class, from which Room generates the database. Four local repositories handle the main kinds of data (`DriverLocalRepository`, `ConstructorLocalRepository`, `GrandPrixLocalRepository`, `SeasonLocalRepository`).

## Data source

The `FormulaOneRepository` interface contains the queries that the view models call. `FormulaOneRepositoryImpl` implements it and handles both the local and the remote data source: it checks the internet connection and uses the remote source if there is one, otherwise the local one. Its `getData()` function requests the data from the remote source and saves it to the database on success; without a connection or on an error it uses the local data.

Everything reaches the view models through dependency injection, including the local repositories and the service used by `FormulaOneRepositoryImpl`.

## UI and business logic

A video of the app is [here](https://youtu.be/3-tWH6ZTa4I).

## Analytics

Google Analytics tracks which teams, drivers, races and seasons users view. There is also an event for turning on notifications, with the requested type (practice, qualifying, race) as a parameter. `view_item` results for the different objects:

![Google Analytics](./assets/analytics.png)

## Crashlytics

![Google Crashlytics](./assets/crashlytics.png)

## Unit tests

The tests use JUnit4 and cover the `JolpicaApi` class, which is responsible for the network requests and the JSON conversion. MockWebServer simulates the requests. The tests check that the requests work and that the responses are converted to DTOs and then to domain models correctly. They use real responses from the API, shortened to contain less data.

![Tests](./assets/tests.png)

---

<a id="magyar"></a>

## Formula Facts (magyarul)

## Bemutatás

Hamarosan kezdődik az új Formula-1 szezon, ennek kapcsán jött az ötletem, hogy egy olyan alkalmazást készítek, amely segítségével a felhasználók könnyen nyomon követhetik az eredményeket és akár korábbi évek, pilóták és futamok adatait is meg lehet tekinteni. Jó lenne tisztában is lenni mindig, mikor épp nagydíj van a hétvégén, erről értesítést kapni. A [publikus API-knál](https://github.com/public-apis/public-apis) találtam ehhez az Ergast F1 API-t, de ez deprecated, új verziója a [jolpica-f1](https://github.com/jolpica/jolpica-f1). Ennek segítségével lehet majd különböző adatokat megtekinteni.

## Főbb funkciók

Az applikációban lehetőség lesz a következőkre:

- Pontverseny (egyéni és csapat) aktuális állásának megtekintése
- A korábbi szezonok, konstruktőrök és pilóták adatainak megtekintése
- Versenyek és időmérők eredményeinek megtekintése
- Következő nagydíj helyszínéről és időpontjáról értesítés beállításának lehetősége
- Offline mód: amikor nincs internetkapcsolat, akkor is elérhetőek korábban letöltött adatok

Actorok:

- Felhasználó: az alkalmazást használó személy, feltehetően F1 rajongó

User story-k:

- A felhasználó az aktuális egyéni és konstruktőri pontverseny állását akarja megnézni
- A felhasználó értesítést szeretne kapni, mikor indul a következő nagydíj és az időmérője
- A felhasználó meg szeretné nézni a legfrissebb eredményeket, hogy tudja miről maradt le
- A felhasználó nosztalgiázni szeretne, és vissza szeretné nézni a korábbi évek eredményeit, a pilóták és konstruktőrök adatait

Use case diagram:

![Use case diagram](./assets/F1_app_use_case.png)

## Képernyőtervek

### Főoldal:

![Main screen A](./assets/MainScreenA.png)
![Main screen B](./assets/MainScreenB.png)
![Navigation drawer](./assets/NavDrawer.png)

### Szezon képernyő:

![Season screen](./assets/SeasonScreen.png)

### Futam képernyő:

![GP Screen](./assets/NextGPScreen.png)

### Pilóta képernyő:

![Driver screen](./assets/DriverScreen.png)

### Konstruktőr képernyő:

![Constructor screen](./assets/ConstructorScreen.png)

## Architektúra

Az alkalmazás MVI architektúrát követ: minden képernyőnek van egy állapota (State), amelyet a ViewModel `StateFlow`-ként tesz elérhetővé, a felhasználói műveletek pedig eseményekként (Event) jutnak vissza a ViewModelhez. Az egyirányú adatfolyam miatt az állapot kiszámítható és jól karbantartható. A függőségek kezeléséhez és injektálásához a Hilt-et használom, hiszen ez a standard megoldás Androidon.

A hálózati kommunikáció a FormulaService interfészen keresztül történik, amelyet a Retrofit segítségével valósítok meg. AZ app képes lesz korábban letöltött adatokat is megjeleníteni offline módban. Ehhez a Room adatbázist használom majd, melyet a FormulaLocalRepository osztályon keresztül érek el. A kettőt fogja összefogni a FormulaOneRepository osztály, amely a ViewModel-eknek szolgáltatja majd az adatokat szintén ez fogja eldönteni - a hálózati kapcsolódás függvényében - hogy melyik adatforrásból kérje le az adatokat.

Az értesítések kezeléséhez használok egy DataStore-t, ahol azt tárolom, hogy a felhasználó értesítéseket szeretne-e kapni a következő nagydíjról. BroadcastReceiver segítségével fogom majd kezelni az értesítéseket. Az értesítések beállításához egy NotificationAlarmScheduler osztályt használok majd. Újraindulásnál elveszhetnek a beállított alarmok, ezért egy BootCompletedReceiver segítségével újra beállítom őket.

## Commitok a brancheken

![Commitok](./assets/branches.png)

## Github Actions

![Github Action](./assets/github_action.png)

## Hálózati kommunikáció

Az api dokumentációja [itt](https://github.com/jolpica/jolpica-f1/blob/main/docs/README.md) található. Mivel nincs hozzá publikus API leíró, nekem kellett elkészíteni az [openapi.yaml](openapi.yaml) fájlt. Ebben csak az általam használt végpontok szerepelnek. Az API alapvetően egy szerkezetű választ küld mindig, amiben több property is mindig benne van, és a lényeg bizonyos opcionális elemekben található. Erre létrehoztam a `JolpicaAnswer` osztályt, amely a válaszokat reprezentálja. Ebben van az MRData, ami tartalmazza különböző eredményeket nullable formában, így csak az aktuálisan számunkra fontos propertynek lesz értéke.

 Az API végpontjait a `JolpicaAPIRetrofit` interfész tartalmazza, amelyet a Retrofit segítségével valósítok meg.
 A `FormulaService` interfész tartalmazza a különböző függvényeket, amelyeket a hálózati kérések indítására szolgálnak. Ezek a függvények a `JolpicaApi`-ban vannak implementálva. Ez az osztály alakítja át a DTO-kat a domain modellekre, valamint, mivel limit van a visszaküldött objektumok számán, lekéri a maradékot, ha szükséges.

## Lokális adatbázis

A lokális adatbázis a Room segítségével valósul meg. Az adatbázisban tárolt adatok a következőek:

- Pilóták (DriverEntity)
- Konstruktőrök (ConstructorEntity)
- Futam információk (RaceEntity)
- Futam eredmények (RaceResultEntity)
- Időmérők (QualifyingResultEntity)
- Szezonok (SeasonEntity), egy pilóta és egy konstruktőr több szezonban is versenyezhetett, ezért kellett egy tábla a pilóta és a konstruktőr szezonnal lévő kapcsolatára is (DriverSeasonCrossRef, ConstructorSeasonCrossRef).
- Pilóta pontok (DriverStandingEntity), egy pilóta egy évben akár több csapatban is versenyezhetett, ezért kellett egy tábla a pilóta és a csapat közötti kapcsolatra is (DriverStandingConstructorCrossRef).
- Konstruktőr pontok (ConstructorStandingEntity)

Mindegyik főbb entitáshoz létrehoztam egy DAO-t, amely tartalmazza a lekérdezéseket és a módosítások (ConstructorDao, DriverDao, RaceDao, SeasonDao, StandingDao).
4 típusátalakító objektumot is ltérehoztam, hogy a menteni kívánt, nem primitive típusokat el tudjam menteni a Room adatbázisba. Ezek a következőek:

- `RaceTypeConverter`: a verseny eredményének típusát alakítja át (sprint, nagydíj)
- `LocalDateConverter`: a LocalDate típusú dátumokat alakítja át a Room által használt Long típusra
- `InstantConverter`: az Instant típusú dátumokat alakítja át a Room által használt Long típusra
- `StandingKeyConverter`: a pilóta és a konstruktőr pontversenyének kulcsait alakítja át a Room által használt String típusra, a kulcs egyébként egy string, amely tartalmazza az évszámot és a helyezést kombinálja (pl. 2023-1, 2023-2, stb.).

Ezeket mind hozzáadatam a `FormulaOneDatabase` absztrakt osztályhoz, melyből a Room legenerálja az adatbázis osztályát. 4 lokális repository-t is létrehoztam, amelyek a különböző főbb adatokkal foglalkoznak, így kérhetőek le az adatok az adatbázisból (`DriverLocalRepository`, `ConstructorLocalRepository`, `GrandPrixLocalRepository`, `SeasonLocalRepository`).

## DataSource

Az adatok lekérdezéséhez egy `FormulaOneRepository` interfészt hoztam létre, amely tartalmazza a különböző lekérdezéseket. Ezt implementálja a `FormulaOneRepositoryImpl` osztály, amely a lokális és a távoli adatforrást is kezeli. Ennek az osztálynak a feladata, hogy ellenőrizze az internetkapcsolatot, és ha van, akkor a távoli adatforrást használja, ha nincs, akkor a lokális adatforrást. Az interfész tartalmazza a különböző lekérdezéseket, amelyeket a ViewModel-ek hívnak meg. A `FormulaOneRepositoryImpl` osztályban található egy `getData()` függvény, amely a távoli adatforrástól kéri le az adatokat, és ha sikeres a lekérdezés, akkor elmenti azokat az adatbázisba is, ha nincs internetkapcsolat vagy hiba történik a kérés közben, akkor a lokális adatforrást használja.

Természetesen minden elem dependency injection-nel kerül be a ViewModel-be. A`FormulaOneRepositoryImpl`-be is a lokális repositoryk és a service így kerülnek be.

## UI és ületi logika

A videó az appról [itt](https://youtu.be/3-tWH6ZTa4I) található.

## Analytics

Amikor egy-egy oldalra navigálunk, akkor a Google Analytics segítségével nyomon követjük, hogy a felhasználók mely csapatokat, pilótákat, futamokat, szezont nézik meg. Raktam eventet az értesítések beállítására is, hogy lássam, hányan használják ezt a funkciót, ahol paraméter az, hogy milyen típusú értesítést kértek (szabadedzés, időmérő, nagydíj). Analytics eredmények view_itemre a különböző objektumokkal:

![Google Analytics](./assets/analytics.png)

## Crashlytics

![Google Crashlytics](./assets/crashlytics.png)

## Unit tesztelés

A teszteléshez JUnit4-et használtam, a JolpicaApi osztályt teszteltem, amely a hálózati kérésekért és a json konvertálásért felelős. A teszteléshez MockWebServer-t használtam, amely lehetővé teszi a hálózati kérések szimulálását és a válaszok ellenőrzését. A tesztelés során ellenőriztem, hogy a hálózati kérések helyesen működnek-e, és hogy a válaszok helyesen konvertálódnak-e a DTO-kra, majd a domain modellekre. A tesztelés során az apiból vett valós válaszokat használtam, picit módosítva, hogy kevesebb adatot tartalmazzon (pl. az összes ember eredménye, összes csapat stb. helyett csak 3 dolog van a listákban).

![Tests](./assets/tests.png)
