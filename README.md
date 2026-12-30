<p align="center"><img src="docs/ikona.png" width="150" alt="Ikona Oglądajki: wiaderko popcornu z dużymi oczami"></p>

<h1 align="center">Oglądajka</h1>

<p align="center"><b>Tylko filmy i seriale z zaluknij.cc.</b> Oglądaj na Android TV. Wystarczy pilot.</p>

<p align="center"><a href="https://github.com/bodzio600/ogladajka/releases/latest/download/Ogladajka.apk"><b>Pobierz APK</b></a> · <a href="#instalacja">Instalacja</a> · <a href="#pilot">Pilot</a> · <a href="AGENT.md">Dla programistów</a></p>

![Lista filmów z okładkami, ocenami i filtrami](docs/filmy.jpg)

## Co potrafi

- Powiedz tytuł do pilota albo wpisz pierwsze 3 znaki.
- Filtruj filmy i sprawdzaj nowe odcinki seriali.
- Zapisuj ulubione i wracaj do miejsca, w którym przerwałeś.
- Nie wiesz, co obejrzeć? „Zaskocz mnie” wylosuje film.

## Jak to wygląda

Oceny z IMDb i Filmwebu, zwiastuny z YouTube.

![Karta filmu z oceną, opisem i przyciskiem Oglądaj](docs/karta.jpg)

Sprawdź, które źródła ostatnio działały.

![Lista źródeł filmu z informacją o błędzie](docs/zrodla.jpg)

Fabuła, obsada i ciekawostki z Filmwebu po polsku.

![Okno szczegółów z aktorami, opiniami i ciekawostkami](docs/szczegoly.jpg)

Źródło nie działa? Oglądajka sama próbuje kolejnego.

![Ekran ładowania z informacją o przejściu na następne źródło](docs/start.jpg)

| Seriale | Szukanie |
|---|---|
| ![Lista najczęściej oglądanych seriali](docs/seriale.jpg) | ![Wyniki wyszukiwania dla słowa harry](docs/szukaj.jpg) |

## Pilot

| Przycisk | Film | Zwiastun |
|---|---|---|
| OK | pauza / start | pauza / start |
| Lewo, prawo | 10 s, a przy szybkim klikaniu 30, 60 i 120 s | 10 s |
| Góra, dół | głośność | brak funkcji |
| Wstecz | naciśnij dwa razy, by wyjść z filmu | powrót do karty filmu |

## Instalacja

Potrzebujesz telewizora lub przystawki z Androidem 9 lub nowszym oraz dostępu do internetu.

### Z telefonu z Androidem

1. Zainstaluj [Send files to TV](https://play.google.com/store/apps/details?id=com.yablio.sendfilestotv) na telefonie z Androidem i na telewizorze. Oba urządzenia muszą być w tej samej sieci Wi-Fi.
2. Pobierz na telefon [Ogladajka.apk](https://github.com/bodzio600/ogladajka/releases/latest/download/Ogladajka.apk).
3. Na telewizorze otwórz Send files to TV i wybierz **Receive** (Odbierz).
4. Na telefonie wybierz **Send** (Wyślij), wskaż `Ogladajka.apk`, a potem telewizor.
5. Na telewizorze otwórz odebrany plik i potwierdź instalację. Gdy Android zapyta, zezwól na instalowanie z tego źródła.

Jeśli plik nie chce się otworzyć, znajdź go w folderze pobranych dowolnym menedżerem plików na telewizorze.

### Z komputera z Windows przez ADB

1. Na telewizorze wejdź w Ustawienia → Informacje i kliknij 7 razy „Kompilacja”. W opcjach programisty włącz debugowanie USB lub sieciowe (nazwa zależy od urządzenia).
2. Pobierz [małą paczkę ADB od Google](https://dl.google.com/android/repository/platform-tools-latest-windows.zip) (ZIP, około 8 MB) i rozpakuj ją. Niczego nie trzeba instalować.
3. Pobierz [Ogladajka.apk](https://github.com/bodzio600/ogladajka/releases/latest/download/Ogladajka.apk) i wrzuć do rozpakowanego folderu `platform-tools`, obok `adb.exe`.
4. Otwórz ten folder, wpisz `cmd` w pasku adresu i naciśnij Enter.
5. Wpisz poniższe polecenia. Adres IP telewizora znajdziesz w jego ustawieniach sieci.

```bat
adb connect ADRES_IP_TELEWIZORA:5555
adb install -r Ogladajka.apk
```

Przy pierwszym połączeniu telewizor zapyta o zgodę na debugowanie. Zaakceptuj ją i powtórz oba polecenia. Po instalacji najlepiej wyłączyć debugowanie.

### Aktualizacja

Od wersji 1.8 Oglądajka sama sprawdza aktualizacje przy starcie. Wybierz „Zainstaluj teraz” i potwierdź instalację. Starsze wersje zaktualizuj ręcznie.

Wersje do 1.4 mają inny identyfikator. Nowa aplikacja zainstaluje się obok starej, bez jej ulubionych i postępów.

## Gdy coś nie działa

| Objaw | Co to znaczy |
|---|---|
| Strona prosi o potwierdzenie, że jesteś człowiekiem | To Cloudflare. **Poczekaj chwilę**, często sprawdzenie kończy się samo. Jeśli pojawi się pole do zaznaczenia, zaznacz je pilotem i znowu poczekaj. Aplikacja tego nie omija. |
| Film długo się ładuje | Niektóre źródła startują prawie minutę. Jeśli odtwarzacz utknie przed startem, po 90 sekundach aplikacja może przejść do kolejnego źródła. |
| Brak oceny, okładki lub zwiastuna | Aplikacja mogła nie znaleźć danych lub nie rozpoznać tytułu. |

## Budowanie

Projekt nie używa Gradle. Skrypt `build.sh` ma wpisane ścieżki do narzędzi z Homebrew na Macu (JDK 17 i Android SDK 34).

```bash
node test-player.js && node test-list.js && bash test-trailer.sh && bash build.sh
```

Gotowy `Ogladajka.apk` pojawi się w głównym folderze. Klucz podpisu `klucz.jks` nie jest w repo. Bez niego skrypt utworzy nowy, a taki APK nie zaktualizuje już zainstalowanej aplikacji.

Budowa aplikacji, źródła danych i znane pułapki są opisane w [AGENT.md](AGENT.md).

## Testy na telewizorach i przystawkach (30.12.2026)

W kodzie jest już wersja 1.10. Poniższe wyniki dotyczą starszych wersji.

- Na Xiaomi Mi Box (Android 9) działa wersja 1.8.
- Na Innopii DTC9740 (Android 14) starsza wersja działa, ale dźwięk piszczy. Przyczyna nie jest jeszcze znana, a nowszych tam nie sprawdzano.

## Uwagi

To prywatny projekt, niezwiązany z zaluknij.cc, IMDb, Filmwebem ani YouTube. Aplikacja nie przechowuje filmów, tylko otwiera strony, na których są umieszczone. Okładki na zrzutach należą do ich właścicieli.

Kod jest na licencji [Apache 2.0](LICENSE).
