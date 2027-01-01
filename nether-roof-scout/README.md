# Nether Roof Scout

Mod kliencki na **Minecraft 26.3 + Forge 66.1.14** (Java 25). Chodzi twoją postacią po dachu
Netheru, szuka farm i baz, i zaznacza je na mapie.

## Instalacja

Zainstaluj Forge 26.3-66.1.14 i wrzuć `netherroofscout-1.0.0.jar` do folderu `mods`.
Na serwerze nic nie trzeba instalować.

## Sterowanie

| Klawisz | Działanie |
| --- | --- |
| `]` | włącz / wyłącz autopilota (idzie tam, gdzie patrzysz; 8 kierunków) |
| `[` | mapa znalezisk |
| WASD, skok, kucanie, szybki ruch myszą | natychmiast oddaje ci stery |

Na mapie: kółko przybliża, przeciąganie przesuwa, najechanie na punkt pokazuje koordynaty.
Przycisk „Gracz: wyloguj / zawróć” zmienia reakcję na innych graczy.

## Co robi

- **Chodzenie:** omija ściany, dziury, portale, lawę i magmę; wchodzi na stopnie i półpłytki.
  Gdy nie ma przejścia albo utknie, staje i daje znać.
- **Szukanie:** gra generuje na dachu tylko bedrock i grzyby, więc każdy inny blok od y=128
  w górę ktoś postawił. Mod sprawdza każdy wczytany chunk i rozróżnia farmy, magazyny,
  budowle, portale, drogi i dziury w bedrocku. Nie zagląda pod bedrock.
- **Gracze:** działa tylko przy włączonym autopilocie. Gracz w promieniu 3 chunków (liczone
  w poziomie) powoduje wylogowanie albo zawrócenie. Przy zawracaniu idzie dalej prosto,
  jeśli gracz jest z tyłu.

Mapa zapisuje się osobno dla każdego serwera w `.minecraft/netherroofscout/`.

## Ustawienia

`.minecraft/config/netherroofscout-client.toml`: odległość wykrywania, lista ignorowanych
nicków, bieganie, próg liczby bloków, powiadomienia na czacie.

## Ograniczenia

- Klient widzi tylko graczy, których wyśle mu serwer. Jeśli serwer pokazuje graczy z mniejszej
  odległości niż 3 chunki, mod zareaguje dopiero wtedy.
- Autopilot nie je i nie walczy.
- Wiele serwerów zabrania takich modów i może za nie zbanować. Sprawdź regulamin.

## Budowanie

```bash
./gradlew build
```

Plik pojawi się w `build/libs/`.
