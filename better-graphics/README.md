# Better Graphics

Kliencki mod do Minecraft Java 26.3 (Forge 66+). Kod własny, inspirowany pomysłami znanych modów vanilla+.

- **Płynny sen**: niebo przewija się do rana zamiast przeskakiwać
- **Atmosfera biomów**: własna mgła, niebo, chmury i gwiazdy dla każdego biomu, z edytorem na żywo
- **Warstwy chmur**: do 4 pięter chmur z miękkimi brzegami, każde płynie własnym tempem
- **Kolorowe światło**: barwa bloków, trzymanych przedmiotów i świecących mobów; światło bloków nie przechodzi przez ściany, a witraże je barwią
- **Promienie słońca**: smugi światła zasłaniane przez drzewa i góry, w nocy delikatne od księżyca
- **Filmowe interakcje**: kamera podjeżdża do bloku, a ty używasz go rękami swojej postaci, bez szarego menu
  - crafting, stół do zaklinania (kręgi run, promień i iskry), kowadło (kowalski młot 3D: zamach zza ramienia, błysk, iskry i fala uderzenia), przecinarka i piecyki
  - przycisk „Zwykłe menu" przywraca okno z gry, na przykład dla księgi receptur
  - nowe dźwięki pieca i zaklinania (można je wyłączyć na stronie „Filmowe interakcje")
- **Plecak**: ekwipunek i skrzynie jako plecak 3D przed graczem (w trybie kreatywnym zostaje zwykły ekwipunek)
- **Tryb zdjęć**: izometryczny widok świata z zapisem zrzutu
- **Smugi**: za elytrą, strzałami, kulkami XP i allayami
- **Blask zaklęć**: świecąca krawędź z miękką poświatą, iskry i ślad cięcia; 5 stylów (Wiśnia, Słońce, Mróz, Magia, Tęcza)
- **Wybuchy**: pikselowa kula ognia, fala uderzeniowa, dym i odłamki zniszczonych bloków (pod wodą zostaje zwykły wybuch)
- **Menu**: jeden panel ze wszystkimi ustawieniami i podglądem na żywo, próbnik kolorów dla biomów

Działa też na serwerach bez moda, bo wysyła te same kliknięcia co zwykłe menu.

Klawisze: `B` ustawienia, `H` tryb zdjęć. Ustawienia: `config/bettergraphics.json`.

Obrazki plecaka i run rysuje `python3 tools/textures.py`, a dźwięki pieca tworzy `python3 tools/sounds.py`. Dźwięki zaklinania pochodzą z OpenGameArt.org (CC0, autorzy w `assets/bettergraphics/sounds/credits.txt`).

Budowanie (JDK 25): `./gradlew build`, wynik w `build/libs`.
