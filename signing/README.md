# Aláíró kulcs

A `kolibri.jks` egy **nem titkos projekt-kulcs** (jelszó: `kolibri`). Azért van a tárolóban, hogy a GitHub Actions minden
buildje ugyanazzal a kulccsal íródjon alá. Így az új verzió az **alkalmazás saját frissítésével is a régi fölé települ**
(ha a kulcs minden futásnál más lenne, az Android elutasítaná a frissítést).

* Személyes használatra ez elég. Aki hozzáfér a kulcshoz, az hozzá tud írni „frissítést" az apphoz, ezért a közzé tett
  kulccsal csak olyan APK-t szabad telepíteni, ami tőled származik (a Release SHA256SUMS.txt fájlával ellenőrizhető).
* Ha ennél erősebb védelmet szeretnél, add meg a repo titkai közt a `RADIO_KEYSTORE_B64`, `RADIO_KEYSTORE_PASSWORD`,
  `RADIO_KEY_ALIAS`, `RADIO_KEY_PASSWORD` értékeket. Ezek a release buildet írják alá, a saját titkos kulcsoddal.
* A kulcs cseréjekor az Android egyszer nem engedi a felülre telepítést: ilyenkor az app saját frissítése tiszta telepítésre
  (eltávolítás + telepítés) vezet végig.
