<p align="center">
  <img src="assets/icon.png" width="132" alt="Kolibri Rádió ikon">
</p>

<h1 align="center">Kolibri Rádió</h1>

<p align="center">
  <strong>Magyar online rádiók a zsebedben, az autódban és az asztalodon.</strong><br>
  Háttérben is szól, Android Auto-t is tud, a kedvenceid pedig egyetlen fájllal átvihetők az eszközeid között.
</p>

<p align="center">
  <a href="https://github.com/mszabi22/Kolibri-Radio/actions/workflows/build.yml"><img alt="Build" src="https://github.com/mszabi22/Kolibri-Radio/actions/workflows/build.yml/badge.svg"></a>
  <img alt="Licenc: GPL-3.0" src="https://img.shields.io/badge/licenc-GPL--3.0-blue">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84">
  <img alt="Linux AppImage" src="https://img.shields.io/badge/Linux-AppImage-FFB000">
</p>

<p align="center">
  <img src="assets/screenshot-desktop.png" width="760" alt="Az asztali verzió">
</p>

---

## Mit tud?

| | Android | Linux (AppImage) |
|---|:---:|:---:|
| Magyarországi online rádiók (több száz adó, élő lista) | ✅ | ✅ |
| Lejátszás a háttérben, kikapcsolt kijelzővel is | ✅ | ✅ |
| Aktuális szám (előadó – cím) az értesítésben / a lejátszóban | ✅ | ✅ |
| Lezárási képernyő és értesítési sáv vezérlők, fülhallgató-gombok | ✅ | ✅ (médiabillentyűk, MPRIS) |
| **Android Auto** | ✅ | – |
| Kedvencek (ez az alapnézet), sorrendjük módosítható | ✅ | ✅ |
| **Elalvás-időzítő** (15–90 perc, a hang lassan elhalkul) | ✅ | ✅ |
| **Ébresztő** kiválasztott csatornával (napokra is, fokozatosan erősödő hanggal) | ✅ | ✅ |
| Keresés névre és műfajra, szűrés zenei műfaj szerint | ✅ | ✅ |
| Beállítások **fájlba mentése / betöltése** (a két verzió között átvihető) | ✅ | ✅ |
| Tálcaikon (lejátszás, léptetés, kilépés), bezárás a tálcára | – | ✅ |
| Dátum és idő a felső sor közepén | ✅ (TV-n) | – |
| **Helyi időjárás** (kikapcsolható a beállításokban) | ✅ | ✅ |
| Android TV / TV box (távirányító, tévés kezdőképernyő) | ✅ | – |
| **Alkalmazás frissítése** a GitHub legfrissebb kiadásából (a Beállításokban) | ✅ | ✅ |
| Névjegy panel (verzió, készítő, forráskód, licenc) | ✅ | ✅ |
| Automatikus telepítés a rendszerbe (alkalmazásmenü, ikon) | – | ✅ |
| Világos és sötét téma | ✅ | sötét |
| Adatgyűjtés, reklám, követés | ❌ nincs | ❌ nincs |

### Kedvencek sorrendje

* **Android (telefon és TV):** a Kedvencek fülön a *Sorrend* gombbal szerkesztő mód nyílik, ahol az adók mellett a fel/le nyilakkal lehet léptetni őket (a távirányítóval is), a *Kész* gomb zárja be. Szűrő vagy keresés közben a gomb nem jelenik meg.
* **Linux:** a Kedvencek fülön az adókat húzással, vagy a soruk melletti ▲ ▼ nyilakkal lehet átrendezni.
* A sorrend benne van a fájlos mentésben is, így átvihető a két verzió között.

### Hogyan működik az adólista?

Az adókat a közösségi [Radio Browser](https://www.radio-browser.info/) címtárból tölti le az app (`HU` országkóddal, csak az elérhetőnek jelölt adókat). A lista a készüléken gyorsítótárba kerül, így hálózat nélkül is megnyílik, indításkor pedig a háttérben frissül. A műfajok az adók címkéiből állnak össze, magyar megnevezéssel (Hírek, Népzene, Retro, Slágerek …).

Ha egy adó hiányzik vagy rossz a címe, a [Radio Browser oldalán](https://www.radio-browser.info/add) bárki bővítheti, és a következő frissítéssel megjelenik az appban is.

---

## Telepítés

Kész csomagokat a [**Releases**](https://github.com/mszabi22/Kolibri-Radio/releases) oldalon találsz.

### Android

1. Töltsd le az `Kolibri Rádió.apk` fájlt a telefonodra.
2. Nyisd meg, és engedélyezd az ismeretlen forrásból való telepítést, ha a telefon kéri.
3. Első indításkor engedélyezd az értesítéseket (Android 13-tól kell), ez jeleníti meg az aktuális számot.

Android 8.0 (API 26) vagy újabb szükséges.

**Android TV / TV box (pl. Xiaomi Mi Box):** az app a tévés kezdőképernyőn is megjelenik (rádiós bannerrel), és távirányítóval vezérelhető. A **Vissza** gomb kétszeri megnyomása leállítja a zenét és kilép az appból (az első megnyomás csak figyelmeztet; ha éppen nem szól semmi, azonnal kilép). A **Kezdőlap** gomb a háttérben hagyja a lejátszást. Ha a listában a már kiválasztott adón állsz, az **OK** gomb szünetelteti, a következő **OK** folytatja (nem indítja újra elölről). Az app előtérben futása alatt a képernyővédő nem kapcsol be. Ha korábbi verziót már telepítettél, az új APK-t simán felülre telepítheted, a beállításaid megmaradnak.

### Linux (AppImage)

```bash
chmod +x Kolibri-Radio-*-x86_64.AppImage
./Kolibri-Radio-*-x86_64.AppImage
```

**Első indításkor az app magától települ a rendszerbe:** átmásolja magát a `~/.local/share/android-radio/` mappába, és létrehozza az alkalmazásmenü-bejegyzést meg az ikont. Ezután a letöltött fájlt akár törölheted, az **Kolibri Rádió** megtalálható az alkalmazásmenüben (Hang és videó kategória). Új verziónál a következő indításkor frissíti magát. Rendszergazdai jog nem kell.

**Elalvás-időzítő és ébresztő:** a lejátszósáv holdikonjával 15–90 percre időzíthető a kikapcsolás (a tálcaikon menüjében is), az oldalsáv **Ébresztő** gombjával pedig időpont, napok és csatorna állítható be. Az ébresztő a tálcán futó appban szól, ezért az ablakot nyugodtan bezárhatod. A *Induljon a rendszerrel* jelölőnégyzettel bejelentkezéskor magától, a tálcára indul. A gép ne legyen alvó állapotban, mert a számítógépet az app nem tudja felébreszteni.

**Tálcaikon:** az ablak bezárása a tálcára teszi az appot, a zene szól tovább. A tálcaikon menüjéből lehet lejátszani/szüneteltetni, adót váltani, az ablakot elővenni, a **Névjegy** panelt megnyitni (az `F1` billentyű is ezt hozza elő) vagy **kilépni**. Az egérrel fölé állva látszik az aktuális adó és szám. (GNOME alatt a tálcához az *AppIndicator* bővítmény kell.)

Eltávolítás:

```bash
rm -rf ~/.local/share/android-radio ~/.local/share/applications/android-radio.desktop \
       ~/.local/share/icons/hicolor/512x512/apps/android-radio.png ~/.config/android.Radio
```

Ha a rendszered nem tud AppImage-et futtatni, telepítsd a FUSE 2 csomagot (`sudo apt install libfuse2`, Ubuntu 24.04-en `libfuse2t64`), vagy indítsd így:

```bash
./Kolibri-Radio-*-x86_64.AppImage --appimage-extract-and-run
```

A beállításaid a `~/.config/android.Radio/` mappában vannak.

---

## Időjárás és óra

* **Helyi időjárás:** a hőmérséklet és az időjárás-jelleg a felső sorban (Androidon), illetve az oldalsáv tetején (Linuxon) látszik, félóránként frissül. A **Beállításokban** kikapcsolható, és megadható egy város is.
* **Hely:** Androidon, ha nincs megadva város, a készülék durva helyét használja (az első indításkor rákérdez az engedélyre). Android TV-n és TV-boxokon sokszor nincs helyszolgáltatás, ilyenkor add meg a várost a Beállításokban. Linuxon, ha nincs megadva város, a hely a nyilvános IP-címből becsült (város szintű).
* **Előrejelzés:** a hőmérséklet-jelzésre (Androidon a felső sorban, Linuxon az oldalsáv tetején) kattintva/koppintva megnyílik az előrejelzés négy nézettel: **Ma** (a következő 24 óra, 3 órás lépésekben), **3 nap** és **1 hét** (naponta: ikon, legmagasabb/legalacsonyabb hőmérséklet, csapadék), valamint **30 nap** (heti összesítés). A 30 napos nézet az ECMWF EC46 hosszú távú kilátásából készül (az Open-Meteo szezonális API-jából): egy-két hét után csak a tendenciát mutatja, nem pontos napi előrejelzés. Ha ez az adat nem érhető el, a 16 napos előrejelzésből ad heti összesítést, és ezt ki is írja. A hely ugyanaz, mint az aktuális időjáráshoz.
* **Forrás:** az [Open-Meteo](https://open-meteo.com/) (kulcs és regisztráció nélkül). A koordináták két tizedesre kerekítve (kb. 1 km) mennek ki.
* **Dátum és idő (Android TV):** a felső sor közepén, magyarul (pl. *2026. december 20., vasárnap*), 24 órás időformátumban. A TV-s felület bal oldalán az app neve, jobb oldalán az időjárás és a gombok vannak.

---

## Elalvás-időzítő és ébresztő (Android)

* **Elalvás-időzítő:** a lejátszósáv holdikonjával 15, 30, 45, 60 vagy 90 percre állítható. Lejáratkor a hang három másodperc alatt elhalkul, majd a lejátszás megáll. Az időzítő a háttérben, kikapcsolt kijelzővel is működik.
* **Ébresztő:** a felső sor óra-ikonjával nyílik. Beállítható az időpont, a napok (ha egyik sincs kijelölve, egyszer szól) és a csatorna a kedvencek vagy az összes adó közül. A hang egy perc alatt fokozatosan erősödik. A riasztás a telefon ébresztő-ikonjaként az állapotsoron is látszik, és újraindítás után is megmarad.
* Android 12-től a pontos ébresztéshez külön engedély kell, erre az app rákérdez (*Beállítások → Alkalmazások → Különleges hozzáférés → Ébresztők és emlékeztetők*). Az ébresztő a **médiahangerőn** szól, és az akkumulátor-optimalizálás ne tiltsa le az appot.

---

## Android Auto

Az app médiaalkalmazásként jelenik meg az autó kijelzőjén. Három szinten böngészhető: **Kedvencek**, **Műfajok** és **Összes rádió**. A keresés és a hangalapú indítás is támogatott (például „Játszd az Kolibri Rádió-n a Retro Rádiót”), az előző/következő gombbal pedig a kedvenceid között léptethetsz.

Mivel az APK nem a Play Áruházból jön, az Android Auto alapból elrejti. Egyszeri beállítás kell hozzá:

1. Nyisd meg az **Android Auto** beállításait a telefonon.
2. Koppints tízszer a **Verzió** sorra, így bekapcsol a fejlesztői mód.
3. Fejlesztői beállítások (jobb felső három pont) → **Ismeretlen források** engedélyezése.
4. Csatlakoztasd a telefont az autóhoz, az Kolibri Rádió a médiaalkalmazások között lesz.

---

## Beállítások átvitele fájllal (Android ↔ Linux)

Az Android és az asztali verzió ugyanazt a JSON-fájlt írja és olvassa:

* **Androidon:** Beállítások → *Mentés fájlba* / *Betöltés fájlból*.
* **Linuxon:** oldalsáv alja → *Beállítások mentése fájlba* / *Beállítások betöltése*.

A fájl bármelyik irányba betölthető (például e-mailben, felhős tárhelyen vagy USB-n átküldve). Betöltéskor a kedvencek és a beállítások felülíródnak, az Android-téma viszont megmarad, mert az asztali fájlban nincs téma.

### A fájl formátuma

```json
{
  "app": "android.Radio",
  "version": 1,
  "updatedAt": 1766000000000,
  "favorites": [
    { "id": "…", "name": "Retro Rádió", "url": "https://…", "logo": "https://…", "tags": ["oldies", "hits"], "bitrate": 128 }
  ],
  "lastStationId": "…",
  "theme": 0,
  "resumeOnStart": false,
  "weatherEnabled": true,
  "weatherCity": ""
}
```

A fájl tartalma: a kedvenc adóid, az utoljára hallgatott adó és néhány kapcsoló. Személyes adat nincs benne.

---

## Fordítás

### Android

Nyisd meg a projektet **Android Studióban** (Ladybug vagy újabb, JDK 17), és futtasd, vagy parancssorból:

```bash
gradle wrapper --gradle-version 8.10.2   # egyszer, a wrapper létrehozásához
./gradlew assembleRelease                # APK: app/build/outputs/apk/release/app-release.apk
```

A verziót a `VERSION` fájlból veszi (felülbírálható: `-PappVersion=1.2.3`).

Aláíró kulcs nélkül a release build a debug kulccsal íródik alá, ez saját használatra elég. Saját kulccsal:

```bash
export RADIO_KEYSTORE=/utvonal/radio.jks
export RADIO_KEYSTORE_PASSWORD=...
export RADIO_KEY_ALIAS=...
export RADIO_KEY_PASSWORD=...
./gradlew assembleRelease
```

### Linux (AppImage)

```bash
cd desktop
npm ci
npm test            # ICY-proxy önteszt
npm start           # futtatás fejlesztői módban
npm run dist        # dist/Kolibri Rádió-<verzió>-x86_64.AppImage
```

### GitHub Actions

A `.github/workflows/build.yml` két dolgot csinál:

* **Push és pull request:** ellenőrző build, az APK és az AppImage letölthető *artifact*-ként.
* **Új Release közzététele:** a Release címkéjéből (pl. `v1.2.0`) olvassa a verziószámot, megépíti az APK-t és az AppImage-et, és **a Release mellékleteként feltölti** őket a fájlnevekben a verzióval, valamint egy `SHA256SUMS.txt` ellenőrző összeg-fájllal:

  ```
  Kolibri-Radio-1.2.0.apk
  Kolibri-Radio-1.2.0-x86_64.AppImage
  SHA256SUMS.txt
  ```

#### Frissítés az appból

A Beállításokban az **Alkalmazás frissítése** szakasz a GitHub legfrissebb (nem előzetes) kiadását keresi. Ha újabbat talál, mutatja a kiadási megjegyzést, a **Letöltés és telepítés** gomb pedig letölti a fájlt és ellenőrzi a kiadás `SHA256SUMS.txt` összegével (eltérésnél eldobja).

* **Android:** a letöltött APK-t az Android rendszertelepítője telepíti, először az ismeretlen forrásból való telepítést kell engedélyezni az appnak. A frissítés csak akkor települ a régi fölé, ha **ugyanazzal a kulccsal van aláírva**, ezért a CI-ban add meg az aláíró kulcsot (lásd lent).
* **Linux:** az AppImage lecseréli a rendszerbe telepített másolatot, és az app újraindul. Az automatikus frissítéshez az appnak AppImage-ből kell futnia.
* A funkcióhoz a tárolónak **nyilvánosnak** kell lennie (a GitHub API-t hitelesítés nélkül hívja).

#### Új kiadás készítése

1. Állítsd be az új verziót: `bash scripts/set-version.sh 1.3.0`, és vezesd át a `CHANGELOG.md`-ben.
2. Töltsd fel a változtatásokat a `main` ágra.
3. GitHub → **Releases → Draft a new release** → új címke: `v` + a `VERSION` fájl tartalma (pl. `v1.3.0`) → **Publish release**.
4. A *Build és kiadás* workflow pár perc alatt lefut, és a fájlok megjelennek a Release alján (az **Actions** fülön követhető). Ha a címke nem egyezik a `VERSION` fájllal, a workflow érthető hibával leáll.

A verziószám egyetlen forrása a gyökérben lévő `VERSION` fájl: ebből lesz az APK `versionName`-je, az AppImage és az asztali app verziója, a Névjegy és a fájlnevek (az Android `versionCode` automatikusan számolódik: `1.2.3` → `10203`). Átállítása egy paranccsal:

```bash
bash scripts/set-version.sh 1.2.0     # VERSION + desktop/package.json
```

Az APK-t a Release-ben mindig ugyanazzal a kulccsal kell aláírni, különben az új verzió nem települ a régi fölé.

Stabil APK-aláíráshoz (hogy a frissítések egymásra telepíthetők legyenek) add meg a repo *Secrets* közt:

| Titok | Tartalom |
|---|---|
| `RADIO_KEYSTORE_B64` | a `.jks` kulcstár base64-ben (`base64 -w0 radio.jks`) |
| `RADIO_KEYSTORE_PASSWORD` | kulcstár jelszó |
| `RADIO_KEY_ALIAS` | kulcs aliasa |
| `RADIO_KEY_PASSWORD` | kulcs jelszava |

---

## A projekt felépítése

```
Kolibri-Radio/
├── app/                          Android-alkalmazás (Kotlin, Jetpack Compose, Media3)
│   └── src/main/java/hu/sleepy/radio/
│       ├── PlaybackService.kt    háttér-lejátszó + médiakönyvtár (értesítés, Android Auto)
│       ├── StationRepository.kt  adólista (Radio Browser) + gyorsítótár
│       ├── Store.kt              kedvencek és beállítások
│       ├── SleepTimer.kt         elalvás-időzítő
│       ├── Updater.kt            önfrissítés a GitHub-kiadásból
│       ├── Weather.kt            helyi időjárás (Open-Meteo, készülék helye / város)
│       ├── Tv.kt                 Android TV felismerése
│       ├── Alarm.kt              ébresztő (AlarmManager) + újraindítás utáni visszaállítás
│       ├── RadioViewModel.kt     felület állapota, a lejátszó vezérlése
│       └── Ui.kt, Theme.kt       Compose felület
├── desktop/                      Linux-verzió (Electron → AppImage)
│   ├── main.js, preload.js       főfolyamat, adólista, fájlkezelés
│   ├── weather.js                időjárás-szolgáltatás (főfolyamat) és leírások (felület)
│   ├── alarm.js                  az ébresztő időpont-számítása (főfolyamat és felület)
│   ├── update.js                 önfrissítés a GitHub-kiadásból (letöltés + SHA-256)
│   ├── icy-proxy.js              helyi proxy: kiolvassa az aktuális számot az adásból
│   ├── scripts/after-pack.js     indító-burkoló (sandbox-kapcsolók az AppImage-hez)
│   └── renderer/                 felület
├── CHANGELOG.md                  változásnapló
├── VERSION                       a verziószám egyetlen forrása
├── scripts/set-version.sh        verzió beállítása (VERSION + asztali package.json)
├── assets/                       ikon (SVG/PNG, kolibri fülhallgatóval), generáló szkript, TV banner, képernyőkép
└── .github/workflows/build.yml   CI: APK + AppImage + Release
```

### Hogyan jelenik meg az aktuális szám?

A legtöbb internetes rádió a hangfolyamba ágyazva küldi az éppen szóló számot (ICY-metaadat). Androidon a Media3 olvassa ki, és a rendszer lejátszóvezérlője (értesítés, lezárási képernyő, autó) ezt mutatja. Az asztali verzió egy helyi proxyn keresztül veszi az adást, kiszedi belőle a címet, a tiszta hangot pedig a lejátszónak adja tovább, így az adás egyetlen kapcsolaton fut.

---

## Adatvédelem

* Nincs analitika, reklám vagy követés, és nincs Google-fiók- vagy felhőkapcsolat sem.
* Az app csak ide csatlakozik: a Radio Browser adólistához, az általad választott adás szerveréhez és (ha be van kapcsolva az időjárás) az Open-Meteo-hoz. Linuxon, ha nincs megadva város, a hely becsléséhez az `ipwho.is` is, ekkor az IP-címed eljut hozzá. Az időjárás a Beállításokban kikapcsolható.
* A beállításaid csak a készüléken vannak (az Android automatikus biztonsági mentése ki van kapcsolva). Átvitelhez a fájlos mentést használd.

## Ismert korlátok

* A beállítások átvitele kézi, fájllal történik, nincs automatikus szinkron az eszközök között.
* Néhány adó csak saját, nem szabványos lejátszóval hallgatható, vagy időnként váltogatja a stream címét. Ilyenkor frissítsd az adólistát.
* Az adók logói és adásai a jogtulajdonosaiké, az app csak a nyilvános streamekre hivatkozik.

## Közreműködés

Hibabejelentést és pull requestet szívesen fogadok. Új adót érdemes a Radio Browserbe felvenni, így mindenki profitál belőle.

## Licenc

[GNU General Public License v3.0](LICENSE)
