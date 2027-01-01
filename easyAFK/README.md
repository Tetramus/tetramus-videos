# easyAFK

Mod na **Minecraft 26.3 (Forge 66+)**. Stawia fejkowego gracza, który trzyma twoją farmę AFK przy życiu, kiedy ty robisz coś innego albo jesteś offline.

Gra traktuje go jak zwykłego gracza: ładuje chunki, przy nim spawnują się moby i działają spawnery.

## Instalacja

Wrzuć plik `easyAFK-forge-26.3-1.0.0.jar` do folderu `mods`. Na serwerze mod wystarczy na samym serwerze, gracze nie muszą go mieć (wtedy widzą komunikaty po angielsku).

## Użycie

Stań tam, gdzie ma stać fejkowy gracz, spójrz w odpowiednią stronę i wpisz `/easyafk spawn`.

| Komenda | Co robi |
| --- | --- |
| `/easyafk spawn [nick]` | Stawia fejkowego gracza w twoim miejscu. Bez nicku: `TwójNick_AFK` |
| `/easyafk attack [nick]` | Włącza lub wyłącza atakowanie moba, na którego patrzy |
| `/easyafk remove [nick]` | Usuwa fejkowego gracza |
| `/easyafk list` | Pokazuje twoich fejkowych graczy |

**Prawy klik** na fejkowego gracza otwiera jego ekwipunek. Pierwszy slot to przedmiot w ręce, więc tam włóż miecz.

## Warto wiedzieć

- Zostaje po twoim wyjściu z serwera i wraca po restarcie. W singleplayerze farma działa tylko wtedy, gdy świat jest włączony.
- Nie dostaje obrażeń i nie głoduje, ale moby dalej go atakują. Ginie tylko od `/kill` i w pustce.
- Podnosi itemy i XP, które leżą obok niego, jak każdy gracz.
- Nie blokuje pomijania nocy.
- Ekwipunek usuniętego gracza wraca, gdy ten sam właściciel postawi go znowu pod tym samym nickiem.
- Zajmuje miejsce w limicie graczy serwera (`max-players`).
- Niektóre serwery zabraniają takich botów, więc sprawdź regulamin.

## Konfiguracja

Plik `config/easyafk-common.toml`:

- `maxPerPlayer`: ilu fejkowych graczy może mieć jedna osoba (domyślnie 3)
- `opsOnly`: czy komendy są tylko dla operatorów (domyślnie `false`)

## Budowanie

Potrzebna jest Java 25. Gotowy plik pojawi się w `build/libs`.

```bash
./gradlew build
```
