# Firebase prijungimas be kodo redagavimo

**Šiame pateikime jau sukonfigūruota:** darbo autorius sukūrė `mipt-oru-zemelapis`, Codex įjungė Email/Password ir užregistravo `lt.mipt.weathermap`. Viešoji Android konfigūracija pridėta kaip `app/google-services.json`, todėl paruoštame APK API rakto įvesti nebereikia. Tiesiog susikurkite programėlės vartotoją registracijos ekrane.

Toliau pateikti žingsniai reikalingi tik norint prijungti kitą Firebase projektą.

## 1. Sukurkite projektą

1. Atverkite [Firebase Console](https://console.firebase.google.com/).
2. Prisijunkite savo „Google“ paskyra ir pasirinkite **Create a project / Add project**.
3. Pavadinkite, pvz., **MIPT Oru Zemelapis**. Projekto identifikatoriui, jei siūlomas jau užimtas, palikite sistemos pasiūlytą unikalų variantą.
4. „Google Analytics“ šiam darbui nereikia; jo įjungti nebūtina. Užbaikite projekto sukūrimą.

## 2. Įjunkite autentifikaciją

1. Projekto meniu atverkite **Build → Authentication** ir pradėkite paslaugos nustatymą.
2. Atverkite **Sign-in method**.
3. Pasirinkite **Email/Password**.
4. Įjunkite prisijungimą el. paštu ir slaptažodžiu, išsaugokite. Prisijungimo vienkartine el. pašto nuoroda šiai programėlei nereikia.

Žr. [oficialią autentifikavimo instrukciją](https://firebase.google.com/docs/auth/android/start).

## 3. Gaukite programėlės API raktą

1. Atverkite **Project settings → General**.
2. Pridėkite „Android“ programėlę (**Add app → Android**).
3. **Android package name** įrašykite tiksliai `lt.mipt.weathermap`.
4. Slapyvardis gali būti **Orų žemėlapis**. Vien el. pašto ir slaptažodžio prisijungimui SHA-1 neprivalomas, jei rakto apribojimai to papildomai nereikalauja.
5. Užregistruokite programėlę ir atsisiųskite **google-services.json**.
6. Faile raskite `client` → jūsų programėlės įrašą → `api_key` → `current_key`. Reikšmė prasideda `AIza` ir turi 39 simbolius. Tai ir yra reikalingas Web API raktas.

Jeigu **General** puslapyje jau matomas **Web API Key**, galima kopijuoti jį. „Firebase“ konsolės siūlomo SDK kodo kopijuoti nereikia: ši programėlė autentifikacijai naudoja oficialią REST API.

Pagal [Firebase dokumentaciją](https://firebase.google.com/docs/android/setup) `google-services.json` pateikia viešus projekto ir programėlės identifikatorius. **Nenaudokite Service accounts → Generate new private key**: administratoriaus privataus rakto programėlei nereikia.

## 4. Įveskite raktą telefone

1. Paleiskite APK.
2. Pasirinkite **Prisijungimo nustatymai**.
3. Įklijuokite API raktą be kabučių ir išsaugokite.
4. Pasirinkite **Neturite paskyros? Registruotis**.
5. Įveskite savo el. paštą ir bent 6 simbolių slaptažodį, pakartokite jį. Jeigu savo projekte nustatėte griežtesnę slaptažodžių politiką, slaptažodis turi atitikti ir ją.
6. Sukūrus paskyrą atsidaro žemėlapis. Tą paskyrą matysite Firebase → Authentication → Users.

Rakto išsaugojimas tik paruošia nustatymus; ar raktas tinkamas ir prisijungimo būdas įjungtas, patikrina pirmoji tikra Firebase užklausa.

## 5. Patikrinkite veikimą

1. Prisijunkite ir paieškoje įrašykite **Vilnius**.
2. Pasirinkite Vilnių sąraše arba žemėlapyje; turi atsiverti LHMT prognozė.
3. Pasukite ekraną: išlieka paieška ir atverta prognozė.
4. Atsijunkite: grįžtama į prisijungimo ekraną.
5. Prisijunkite dar kartą, uždarykite bei vėl atverkite programėlę: sesija patikrinama ir atkuriama per Firebase.

## Jei nepavyksta

- **Konfigūracijos klaida:** patikrinkite, ar nenukopijavote projekto ID vietoj API rakto; ar įjungtas Email/Password; ar raktas priklauso tam pačiam projektui.
- **Netinkamas el. paštas arba slaptažodis:** prisijungimui naudokite programėlėje registruotą paskyrą. Google paskyros slaptažodis čia automatiškai netinka.
- **Raktas apribotas Android programėlėms:** apribojimuose turi sutapti `lt.mipt.weathermap` ir įdiegto APK pasirašymo SHA-1. Programėlė siunčia `X-Android-Package` bei `X-Android-Cert` antraštes. Savo surinkto APK SHA-1 parodo `gradlew.bat :app:signingReport`.
- **Nėra interneto:** pirmam prisijungimui ir sesijos atnaujinimui reikalingas ryšys.

## Alternatyva: konfigūracija prieš surinkimą

Jeigu norite, kad nustatymas būtų įrašytas į APK iš anksto:

- įdėkite savo atsisiųstą failą į `app/google-services.json` ir surinkite APK; arba
- nukopijuokite `firebase.properties.example` į `firebase.properties`, įrašykite `apiKey=...` ir surinkite APK.

`firebase.properties` ignoruojamas Git. `app/google-services.json` šiame projekte įtrauktas kaip viešoji kliento konfigūracija, kad APK būtų galima surinkti be rankinių nustatymų. API raktas, įrašytas į Android APK, nėra administratoriaus paslaptis; saugumą lemia Firebase autentifikacija ir tinkami projekto apribojimai.
