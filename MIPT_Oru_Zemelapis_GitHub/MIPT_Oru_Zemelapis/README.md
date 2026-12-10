# Orų žemėlapis

„Android“ programėlė MIPT praktikos darbui „Servisų naudojimas bei API duomenų atvaizdavimas“. Prisijungęs vartotojas žemėlapyje gali rasti Lietuvos vietoves ir peržiūrėti Lietuvos hidrometeorologijos tarnybos orų prognozes.

| Prisijungimas lietuviškai | Žemėlapis — tikras API | Prognozė — tikras API |
|---|---|---|
| <img src="docs/images/01-login.png" width="220" alt="Prisijungimo ekranas lietuvių kalba"> | <img src="docs/images/10-map-live.png" width="220" alt="Prisijungus prie tikro Firebase rodomos Meteo.lt vietovės"> | <img src="docs/images/11-forecast-live.png" width="220" alt="Tikra Meteo.lt Vilniaus prognozė"> |

## Pirmasis paleidimas

Reikia „Android 8.0“ arba naujesnio įrenginio ir interneto. Programėlė jau prijungta prie darbo autoriaus Firebase projekto `mipt-oru-zemelapis`, kuriame įjungtas „Email/Password“.

1. Įdiekite APK arba paleiskite projektą per „Android Studio“.
2. Paspauskite **Neturite paskyros? Registruotis**, įveskite el. paštą, slaptažodį bei jo pakartojimą ir sukurkite paskyrą.
3. Prisijungus atsidaro žemėlapis. Programėlė pati gauna vietovių sąrašą iš API.

Rankiniu būdu įvesti API rakto nereikia: pridėtas `app/google-services.json` pateikia viešą programėlės konfigūraciją. Tai nėra administratoriaus privatus raktas ar vartotojo slaptažodis. Programėlės paskyrą susikurkite pačioje programėlėje; „Google“ paskyros slaptažodis automatiškai jai netinka. Demonstracinio prisijungimo ar vietinės paskyrų imitacijos programėlėje nėra. „Google Maps“ API rakto nereikia: žemėlapiui naudojami „Leaflet“ ir „OpenStreetMap“.

Jei norite naudoti kitą Firebase projektą, vadovaukitės [Firebase prijungimo instrukcija](docs/FIREBASE_SETUP.md).

## Naudojimas

- **Paieška:** įrašykite vietovės pavadinimą. Paieška neskiria didžiųjų ir mažųjų raidžių, supranta ir tekstą be lietuviškų diakritinių ženklų, pvz., `Siauliai`.
- **Savivaldybė:** išskleidžiamajame sąraše pasirinkite teritoriją. Šis filtras veikia kartu su tekstine paieška.
- **Žemėlapis:** taškai rodo iš API gautas vietovių koordinates. Paspaudus tašką gaunama tos vietovės prognozė.
- **Sąrašas:** vietovę galima pasirinkti ir po žemėlapiu. Rodoma iki 60 pirmų paieškos rezultatų; kitus rasite patikslinę filtrus arba žemėlapyje.
- **Prognozė:** rodomos sąlygos, temperatūra, juntamoji temperatūra, vėjas, drėgmė, krituliai, slėgis ir iki 18 artimiausių prognozės terminų. Laikas perskaičiuojamas į `Europe/Vilnius`, įskaitant vasaros laiką.
- **Atnaujinti:** iš naujo gaunamas vietovių sąrašas. Pasirinktų vietovių prognozės laikomos atmintyje iki 10 minučių; pakartotinai atveriant jas be reikalo nekviečiamas API.
- **Atsijungti:** pašalinama prisijungimo sesija, uždaromas žemėlapis ir išvaloma orų talpykla. Naujos orų užklausos neleidžiamos, kol vartotojas vėl neprisijungia.
- **Pamiršote slaptažodį?:** įveskite el. paštą ir pasirinkite atkūrimą. Laišką siunčia „Firebase“.

Programėlė palaiko lietuvių ir anglų kalbas. Kalba parenkama pagal įrenginį; nuo „Android 13“ ją galima pasirinkti ir programos sistemos nustatymuose.

## Prisijungimas ir internetas

Autentifikaciją atlieka tikras išorinis servisas **Firebase Authentication**, naudojant [oficialią REST API](https://firebase.google.com/docs/reference/rest/auth). Slaptažodžiai įrenginyje nesaugomi. ID ir atnaujinimo žetonai šifruojami „Android Keystore“ AES-GCM raktu, neįtraukiami į atsargines kopijas. Atkuriant sesiją ją pirmiausia atnaujina „Firebase“.

Programėlės duomenų sluoksnis tikrina sesiją prieš vietovių ir prognozės užklausas. Tai riboja užklausas **šioje programėlėje**. Pats viešasis `api.meteo.lt` serveris nepriklauso šiam projektui ir kitų klientų pagal mūsų „Firebase“ paskyras neautentifikuoja.

Duomenys gaunami fone vienoje I/O vykdymo eilėje. Sąsaja išlieka pasiekiama, rodo įkėlimo būseną ir tinklo, autentifikacijos bei netinkamų duomenų klaidas. Ekrano pasukimas nepraranda vykstančios operacijos, paieškos ir atvertos prognozės. Atsijungus senų užklausų rezultatai nebegali grąžinti vartotojo į prisijungusią būseną.

Internetas būtinas naujam prisijungimui, sesijos atkūrimui ir naujiems duomenims. Programėlė nekuria išankstinio žemėlapių atsisiuntimo ar veikimo be interneto funkcijos.

## Projektas ir surinkimas

- Java 17 šaltinio lygis; surinkimui tinka JDK 17 arba 21.
- `minSdk 26`, `compileSdk 35`, `targetSdk 35`.
- Android Gradle Plugin `8.9.2`, Gradle `8.11.1`.
- Nėra nuosavo backend serverio ar mokamo žemėlapio SDK priklausomybės.

Atverkite projekto šakninį aplanką su `settings.gradle` per „Android Studio“, leiskite atlikti „Gradle Sync“, pasirinkite emuliatorių arba telefoną ir paspauskite **Run**. Vietinį Android SDK kelią IDE įrašo į `local.properties`; šio kompiuterio failas į Git neįtraukiamas.

Komandinėje eilutėje:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

APK sukuriamas `app/build/outputs/apk/debug/app-debug.apk`. Trečiai komandai reikia veikiančio įrenginio; vienas instrumentinis testas tyčia tikrina tikrą „Meteo.lt“ servisą, todėl reikalingas internetas.

Viešoji Android konfigūracija `app/google-services.json` jau pridėta, todėl iš šaltinių surinktas APK taip pat prijungiamas prie darbo projekto. Kitam projektui galima pakeisti šį failą, perrašyti API raktą programėlės nustatymuose arba sukurti Git ignoruojamą `firebase.properties` pagal `firebase.properties.example`. Niekada nedėkite „Firebase Admin“ paslaugos paskyros privataus rakto į programėlę.

## Patikros ir peržiūra

Testai tikrina prieigos ribojimą, pasibaigusią ir atšauktą sesiją, atsijungimą vykstant užklausai, saugyklos klaidas, duomenų nuskaitymą, filtrus, laiko zonas, talpyklą ir ekranų atkūrimą. Įrenginio testai papildomai tikrina tikrą „Keystore“, gyvą „Meteo.lt“ ir „WebView“ atvaizduojamą „Leaflet“ žemėlapį.

Deterministiniuose sąsajos testuose autentifikavimo atsakymai pakeičiami **tik testų APK**. Gamybiniame APK šio pakeitimo ir prisijungimo apėjimo nėra. Atskiras `LiveFirebaseFlowTest` naudoja tikrą sukonfigūruotą Firebase projektą: sukuria laikiną vartotoją, patikrina registraciją, prisijungimą, žetono atnaujinimą bei tikrą Meteo.lt prognozę ir galiausiai pašalina tik savo sukurtą vartotoją.

Nuotraukos `10-map-live.png` ir `11-forecast-live.png` rodo tikrą integraciją. Senesnės `02-map-test-data.png` ir `03-forecast-test-data.png` vaizduoja kontroliuojamus testinius duomenis, kaip nurodyta jų pavadinimuose.

- [Kodo peržiūra ir du prioritetiniai pataisymai](docs/CODE_REVIEW.md)
- [Patikros rezultatai bei apribojimai](docs/VERIFICATION.md)
- [Reikalavimų atitiktis](docs/REQUIREMENTS.md)

## Duomenų šaltiniai ir licencijos

Orų duomenų šaltinis — **Lietuvos hidrometeorologijos tarnyba prie Aplinkos ministerijos (LHMT)**. Naudojami `GET /v1/places` ir `GET /v1/places/{code}/forecasts/long-term`. Koordinatės pateikiamos WGS84. Laikomasi [Meteo.lt API sąlygų](https://api.meteo.lt/), šaltinis nurodomas programėlėje; duomenys teikiami pagal CC BY-SA 4.0, jei šaltinis nenurodo kitaip.

Žemėlapis — © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Plytelės įkeliamos tik matomai sričiai, su programėlės User-Agent, HTTPS ir standartine HTTP talpykla; žr. [plytelių naudojimo sąlygas](https://operations.osmfoundation.org/policies/tiles/).

[Leaflet 1.9.4](https://github.com/Leaflet/Leaflet/tree/v1.9.4) platinamas su BSD-2-Clause licencija. Biblioteka ir jos licencija pridėtos `app/src/main/assets/vendor/`.
