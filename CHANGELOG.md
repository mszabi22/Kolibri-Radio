# Változásnapló

A formátum a [Keep a Changelog](https://keepachangelog.com/hu/1.1.0/) ajánlást követi, a verziózás a [SemVer](https://semver.org/lang/hu/) szerint történik.
Minden kiadásnál a `VERSION` fájlt, ezt a naplót és a Release címkéjét (`v<VERSION>`) együtt kell frissíteni.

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
