<p align="center"><img src="docs/ikona.png" width="150" alt="Ikona Oglądajki: wiaderko popcornu z dużymi oczami"></p>

<h1 align="center">Oglądajka</h1>

<p align="center">Filmy i seriale na telewizorze z Androidem, obsługiwane samym pilotem.</p>

<p align="center"><a href="Ogladajka.apk"><b>Pobierz APK</b></a> · <a href="#instalacja">Instalacja</a> · <a href="#pilot">Pilot</a> · <a href="AGENT.md">Dla programistów</a></p>

![Lista filmów z okładkami, ocenami i filtrami](docs/filmy.jpg)

Strona zaluknij.cc jest zrobiona pod myszkę. Oglądajka pokazuje jej katalog w dużej siatce, dokłada okładki i oceny, a na stronie z filmem sama klika ▶.

## Co potrafi

- **Filtry takie jak na stronie**, osobno dla filmów i seriali.
- **Lista bez końca.** Kolejne strony dokładają się same podczas przewijania.
- **Oceny i okładki** z IMDb, a gdy tam ich brakuje, z Filmwebu.
- **Zwiastuny** z YouTube, najpierw po polsku, potem po angielsku.
- **Zapasowe źródła.** Gdy jedno nie działa, włącza się następne.
- **Zapamiętane miejsce** w filmie i ulubione.
- **Szukanie głosem** przez mikrofon w pilocie.
- **Zaskocz mnie**, czyli losowy film na wieczór bez pomysłu.

## Jak to wygląda

**Karta filmu:** opis, obsada, źródła i zwiastun.

![Karta filmu z oceną, opisem i listą źródeł](docs/karta.jpg)

**Uruchamianie:** pierwsze źródło nie odpowiedziało, więc aplikacja sama próbuje kolejnego.

![Ekran ładowania z informacją o przejściu na następne źródło](docs/start.jpg)

| Seriale | Szukanie |
|---|---|
| ![Lista najczęściej oglądanych seriali](docs/seriale.jpg) | ![Wyniki wyszukiwania dla słowa harry](docs/szukaj.jpg) |

## Pilot

| Przycisk | Film | Zwiastun |
|---|---|---|
| OK | pauza / start | pauza / start |
| Lewo, prawo | 10 s, a przy szybkim klikaniu 30, 60 i 120 s | 10 s |
| Góra, dół | głośność | – |
| Wstecz | dwa razy: wyjście z filmu | powrót do karty filmu |

## Instalacja

Potrzebny jest telewizor albo przystawka z Androidem 9 lub nowszym.

1. Pobierz [Ogladajka.apk](Ogladajka.apk).
2. Na telewizorze włącz opcje programisty i debugowanie przez sieć.
3. Na komputerze z `adb` wpisz:

```bash
adb connect ADRES_TELEWIZORA:5555
adb -s ADRES_TELEWIZORA:5555 install -r Ogladajka.apk
```

Nowszą wersję instaluje się tak samo. Ulubione i zapisane miejsca zostają.

## Gdy coś nie działa

| Objaw | Co to znaczy |
|---|---|
| Strona prosi o potwierdzenie, że jesteś człowiekiem | To Cloudflare. Trzeba przejść je samemu, aplikacja tego nie omija. |
| Film długo się ładuje | Niektóre źródła startują prawie minutę. Po 90 s włączy się następne. |
| Brak oceny, okładki lub zwiastuna | Nie było pewnego dopasowania. Lepiej nic niż dane innego filmu. |

## Budowanie

Projekt nie używa Gradle. Skrypt `build.sh` ma wpisane ścieżki do narzędzi z Homebrew na Macu (JDK 17 i Android SDK 34).

```bash
node test-player.js && node test-list.js && bash test-trailer.sh && bash build.sh
```

Gotowy `Ogladajka.apk` pojawi się w głównym folderze. Klucz podpisu `klucz.jks` nie jest w repo. Bez niego skrypt utworzy nowy, a taki APK nie zaktualizuje już zainstalowanej aplikacji.

Budowa aplikacji, źródła danych i znane pułapki są opisane w [AGENT.md](AGENT.md).

## Stan na 30.12.2026

- **Xiaomi Mi Box (Android 9):** działa w wersji 1.2.
- **Innopia DTC9740 (Android 14):** starsza wersja działa, ale dźwięk piszczy. Przyczyna nie jest jeszcze znana, a wersji 1.2 tam nie sprawdzano.

## Uwagi

To prywatny projekt, niezwiązany z zaluknij.cc, IMDb, Filmwebem ani YouTube. Aplikacja nie przechowuje filmów, tylko otwiera strony, na których są umieszczone. Okładki na zrzutach należą do ich właścicieli.

Kod jest na licencji [Apache 2.0](LICENSE).
