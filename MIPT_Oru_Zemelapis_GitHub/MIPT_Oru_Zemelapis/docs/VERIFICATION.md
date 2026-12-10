# Patikra

Patikrinta 2026-12-10. Paketas: `lt.mipt.weathermap`, versija `1.1`, Android 8.0+. Prijungtas autoriaus Firebase projektas `mipt-oru-zemelapis`.

| Patikra | Rezultatas |
|---|---|
| `assembleDebug` | APK sėkmingai surinktas |
| `testDebugUnitTest` | 37 testai, 0 nesėkmių, 0 klaidų, 0 praleistų |
| `connectedDebugAndroidTest` | 4 testai Pixel 6 / Android 14 emuliatoriuje, visi praėjo |
| `lintDebug` | 0 klaidų, 1 informacinis suderinamumo įspėjimas |
| APK parašas | Patikrintas `apksigner verify`; mokomajam pateikimui naudojamas Android debug parašas |
| Gyvas API | Vietovės, koordinatės ir Vilniaus prognozė patikrintos kompiuteryje ir Android emuliatoriuje |
| Tikra Firebase paskyra | Patikrinta tikra registracija, prisijungimas ir žetono atnaujinimas; laikinas testinis vartotojas po bandymo pašalintas |

Vienintelis `lint` įspėjimas nurodo, kad `android:localeConfig` naudojamas nuo API 33. Senesniuose įrenginiuose šis atributas ignoruojamas, o kalba parenkama pagal įrenginį. Tai nekeičia `minSdk 26` palaikymo.

## Ką tikrina testai

**37 vienetų ir Robolectric testai:** neprisijungus užblokuotos orų užklausos, sesijos atkūrimas per Firebase, pasibaigęs ir atšauktas žetonas, atsijungimas vykstant prisijungimui, šifruotos saugyklos klaidos perdavimas, Firebase REST užklausų struktūra bei atsakymai, neteisingas API raktas, klaidų klasifikavimas, koordinačių ir prognozių nuskaitymas, UTC laikas, filtravimas, ribota talpykla, laikrodžio pakeitimas, sąsajos validacija, ekrano pasukimas, grįžimas į prisijungimą po registracijos bei atsijungimo ir slaptažodžio neįrašymas į Activity būseną.

**4 įrenginio testai:**

1. `keystoreEncryptsPersistsAndClearsTokens`: realus Android Keystore šifravimas, atkūrimas ir pašalinimas; patikrinta, kad žetonų nėra atvirame SharedPreferences tekste.
2. `realMeteoApiProvidesPlacesCoordinatesAndForecast`: tikra HTTPS užklausa į Meteo.lt, patikrintos Vilniaus koordinatės bei netuščia prognozė.
3. `completeUiFlowAndLeafletRenderingWithExplicitTestServices`: sąsaja, įvedimas, prisijungimo rezultato apdorojimas, vietovės filtravimas, prognozė, ekrano atkūrimas ir atsijungimas. WebView JavaScript patvirtina, kad Leaflet sukūrė visus tris testinius taškus. Autentifikavimo ir orų duomenys šiame viename teste yra kontroliuojami pakaitalai, įtraukti tik į testų APK.
4. `realFirebaseRegistrationLoginRefreshAndWeatherUi`: tikras Firebase klientas ir tikras Meteo.lt. Per programėlės sąsają sukuriama laikina paskyra, atveriamas žemėlapis ir tikra Vilniaus prognozė, atsijungiama, prisijungiama pakartotinai ir tikrinamas tikras Firebase žetono atnaujinimas. `finally` bloke testas ištrina savo laikiną vartotoją ir patikrina sėkmingą HTTP 200 atsakymą. Duomenų pakaitalų šiame teste nėra.

## Išsaugoti įrodymai

- `verification/unit/`: galutiniai JUnit XML rezultatai.
- `verification/device/`: įrenginio JUnit XML rezultatai.
- `verification/lint.xml`: Android lint ataskaita.
- `verification/live-api-smoke.json`: realios Meteo.lt užklausos suvestinė, 2444 vietovės patikros metu.
- `verification/summary.json`: testų skaičiai, APK SHA-256 ir tikrintų programos šaltinių SHA-256.
- `verification/before-review/`: **istorinės, tyčia nepraeinančios** dviejų regresijos testų ataskaitos iki P1/P2 pataisymų. Jos nereiškia galutinio testų nepraėjimo.
- `images/`: įrenginio testų ekranai. Failuose su `test-data` pavadinimu rodoma testinė prognozė ir testinis prisijungimas.
- `images/01-login.png`: lietuviškas prisijungimo ekranas įrenginio sąsajos teste, prieš įvedant paskyros duomenis.
- `images/10-map-live.png`, `images/11-forecast-live.png`: tikros Firebase ir Meteo.lt integracijos ekranai; matomas tik laikinas vėliau pašalintas testinis vartotojas.

## Išorinės patikros ribos

Firebase projektas prijungtas ir tikra registracija, prisijungimas bei žetono atnaujinimas patikrinti. Programėlėje nėra įrašyto vartotojo slaptažodžio ar nuolatinės demonstracinės paskyros; savo paskyrą reikia susikurti registracijos ekrane. Tikras slaptažodžio atkūrimo laiško pristatymas ir administratoriaus inicijuotas sesijos atšaukimas šiame bandyme netikrinti; klaidų scenarijus dengia deterministiniai testai.

„Meteo.lt“, Firebase ir žemėlapių pasiekiamumas priklauso nuo interneto bei išorinių tiekėjų. Tik failuose su `test-data` pavadinimu pateiktos orų reikšmės yra imitacinės; failuose su `live` pavadinimu rodomas tikras API atsakymas patikros metu.
