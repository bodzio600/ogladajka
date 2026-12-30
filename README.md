# Oglądajka – baza wiedzy w skrócie

Aplikacja na telewizor z Androidem. Pokazuje filmy i seriale z zaluknij.cc w wygodnej siatce i pozwala oglądać je samym pilotem, bez kursora i klikania po stronie. Szczegóły techniczne są w [AGENT.md](AGENT.md).

## Jak to działa

1. Aplikacja otwiera zaluknij.cc w ukrytej przeglądarce i odczytuje listę filmów.
2. Dokłada okładki i oceny z IMDb. Filmweb wchodzi tylko wtedy, gdy IMDb czegoś nie ma.
3. Po wybraniu filmu pokazuje kartę z opisem, obsadą i źródłami.
4. Otwiera stronę wybranego źródła, sama klika ▶ i przekłada przyciski pilota na sterowanie filmem.
5. Gdy źródło nie działa, przechodzi do następnego. Miejsce w filmie zapamiętuje.

## Co jest w środku

- **Menu:** Filmy, Seriale, Nowe odcinki, Zaskocz mnie, Szukaj (też głosem), Ulubione.
- **Filtry** pod menu, takie jak na stronie. Po ponownym uruchomieniu wraca filtr domyślny.
- **Przewijanie listy bez końca:** kolejne strony dokładają się same, a pasek na dole mówi, co się dzieje. Po 15 stronach dalej prowadzi przycisk ›.
- **Pamięć:** listy, oceny i okładki są zapisywane, więc kolejne wejścia są szybsze.
- **Zwiastun** w karcie filmu: najpierw szuka polskiego, potem angielskiego. OK to pauza, lewo i prawo przewijają o 10 s, Wstecz wraca do karty.

## Pilot podczas filmu

| Przycisk | Działanie |
|---|---|
| OK | pauza / start |
| lewo, prawo | przewijanie; szybkie klikanie zwiększa skok (10, 30, 60, 120 s) |
| góra, dół | głośność |
| Wstecz 2 razy | wyjście z filmu |

## Instalacja

Gotowy plik to `Ogladajka.apk`. Na telewizorze włącz debugowanie, potem na Macu:

```bash
adb connect ADRES_TELEWIZORA:5555
adb -s ADRES_TELEWIZORA:5555 install -r Ogladajka.apk
```

Po zmianach w kodzie:

```bash
node test-player.js && node test-list.js && bash test-trailer.sh && bash build.sh
```

**Nie usuwaj `klucz.jks`.** Bez niego nie da się zaktualizować aplikacji, a odinstalowanie kasuje ulubione i zapisane miejsca w filmach.

## Gdy coś nie działa

| Objaw | Co to znaczy |
|---|---|
| Strona prosi o potwierdzenie, że jesteś człowiekiem | To Cloudflare. Trzeba przejść je samemu, aplikacja tego nie omija. |
| Film długo się ładuje | Doodstream potrafi startować prawie minutę. Po 90 s włączy się następne źródło. |
| Film został usunięty | Aplikacja sama przejdzie do następnego źródła. |
| Brak oceny lub okładki | Nie było pewnego dopasowania. Lepiej nic niż dane innego filmu. |

## Stan na 30.12.2026

- **Xiaomi Mi Box (Android 9):** działa, ma najnowszą wersję 1.2 (nowy wygląd i zwiastuny).
- **Innopia DTC9740 (Android 14):** działa, ale dźwięk piszczy. Poprawka nie pomogła i przyczyna nie jest znana. Następny krok: sprawdzić, czy YouTube też piszczy. Jeśli tak, winny jest dekoder, kabel albo telewizor. Jeśli nie, trzeba szukać w aplikacji.
- **Niesprawdzone:** przewijanie na Lulustream, komunikat o braku internetu, limit 90 s i część filtrów na Mi Boxie.
