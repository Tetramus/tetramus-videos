# Farm Scanner

Kliencki mod do Minecrafta **26.3 (Forge 66+)**. Podczas lotu po dachu Netheru zaznacza na mapie
budowle graczy i ocenia, które z nich są działającymi farmami. Używaj go tylko tam, gdzie pozwala na to administracja.

## Instalacja

Wrzuć plik `.jar` do folderu `mods`. Serwer nie potrzebuje moda.

## Użycie

- **J**: mapa z listą farm. Kółko przybliża, lewy przycisk wybiera, prawy kopiuje kordy. Zielona kropka: farma działa.
- HUD pokazuje trzy najbliższe farmy i następny punkt trasy.

| Komenda | Działanie |
|---|---|
| `/farmscan trasa x1 z1 x2 z2` | Trasa pasami pokrywająca cały prostokąt |
| `/farmscan trasa stop` | Usuwa trasę |
| `/farmscan lista` | 10 najlepszych farm na czacie |
| `/farmscan dach false` | Skanuje całą wysokość i wszystkie wymiary (np. farmy pod bedrockiem) |
| `/farmscan hud` | Włącza lub wyłącza HUD |
| `/farmscan wyczysc potwierdzam` | Usuwa wyniki dla bieżącego wymiaru |

Wyniki są w `config/farmscanner/<serwer>/<wymiar>/`, osobno dla każdego serwera.

## Jak działa

Mod czyta tylko chunki i moby, które serwer sam przysłał. Nie steruje postacią i nic nie wysyła.

- Budowla: bloki nad bedrockiem (od Y 128) inne niż grzyby.
- Typ: według frog lightów, żab, magma cube'ów, hoglinów, piglinów i ghastów.
- Działa: redstone, tłoki, hopery lub wagoniki zmieniły stan co najmniej 3 razy. Zmiany tuż obok Ciebie są
  pomijane, bo możesz je powodować sam.

Zasięg zależy od view distance serwera. Moby i graczy serwer wysyła zwykle z mniejszej odległości niż bloki.

## Budowanie

`./gradlew build`, wynik w `build/libs/`. Potrzebne jest JDK 25; jeśli go brakuje, Gradle pobierze je sam.
