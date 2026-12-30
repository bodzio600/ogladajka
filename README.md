<p align="center"><img src="docs/ikona.png" width="150" alt="Ikona Oglądajki: wiaderko popcornu z dużymi oczami"></p>

<h1 align="center">Oglądajka</h1>

<p align="center">Filmy i seriale na telewizorze z Androidem, obsługiwane samym pilotem.</p>

<p align="center"><a href="https://github.com/bodzio600/ogladajka/releases/latest/download/Ogladajka.apk"><b>Pobierz APK</b></a> · <a href="#instalacja">Instalacja</a> · <a href="#pilot">Pilot</a> · <a href="AGENT.md">Dla programistów</a></p>

![Lista filmów z okładkami, ocenami i filtrami](docs/filmy.jpg)

Strona zaluknij.cc jest zrobiona pod myszkę. Oglądajka pokazuje jej katalog w dużej siatce, dokłada okładki i oceny, a na stronie z filmem sama klika ▶.

## Co potrafi

- **Filtry takie jak na stronie**, osobno dla filmów i seriali.
- **Lista bez końca.** Kolejne strony dokładają się same podczas przewijania.
- **Oceny i okładki** z IMDb, a gdy tam ich brakuje, z Filmwebu.
- **Zwiastuny** z YouTube, najpierw po polsku, potem po angielsku.
- **Zawsze świeża lista:** po powrocie do aplikacji filmy wczytują się od nowa.
- **Aktorzy ze zdjęciami:** widać ich już podczas ładowania filmu.
- **Aktualizacje z opisem zmian:** aplikacja sama sprawdza nową wersję i pokazuje, co się zmieniło.
- **Przerwany film:** gdy aplikacja zamknie się w trakcie, przy następnym starcie zapyta, czy oglądać dalej.
- **Szczegóły po polsku:** aktorzy, opinie, fabuła i ciekawostki z Filmwebu.
- **Wszystkie źródła z serwisu.** Skasowane filmy znikają z listy, a gdy źródło nie działa, włącza się następne.
- **Zapamiętane miejsce** w filmie i ulubione.
- **Szukanie** także głosem, przez mikrofon w pilocie. Wyniki są od najnowszych, można przełączyć na A–Z.
- **Zaskocz mnie**, czyli losowy film na wieczór bez pomysłu.

## Jak to wygląda

**Karta filmu:** krótki opis, oglądanie i zwiastun. Lista źródeł otwiera się po wybraniu „Oglądaj”.

![Karta filmu z oceną, opisem i przyciskiem Oglądaj](docs/karta.jpg)

**Źródła:** przy każdym widać, kiedy ostatnio działało albo zgłosiło błąd.

![Lista źródeł filmu z informacją o błędzie](docs/zrodla.jpg)

**Opis i szczegóły:** aktorzy ze zdjęciami, oceny widzów i krytyków, fragment recenzji i ciekawostki, wszystko po polsku.

![Okno szczegółów z aktorami, opiniami i ciekawostkami](docs/szczegoly.jpg)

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

Potrzebny jest **telewizor z Androidem** albo **przystawka z Androidem** (wersja 9+).

### Sposób 1: z telefonu, bez komputera

1. Zainstaluj [Send files to TV](https://play.google.com/store/apps/details?id=com.yablio.sendfilestotv) na telefonie z Androidem i na telewizorze. Oba urządzenia muszą być w tej samej sieci Wi-Fi.
2. Pobierz na telefon [Ogladajka.apk](https://github.com/bodzio600/ogladajka/releases/latest/download/Ogladajka.apk).
3. Na telewizorze otwórz Send files to TV i wybierz **Receive** (Odbierz).
4. Na telefonie wybierz **Send** (Wyślij), wskaż `Ogladajka.apk`, a potem telewizor.
5. Na telewizorze otwórz odebrany plik i potwierdź instalację. Gdy Android zapyta, zezwól na instalowanie z tego źródła.

Jeśli plik nie chce się otworzyć, znajdź go w folderze pobranych dowolnym menedżerem plików na telewizorze.

### Sposób 2: z komputera z Windows, przez ADB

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

**Aktualizacje:** od wersji 1.8 aplikacja przy starcie sama sprawdza, czy jest nowsza wersja, i pokazuje, co się zmieniło. Wybierz „Zainstaluj teraz” i potwierdź instalację. Za pierwszym razem Android poprosi o zgodę na instalowanie z Oglądajki. Starsze wersje trzeba raz zaktualizować ręcznie, tak samo jak przy instalacji. Ulubione i zapisane miejsca zostają.

Wyjątek: wersje do 1.4 miały inny identyfikator, więc 1.5 zainstaluje się obok nich jako osobna aplikacja. Starą można potem odinstalować, ale jej ulubione i zapisane miejsca nie przejdą same.

## Gdy coś nie działa

| Objaw | Co to znaczy |
|---|---|
| Strona prosi o potwierdzenie, że jesteś człowiekiem | To Cloudflare. **Poczekaj chwilę**, często sprawdzenie kończy się samo. Jeśli pojawi się pole do zaznaczenia, zaznacz je pilotem i znowu poczekaj. Aplikacja tego nie omija. |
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

- **Xiaomi Mi Box (Android 9):** działa w wersji 1.8.
- **Innopia DTC9740 (Android 14):** starsza wersja działa, ale dźwięk piszczy. Przyczyna nie jest jeszcze znana, a nowszych tam nie sprawdzano.

## Uwagi

To prywatny projekt, niezwiązany z zaluknij.cc, IMDb, Filmwebem ani YouTube. Aplikacja nie przechowuje filmów, tylko otwiera strony, na których są umieszczone. Okładki na zrzutach należą do ich właścicieli.

Kod jest na licencji [Apache 2.0](LICENSE).
