# Oglądajka – ściąga dla agenta

Aplikacja na Android TV (`pl.ogladajka`) do przeglądania zaluknij.cc i oglądania filmów pilotem. Działa na Xiaomi Mi Box (Android 9, 2 GB RAM). Z użytkownikiem rozmawiaj po polsku, prosto i krótko. Teksty w aplikacji też mają być naturalne.

## Pliki

| Plik | Co robi |
|---|---|
| `Main.java` | cała aplikacja: ekran, katalog, odtwarzacz, oceny, mowa |
| `assets/list.js` | czyta listy i karty filmów ze strony; tu jest lista obsługiwanych hostingów |
| `assets/player.js` | steruje odtwarzaczem na stronie hostingu (`window.ogladajka`) |
| `assets/seed.json` | startowa lista filmów na pierwsze uruchomienie |
| `Trailer.java`, `assets/trailer.html` | szuka zwiastuna w YouTube i odtwarza go w oficjalnym odtwarzaczu |
| `test-list.js`, `test-player.js`, `test-trailer.sh` | testy |
| `build.sh` | buduje bez Gradle i kładzie gotowy `Ogladajka.apk` w głównym folderze |
| `klucz.jks` | klucz podpisu. **Nie usuwać i nie podmieniać**: bez niego Android odrzuci aktualizację, a odinstalowanie kasuje ulubione i postęp |

Repo: `git@github.com:bodzio600/ogladajka.git` (publiczne). **Commituj i wysyłaj dopiero po udanych testach.** `klucz.jks` i `build/` są w `.gitignore` i nie mogą trafić do repo; klucz trzymaj w osobnej kopii.

## Budowanie i instalacja

```bash
node test-player.js && node test-list.js && bash test-trailer.sh
bash build.sh
adb connect 192.168.100.22:5555
adb -s 192.168.100.22:5555 install -r Ogladajka.apk
```

**Zasada: finalny APK zawsze leży w głównym folderze projektu jako `Ogladajka.apk`.** `build.sh` kopiuje go tam sam. Po każdej zmianie w aplikacji zbuduj ją od nowa i po udanych testach wyślij APK do repo w tym samym commicie co kod, żeby plik w repo zawsze był najnowszy. Nie zostawiaj tam wersji testowej (debug).

Identyfikator paczki to `pl.ogladajka` (do wersji 1.4 był inny). Nie zmieniaj go więcej: dla Androida nowy identyfikator to nowa aplikacja, bez ulubionych i postępu.

**Wygląd:** tło ciemna śliwka (`#1C0F24`, `#57284F`), akcent morelowy (`#FFA45C`), tekst kremowy (`#FFF6EA`), gwiazdki ocen złote (`#FFD65C`). Maskotka to wiaderko popcornu z oczami (`logo.png`, `banner.png`; mniejsze kopie w `res/drawable-xhdpi/`).

## Wersje i aktualizacje

Aplikacja przy każdym starcie sprawdza `releases/latest` w tym repo (`checkUpdate()` w `Main.java`). Gdy wydanie jest nowsze, pyta o zgodę, pobiera `Ogladajka.apk` i oddaje go instalatorowi Androida. Dlatego błędny numer lub plik w Releases psuje aktualizacje u wszystkich.

1. Numer ustawiasz tylko w `AndroidManifest.xml`: `versionName` X.Y rośnie (po 1.9 jest 1.10), `versionCode` zawsze +1. Raz wydanego numeru nie używaj ponownie.
2. `bash build.sh`, testy, sprawdzenie na urządzeniu, commit „Wersja X.Y” z APK, push na main.
3. `bash wydaj.sh`. Opis wydania skrypt bierze z commitów od ostatniego wydania: z linii zaczynających się od `- `. Pisz je w treści commita prostym językiem, bo użytkownik widzi je w okienku aktualizacji (także z pominiętych wersji). Zmiany bez znaczenia dla użytkownika opisuj bez `- `. Skrypt sprawdza numery, APK, stan repo i testy, a potem tworzy wydanie `vX.Y` z plikiem `Ogladajka.apk`. Nie twórz wydań ręcznie i nie zmieniaj nazwy pliku ani wzoru tagu.

- Próba przed udostępnieniem: `bash wydaj.sh --prerelease` (aplikacja takich nie widzi), potem `gh release edit vX.Y --prerelease=false --latest`.
- APK musi być podpisany tym samym `klucz.jks`, inaczej Android odrzuci aktualizację. Po aktualizacji aplikacja się zamyka i trzeba ją otworzyć ponownie. Cofnąć wersji się nie da: błąd naprawia się kolejnym, wyższym numerem.
- Aktualizacja idzie zawsze od razu do najnowszego wydania, z pominięciem pośrednich (np. 1.8 → 2.1). Dlatego każda wersja musi umieć odczytać dane zapisane przez dowolną starszą.
- Aplikacje do wersji 1.7 nie mają aktualizacji, trzeba je raz zaktualizować ręcznie.

## Co potrafi

- **Menu:** Filmy, Seriale, Nowe odcinki, Zaskocz mnie, Szukaj, Ulubione, a po prawej ‹ › ↻ ⋯. Kod odwołuje się do przycisków po numerze (`section()`, `show()`), więc kolejność ma znaczenie.
- **Sortowanie:** pigułki pod menu. Filmy: `/filmy-online/sort:KOD/?page=N` (link, date, vote, premiere, view, rate). Seriale: `sort=` w `seriesUrl()`.
- **Kolejność w wyszukiwarce:** `hits()` sortuje według roku (domyślnie) albo A–Z. Rok serialu pochodzi z IMDb lub Filmwebu (`seriesYear()`) i dochodzi z opóźnieniem, dlatego `resort()` układa wyniki jeszcze raz. Tytuły bez roku są na końcu.
- **Ciągłe przewijanie:** wejście w dwa ostatnie rzędy woła `more()`. Limit to 15 stron w jednej siatce, dalej przycisk ›.
- **Pasek kroków:** `step()` na dole ekranu mówi, co się dzieje; `failed()` pokazuje błąd.
- **Odświeżanie:** po otwarciu aplikacji i po powrocie do niej zapisana lista jest na ekranie, a nowa wczytuje się w tle (`onRestart()`, `renew()`, `stale()`). Otwarty film lub karta mają pierwszeństwo, wtedy lista odświeża się po ich zamknięciu. Przewinięta lista zostaje, jeśli przerwa trwała poniżej 10 minut.
- **Okienko aktualizacji:** `offerUpdate()` pokazuje „Co nowego” z opisów wszystkich wydań nowszych od zainstalowanego (API GitHuba, `Version.changes()`). Bez tych opisów pytanie i tak się pojawia.
- **Przerwany film:** `play()` zapisuje w prefs `open` to, co jest odtwarzane, a wyjście przyciskiem Wstecz to kasuje. Jeśli wpis został (awaria, zamknięcie w tle), `offerFilm()` pyta przy starcie, czy oglądać dalej.
- **Karta filmu:** okładka, ocena, rok, czas, gatunek, opis i obsada. „Oglądaj” otwiera osobną listę źródeł z informacją, kiedy które ostatnio działało.
- **Opis i szczegóły:** `details()` dokłada z Filmwebu aktorów ze zdjęciami, oceny, zajawkę recenzji (z autorem), fabułę i ciekawostki. Brakujące części po prostu się nie pokazują. Nagłówki sekcji robi wspólne `heading()`.
- **Aktorzy przy ładowaniu:** `faces()` dokłada pod obsadą do 4 osób ze zdjęciem z Filmwebu (kolejność z `actors()`, wspólna z „Opisem i szczegółami”). Osoby bez zdjęcia są pomijane, a film na to nie czeka.
- **Zwiastun:** pozycja w karcie filmu. Szuka „tytuł rok zwiastun”, potem „tytuł zwiastun PL rok”, a gdy trafień jest mniej niż dwa, także „tytuł oryginalny rok trailer”. YouTube miesza wyniki, więc ten sam film może raz dostać polski, a raz angielski. `Trailer.rank()` odrzuca inne części, inne roczniki i recenzje. Lepiej nie pokazać nic niż zwiastun innego filmu. OK pauza, lewo/prawo 10 s, Wstecz wraca do karty.
- **Odtwarzanie:** automat klika ▶ za użytkownika; OK przed startem przełącza na tryb ręczny. Film wznawia się od zapisanego miejsca.
- **Pilot w filmie:** góra/dół głośność, OK pauza, lewo/prawo przewijanie, dwa razy Wstecz wyjście. Szybkie klikanie zwiększa skok: 10, 30, 60, 120 s (`step(int)`, `seek()`).
- **Szukanie głosem:** własne okno na `SpeechRecognizer`, nagrywa mikrofon pilota.

## Hostingi

Pokazujemy wszystkie linki z karty, także kilka z jednego serwisu. Kolejność ustala tablica `hosts` w `list.js`; nieznane serwisy trafiają na koniec.

- Serwisy ciągle zmieniają domeny odtwarzaczy, ale numer filmu na końcu adresu zostaje. Na tym opiera się `shouldOverrideUrlLoading` i `unwrap()` w `player.js`. Nie wpisuj domen na sztywno.
- `unwrap()` zamienia stronę na jej ramkę z tym samym numerem filmu. Wyjątek: Byse, którego odtwarzacz działa tylko w ramce.
- `dropDead()` przy otwarciu karty pyta wszystkie serwisy i usuwa linki z odpowiedzią 404 lub 410.
- Byse siedzi w ramce z innej domeny: nie widać pozycji, a jedyny znak, że gra, to dźwięk (`isMusicActive`). Przewijanie to wysyłanie strzałek.
- Lulustream dla skasowanych filmów zwraca zwykłą stronę z napisem „No such file” (`gone`).
- Przy błędzie `next()` sam włącza następne źródło.
- Lulustream potrafi pokazać informację o skasowaniu w swojej ramce, dlatego `deleted()` w `player.js` sprawdza też ramkę.
- Doodstream startuje nawet 50 s. Limit ładowania to 90 s (`stuck` w `track()`), nie skracaj go.
- Vidara po kilku skokach pokazuje okno „Noticed some buffering”; `player.js` sam wybiera „Not now”.
- Vidmoly pod adresem `/w/ID` daje 404, działa `/embed-ID.html` (zamiana w `list.js`).
- Savefiles pod `/v/ID` odsyła na stronę główną, działa `/e/ID` i przycisk `#vid_play`. 30.12.2026 ich serwer wideo odrzucał pobieranie (brak nagłówka CORS).
- Veev przy skasowanym filmie zostawia pusty odtwarzacz i napis „video has been removed”.
- Content.st nie pokazuje filmu przy włączonej blokadzie reklam (np. AdGuard DNS). Nie obchodzimy tego, `adblock` od razu przechodzi do następnego źródła.

## Skąd dane

1. zaluknij.cc: listy, karty, opisy, źródła. Tylko przez WebView.
2. IMDb: oceny z oficjalnego pliku `title.ratings.tsv.gz` (raz w tygodniu, `imdb.bin`), okładki z podpowiedzi wyszukiwarki. Bierz wpis o tym samym id, bo IMDb wstawia na początek reklamy.
3. Cinemeta: dopasowanie tytułu, reżyser, obsada, czas.
4. Filmweb: ocena i okładka **tylko** gdy IMDb ich nie ma; poza tym okno „Opis i szczegóły”. Seriale też są pod `/film/ID/`. Id zaczyna się od `fw`. Wymagany zgodny tytuł, a przy filmach także rok (±1).

Gdy dopasowanie jest niepewne, lepiej nie pokazać nic niż dane innego filmu.

## Pamięć podręczna

| Co | Gdzie | Jak długo |
|---|---|---|
| strony list | prefs `catalog`: `p1`, `f4_1`, `s2_1`; czas z przedrostkiem `t` | pierwsza strona do ponownego otwarcia aplikacji (najwyżej 12 h), dokładane 3 dni, kasowane po 14 dniach (pierwsze zostają) |
| oceny i id | prefs `imdb5` | 7 dni, brak wyniku 2 dni |
| adresy okładek | `img:ID` w `imdb5` | na stałe, brak okładki 2 dni |
| obrazki | cache HTTP | 96 MB |
| postęp, ulubione, stan źródeł | `catalog`: `at:`, `len:`, `fav:`, `src:` | na stałe |

## Pułapki

- **Cloudflare:** nie omijamy go. W trakcie weryfikacji nie wolno wstrzykiwać skryptów ani chować strony, bo zaczyna od nowa i wpada w pętlę (`guarded`, `waitNote()`). Nie wysyłaj ciasteczek strony spoza WebView. Podłączony debugger też może przeszkadzać.
- **Okno mowy Google** (`ACTION_RECOGNIZE_SPEECH`) na tym boxie się zawiesza i nie oddaje tekstu. Dlatego jest własne.
- **onPageFinished** na stronach hostingów czeka na reklamy, więc `track()` wstrzykuje skrypt wcześniej.
- **Pamięć:** ukryty WebView katalogu (`web`) znika przy starcie filmu i po minucie spokoju (`idle`), więc bywa `null`. Przed użyciem wołaj `catalogue()`. Na starcie powstaje dopiero po pierwszej klatce.
- **`onRenderProcessGone`** musi zwracać `true` w każdym WebView. Bez tego brak pamięci w procesie strony zamyka całą aplikację.
- **Podczas filmu** siatka (`home`) jest `INVISIBLE`, inaczej rysuje się pod każdą klatką. Pozycja zapisuje się co 10 s oraz przy wyjściu, bo każdy zapis przepisuje cały plik `catalog`.
- Nie wyciągamy adresów wideo; film gra w odtwarzaczu hostingu.
- **Dźwięk na dekoderze Innopia DTC9740** (Android 14, Amlogic, HDMI): użytkownik zgłosił pisk. Strona Doodstream otwierała obok filmu kanały AAudio MMAP; `CALM_AUDIO` w `Main.java` kieruje je na zwykłą drogę. Sprawdzenie: `dumpsys media.audio_flinger`, wątek `AudioMmapOut` ma mieć `Standby: yes`. Po poprawce kanałów MMAP nie ma, ale **pisk został**, także na Streamtape, więc przyczyna jest inna i nieznana. Następny krok: porównać z YouTube na tym samym dekoderze.

## Testowanie na boxie

- Najpierw sprawdź, czy nikt nie ogląda: `adb shell dumpsys window | grep mFocusedApp`. Nie przerywaj cudzego seansu.
- Przed każdym klawiszem upewnij się, że na wierzchu jest `pl.ogladajka`. Zbyt wiele Wstecz wychodzi do innych aplikacji.
- Podgląd strony (CDP) działa tylko w wersji z `WebView.setWebContentsDebuggingEnabled(true)`. Użytkownikowi zawsze zostaw zwykłą wersję.
- Po testach przywróć głośność i powiedz, czego nie sprawdzono.
