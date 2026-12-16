<p align="center">
  <img src="assets/icon.png" width="132" alt="android.Radio ikon">
</p>

<h1 align="center">android.Radio</h1>

<p align="center">
  <strong>Magyar online rádiók a zsebedben, az autódban és az asztalodon.</strong><br>
  Háttérben is szól, Android Auto-t is tud, a kedvenceid pedig követnek az eszközről eszközre.
</p>

<p align="center">
  <a href="https://github.com/mszabi22/android.Radio/actions/workflows/build.yml"><img alt="Build" src="https://github.com/mszabi22/android.Radio/actions/workflows/build.yml/badge.svg"></a>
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
| Kedvencek | ✅ | ✅ |
| Keresés névre és műfajra, szűrés zenei műfaj szerint | ✅ | ✅ |
| Beállítások mentése **Google-fiókba**, visszaállítás másik eszközön | ✅ | – |
| Beállítások **fájlba mentése / betöltése** (a két verzió között átvihető) | ✅ | ✅ |
| Tálcaikon (lejátszás, léptetés, kilépés), bezárás a tálcára | – | ✅ |
| Automatikus telepítés a rendszerbe (alkalmazásmenü, ikon) | – | ✅ |
| Világos és sötét téma | ✅ | sötét |
| Adatgyűjtés, reklám, követés | ❌ nincs | ❌ nincs |

### Hogyan működik az adólista?

Az adókat a közösségi [Radio Browser](https://www.radio-browser.info/) címtárból tölti le az app (`HU` országkóddal, csak az elérhetőnek jelölt adókat). A lista a készüléken gyorsítótárba kerül, így hálózat nélkül is megnyílik, indításkor pedig a háttérben frissül. A műfajok az adók címkéiből állnak össze, magyar megnevezéssel (Hírek, Népzene, Retro, Slágerek …).

Ha egy adó hiányzik vagy rossz a címe, a [Radio Browser oldalán](https://www.radio-browser.info/add) bárki bővítheti, és a következő frissítéssel megjelenik az appban is.

---

## Telepítés

Kész csomagokat a [**Releases**](https://github.com/mszabi22/android.Radio/releases) oldalon találsz.

### Android

1. Töltsd le az `android.Radio.apk` fájlt a telefonodra.
2. Nyisd meg, és engedélyezd az ismeretlen forrásból való telepítést, ha a telefon kéri.
3. Első indításkor engedélyezd az értesítéseket (Android 13-tól kell), ez jeleníti meg az aktuális számot.

Android 8.0 (API 26) vagy újabb szükséges.

### Linux (AppImage)

```bash
chmod +x android.Radio-*-x86_64.AppImage
./android.Radio-*-x86_64.AppImage
```

**Első indításkor az app magától települ a rendszerbe:** átmásolja magát a `~/.local/share/android-radio/` mappába, és létrehozza az alkalmazásmenü-bejegyzést meg az ikont. Ezután a letöltött fájlt akár törölheted, az **android.Radio** megtalálható az alkalmazásmenüben (Hang és videó kategória). Új verziónál a következő indításkor frissíti magát. Rendszergazdai jog nem kell.

**Tálcaikon:** az ablak bezárása a tálcára teszi az appot, a zene szól tovább. A tálcaikon menüjéből lehet lejátszani/szüneteltetni, adót váltani, az ablakot elővenni vagy **kilépni**. Az egérrel fölé állva látszik az aktuális adó és szám. (GNOME alatt a tálcához az *AppIndicator* bővítmény kell.)

Eltávolítás:

```bash
rm -rf ~/.local/share/android-radio ~/.local/share/applications/android-radio.desktop \
       ~/.local/share/icons/hicolor/512x512/apps/android-radio.png ~/.config/android.Radio
```

Ha a rendszered nem tud AppImage-et futtatni, telepítsd a FUSE 2 csomagot (`sudo apt install libfuse2`, Ubuntu 24.04-en `libfuse2t64`), vagy indítsd így:

```bash
./android.Radio-*-x86_64.AppImage --appimage-extract-and-run
```

A beállításaid a `~/.config/android.Radio/` mappában vannak.

---

## Android Auto

Az app médiaalkalmazásként jelenik meg az autó kijelzőjén. Három szinten böngészhető: **Kedvencek**, **Műfajok** és **Összes rádió**. A keresés és a hangalapú indítás is támogatott (például „Játszd az android.Radio-n a Retro Rádiót”), az előző/következő gombbal pedig a kedvenceid között léptethetsz.

Mivel az APK nem a Play Áruházból jön, az Android Auto alapból elrejti. Egyszeri beállítás kell hozzá:

1. Nyisd meg az **Android Auto** beállításait a telefonon.
2. Koppints tízszer a **Verzió** sorra, így bekapcsol a fejlesztői mód.
3. Fejlesztői beállítások (jobb felső három pont) → **Ismeretlen források** engedélyezése.
4. Csatlakoztasd a telefont az autóhoz, az android.Radio a médiaalkalmazások között lesz.

---

## Beállítások mentése Google-fiókba

A kedvenceid, a téma és a további beállításaid egyetlen kis JSON-fájlként a Google Drive **rejtett alkalmazás-mappájába** (`appDataFolder`) kerülnek. Azt csak az android.Radio éri el, a Drive felületén nem látszik, és más fájlodhoz nem fér hozzá (az app kizárólag a `drive.appdata` jogosultságot kéri).

* **Beállítások → Bejelentkezés Google-lal**: ha már van mentés, az app visszaállítja, vagy egyesíti a kedvenceket a helyiekkel.
* Utána minden módosítás pár másodperc múlva automatikusan feltöltődik, induláskor pedig az app átveszi a másik eszközön végzett újabb változtatásokat.
* A **Szinkronizálás** és a **Visszaállítás** gomb kézzel is használható, a **Leválasztás** kikapcsolja a szinkront (a felhős mentés megmarad).

Google-fiók nélkül is átviheted a kedvenceidet: lásd lent a [fájlos mentést](#beállítások-átvitele-fájllal-android--linux).

A telefonok saját Google-biztonsági mentése (Android Auto Backup) a helyi adatokat egyébként is menti, a Drive-szinkron viszont azonnal és bármelyik eszközre működik.

### Egyszeri beállítás a saját buildhez

A Google-bejelentkezéshez a **saját** alkalmazásod azonosítóját be kell jegyezned a Google Cloudban (ingyenes, kód nem kell hozzá):

1. [Google Cloud Console](https://console.cloud.google.com/) → új projekt.
2. **API-k és szolgáltatások → Könyvtár** → *Google Drive API* → Engedélyezés.
3. **OAuth-hozzájárulási képernyő** (Google Auth Platform) → típus: *Külső*; add hozzá a `https://www.googleapis.com/auth/drive.appdata` hatókört. Amíg az app *Tesztelés* állapotú, a **Tesztfelhasználók** közé vedd fel a saját Google-fiókjaidat.
4. **Hitelesítő adatok → OAuth-ügyfélazonosító létrehozása** → típus: *Android*:
   * csomagnév: `hu.sleepy.radio`
   * SHA-1 ujjlenyomat az **APK aláírókulcsáról**:

     ```bash
     # debug kulcs
     keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
     # saját release kulcs
     keytool -list -v -keystore radio.jks -alias <alias>
     ```

Az ügyfélazonosítót nem kell a kódba írni, a Google a csomagnév és az aláírás alapján ismeri fel az appot. Fontos, hogy az **APK-t ugyanazzal a kulccsal írd alá**, amelynek az SHA-1-ét megadtad (lásd lent a CI-aláírásnál).

---

## Fordítás

### Android

Nyisd meg a projektet **Android Studióban** (Ladybug vagy újabb, JDK 17), és futtasd, vagy parancssorból:

```bash
gradle wrapper --gradle-version 8.10.2   # egyszer, a wrapper létrehozásához
./gradlew assembleRelease                # APK: app/build/outputs/apk/release/
```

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
npm run dist        # dist/android.Radio-<verzió>-x86_64.AppImage
```

### GitHub Actions

A `.github/workflows/build.yml` minden pushra megépíti az APK-t és az AppImage-et (letölthető *artifact*-ként), a `v*` címkére pedig **Release**-t is készít a két fájllal.

Stabil, a Google-bejelentkezéshez is használható APK-aláíráshoz add meg a repo *Secrets* közt:

| Titok | Tartalom |
|---|---|
| `RADIO_KEYSTORE_B64` | a `.jks` kulcstár base64-ben (`base64 -w0 radio.jks`) |
| `RADIO_KEYSTORE_PASSWORD` | kulcstár jelszó |
| `RADIO_KEY_ALIAS` | kulcs aliasa |
| `RADIO_KEY_PASSWORD` | kulcs jelszava |

---

## A projekt felépítése

```
android.Radio/
├── app/                          Android-alkalmazás (Kotlin, Jetpack Compose, Media3)
│   └── src/main/java/hu/sleepy/radio/
│       ├── PlaybackService.kt    háttér-lejátszó + médiakönyvtár (értesítés, Android Auto)
│       ├── StationRepository.kt  adólista (Radio Browser) + gyorsítótár
│       ├── Store.kt              kedvencek és beállítások
│       ├── DriveSync.kt          Google Drive appDataFolder szinkron
│       ├── RadioViewModel.kt     felület állapota, a lejátszó vezérlése
│       └── Ui.kt, Theme.kt       Compose felület
├── desktop/                      Linux-verzió (Electron → AppImage)
│   ├── main.js, preload.js       főfolyamat, adólista, fájlkezelés
│   ├── icy-proxy.js              helyi proxy: kiolvassa az aktuális számot az adásból
│   ├── scripts/after-pack.js     indító-burkoló (sandbox-kapcsolók az AppImage-hez)
│   └── renderer/                 felület
├── assets/                       ikon (SVG/PNG), generáló szkript, képernyőkép
└── .github/workflows/build.yml   CI: APK + AppImage + Release
```

### Hogyan jelenik meg az aktuális szám?

A legtöbb internetes rádió a hangfolyamba ágyazva küldi az éppen szóló számot (ICY-metaadat). Androidon a Media3 olvassa ki, és a rendszer lejátszóvezérlője (értesítés, lezárási képernyő, autó) ezt mutatja. Az asztali verzió egy helyi proxyn keresztül veszi az adást, kiszedi belőle a címet, a tiszta hangot pedig a lejátszónak adja tovább, így az adás egyetlen kapcsolaton fut.

### Beállítások átvitele fájllal (Android ↔ Linux)

Az Android és az asztali verzió ugyanazt a JSON-fájlt írja és olvassa:

* **Androidon:** Beállítások → *Mentés fájlba* / *Betöltés fájlból*.
* **Linuxon:** oldalsáv alja → *Beállítások mentése fájlba* / *Beállítások betöltése*.

A fájl bármelyik irányba betölthető (például e-mailben, felhős tárhelyen vagy USB-n átküldve). Betöltéskor a kedvencek és a beállítások felülíródnak, az Android-téma viszont megmarad, mert az asztali fájlban nincs téma.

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
  "resumeOnStart": false
}
```

---

## Adatvédelem

* Nincs analitika, reklám vagy követés.
* Az app csak ide csatlakozik: a Radio Browser adólistához, az általad választott adás szerveréhez, és **csak ha bekapcsolod a szinkront**, a Google Drive-hoz.
* A felhős mentés tartalma: a kedvenc adóid, a téma és két kapcsoló. Személyes adat nincs benne.

## Ismert korlátok

* Az asztali verzióban nincs Google-bejelentkezés, ott a fájlos mentés/betöltés a megoldás (Androidon is elérhető ugyanaz a fájlos út).
* Néhány adó csak saját, nem szabványos lejátszóval hallgatható, vagy időnként váltogatja a stream címét. Ilyenkor frissítsd az adólistát.
* Az adók logói és adásai a jogtulajdonosaiké, az app csak a nyilvános streamekre hivatkozik.

## Közreműködés

Hibabejelentést és pull requestet szívesen fogadok. Új adót érdemes a Radio Browserbe felvenni, így mindenki profitál belőle.

## Licenc

[GNU General Public License v3.0](LICENSE)
