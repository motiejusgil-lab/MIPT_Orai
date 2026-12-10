# Reikalavimų atitiktis

Šaltinis: `MIPT_5_Praktikos_Darbas_AsyncProcessing_Viber.docx`, „Servisų naudojimas bei API duomenų atvaizdavimas“.

| Reikalavimas | Įgyvendinimas |
|---|---|
| Tik prisijungę vartotojai siunčia API užklausas | `WeatherRepository` tikrina Firebase sesiją prieš vietovių ir prognozės gavimą; sąsaja nerodo žemėlapio iki prisijungimo. |
| Autentifikacija per išorinį servisą | Firebase Authentication REST: registracija, prisijungimas, žetono atnaujinimas, slaptažodžio atkūrimas. Prijungtas autoriaus projektas `mipt-oru-zemelapis`. |
| API turi koordinates | Meteo.lt `places` pateikia WGS84 `latitude`, `longitude`. |
| API duomenys rodomi žemėlapyje | Bundled Leaflet ir OpenStreetMap; taškai iš API, paspaudus gaunama pasirinktos vietovės prognozė. |
| Daug duomenų — filtravimas | Paieška pagal vietovę/savivaldybę ir atskiras savivaldybių filtras; rezultatai keičia žemėlapį bei sąrašą. |
| Asinchroninis apdorojimas | Vienas I/O executor, rezultatų pristatymas pagrindinėje gijoje; tinklo užklausos neblokuoja sąsajos. |
| Kodo peržiūra ir du svarbiausi pakeitimai | Dokumentuoti P1/P2 radiniai, atkūrimas nepraėjusiais testais ir įgyvendintos pataisos, žr. CODE_REVIEW.md. |
| Vartotojo README | README.md: konfigūracija, naudojimas, paleidimas, šaltiniai ir apribojimai. |

## Sutarta darbo eiga

Vartotojas aiškiai leido planavimą, įgyvendinimą, peržiūrą ir dokumentaciją atlikti viename Codex pokalbyje. Atskiros AI sesijos ir Antigravity / Google AI Studio naudojimas neimituojami. GitHub įkėlimą vartotojas pasirinko atlikti pats; šio projekto agentas nepublikavo.

## Tikro išorinio serviso patikra

Pridėtas atskiras `LiveFirebaseFlowTest`, kuris nenaudoja prisijungimo ar orų duomenų pakaitalų. Jis sukuria laikiną vartotoją tikrame projekte, tikrina registraciją, prisijungimą, sesijos atnaujinimą ir tikrą Meteo.lt atsakymą, o pabaigoje pašalina savo vartotoją. Patikros rezultatai pateikti `VERIFICATION.md` ir JUnit XML ataskaitose.
