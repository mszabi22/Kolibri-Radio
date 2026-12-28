# Változásnapló

A formátum a [Keep a Changelog](https://keepachangelog.com/hu/1.1.0/) ajánlást követi, a verziózás a [SemVer](https://semver.org/lang/hu/) szerint történik.
Minden kiadásnál a `VERSION` fájlt, ezt a naplót és a Release címkéjét (`v<VERSION>`) együtt kell frissíteni.

## [1.5.0] - 2026-12-28

### Hozzáadva
- **Időjárás-előrejelzés** minden változatban (Android telefon és TV, Linux): az időjárás-jelzésre kattintva megnyílik az előrejelzés **Ma** (óránként), **3 nap**, **1 hét** (naponta) és **30 nap** (heti összesítés) nézettel. Android TV-n a jelzés távirányítóval is fókuszálható, az ablak sorai is léptethetők.
- A 30 napos nézet az Open-Meteo szezonális API-jának ECMWF EC46 kilátását használja (ensemble-tagok átlagával). Ha ez nem érhető el, a 16 napos előrejelzésből készít heti összesítést, és jelzi, hogy ez a tartalék.

## [1.4.4] - 2026-12-25

### Módosítva
- A régi GitHub-cím (`android.Radio`) minden maradványa lecserélve az új címre (https://github.com/mszabi22/Kolibri-Radio): az Android és a Linux Névjegy hibabejelentés-linkje, az önfrissítés kiadás-lekérdezése, a hálózati kérések User-Agent neve és a tesztek is.

### Javítva
- Android: az éppen szóló dal címe az értesítésben (és a lezárási képernyőn, Android Auto-ban) is megjelenik, nem csak az appban. A lejátszó metaadata közvetlenül a kapott dalcímből áll össze, és címváltáskor az értesítés frissül.

## [1.4.3] - 2026-12-25

### Módosítva
- A Névjegy linkje az új projektcímre mutat: https://github.com/mszabi22/Kolibri-Radio.

## [1.4.2] - 2026-12-24

### Módosítva
- A projekt GitHub-címe: https://github.com/mszabi22/Kolibri-Radio. Az alkalmazásban a Névjegy linkjei, az önfrissítés (a kiadások lekérdezése), a README és a build-jelvény is az új címre mutat.

### Javítva
- Android: az éppen szóló dal címe az értesítésben (és a lezárási képernyőn, Android Auto-ban) is megjelenik, nem csak az appban. A lejátszó metaadata mostantól közvetlenül a kapott dalcímből áll össze, és címváltáskor az értesítés frissül.

## [1.4.1] - 2026-12-24

### Javítva
- Android: a `Focus.kt` fordítási hibája (hiányzó `dp` import), ami miatt a GitHub Actions Android-build nem futott le az 1.4.0-s kiadásnál. Az 1.4.0 tartalma változatlan, ez a kiadás a javított, lefordítható állapot.

## [1.4.0] - 2026-12-23

### Módosítva
- **Az alkalmazás új neve: Kolibri Rádió** (korábban android.Radio) Androidon és Linuxon is: ikon alatti név, felső sor, Névjegy, tálca, alkalmazásmenü-bejegyzés. A kiadási fájlok nevei is követik: `Kolibri-Radio-<verzió>.apk` és `Kolibri-Radio-<verzió>-x86_64.AppImage`. A csomagazonosító (`hu.sleepy.radio`), a beállítások helye és a fájlos mentés formátuma nem változott, ezért a meglévő telepítés és adatok megmaradnak. A GitHub-tároló neve android.Radio marad.
- **Új ikon**: kolibri fülhallgatóval, zenét hallgat. Android (adaptív, témázható monokróm és értesítési változattal), Linux (alkalmazásmenü, tálca), TV banner és README egyaránt ezt használja. A rajz generátora: `assets/make_icon.py`.
- A keresőmező nem látszik állandóan felül: a **Keresés** gomb a Sorrend gomb mellett van, és a mező csak a megnyomása után jelenik meg.
- Android TV: a távirányítós fókusz sorrendje lefelé: ébresztő, beállítások, Kedvencek/Összes fül, Sorrend, Keresés, (kereső mező,) műfajok, rádióadók.
- Android TV: **jól látható fókuszkeret** minden gombon, kapcsolón, fülön, listaelemen, a Beállításokban és a párbeszédablakokban is.

### Javítva
- Android: az alkalmazás saját frissítése a régi verzió fölé települ. A CI-build mostantól stabil aláíró kulccsal készül (`signing/kolibri.jks`, lásd `signing/README.md`); korábban minden futás más kulcsot használt, ezért az Android visszautasította a frissítést.
- Android: ha az új APK mégis más kulccsal van aláírva (például az első, kulcsváltós frissítésnél), az app végigvezet a tiszta telepítésen: elmenti az APK-t és a beállításokat a Letöltések mappába, eltávolítja a régi verziót, utána a letöltött APK-ból telepíthető az új.

## [1.3.0] - 2026-12-22

### Hozzáadva
- A kedvencek sorrendje módosítható mindhárom felületen: Androidon (telefon és TV) a *Sorrend* gombbal feljebb/lejjebb léptetve, Linuxon nyilakkal és húzással.
- Android TV: az app előtérben futása alatt nem kapcsol be a képernyővédő, és a kijelző sem alszik el.
- A workflow figyelmeztet, ha a Release címkéje nem egyezik a `VERSION` fájllal, vagy a `CHANGELOG.md`-ben nincs bejegyzés az aktuális verzióhoz (a build ettől még lefut).

### Javítva
- Android: az éppen szóló szám címe (ICY-metaadat) nem jelent meg. Mostantól a lejátszó közvetlenül adja át a felületnek, az adó nevét pedig az adólistából keresi ki, így a cím biztosan látszik.

## [1.2.0] - 2026-12-21

### Hozzáadva
- **Alkalmazás frissítése** a Beállításokban (Android és Linux): a GitHub legfrissebb kiadásának keresése, letöltése és telepítése SHA-256 ellenőrzéssel. Androidon a rendszertelepítő végzi a telepítést, Linuxon az AppImage lecserélődik és az app újraindul.
- Automatikus kiadás-készítés GitHub Actions-szel: új Release közzétételekor az APK, az AppImage és a `SHA256SUMS.txt` felkerül a Release-re, a fájlnevekben a verziószámmal.
- A Release címkéjének egyeznie kell a `VERSION` fájllal, különben a workflow hibával leáll.
- Verzió-teszt: a `VERSION` fájl és az asztali `package.json` eltérését a `npm test` jelzi.

## [1.1.0] - 2026-12-20

### Hozzáadva
- Helyi időjárás (Open-Meteo) mindkét verzióban, a Beállításokban kikapcsolható és városra állítható.
- Android TV: dátum és idő a felső sor közepén.
- Android TV: a Vissza gomb dupla megnyomása leállítja a zenét és kilép; az OK gomb a kiválasztott adón szünet/folytatás.
- Android TV-s kezdőképernyő-bejegyzés és banner.
- Elalvás-időzítő (15–90 perc, a hang lassan elhalkul) és ébresztő kiválasztott csatornával, fokozatosan erősödő hanggal.
- Névjegy panel mindkét verzióban.
- A kedvencek az alapnézet.
- Linux: automatikus telepítés a rendszerbe az első indításkor, tálcaikon, indítás a rendszerrel (az ébresztőhöz).
- Beállítások fájlba mentése és betöltése (Android ↔ Linux kompatibilis JSON).
- Egységes `VERSION` fájl és `scripts/set-version.sh`.

### Eltávolítva
- A Google-fiókos (Drive) beállításmentés, helyette a fájlos átvitel marad.

### Javítva
- Linux: az AppImage indítási hibája (`/dev/shm`, sandbox) egy indító-burkolóval megoldva.

## [1.0.0] - 2026-12-16

### Hozzáadva
- Magyarországi online rádiók az interneten (Radio Browser adatbázis), keresés és szűrés zenei műfaj szerint.
- Android: háttérlejátszás, értesítés az aktuális számmal, Android Auto.
- Linux AppImage az asztali használathoz.
- Kedvencek, sötét/világos téma, ikon.
