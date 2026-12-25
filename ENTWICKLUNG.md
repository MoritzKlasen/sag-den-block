# Don't Say the Block

Fabric-Mod für Minecraft 1.21.11: Wer im Spiel den Namen eines Blocks ausspricht, löscht alle Blöcke dieser Art im
Chunk, in dem er steht. Man redet ganz normal; fällt dabei ein Blockname („da drüben ist Erde“), ist die Erde weg.
Einzeln gesagte Namen gehen genauso. Deutsch, Englisch oder beides.

Die Spracherkennung läuft auf dem eigenen Rechner (whisper.cpp), wahlweise auf der GPU (Vulkan: AMD, Intel, Nvidia,
eingebaute Grafik; am Mac Metal) oder der CPU. Zum Server geht nur die Block-ID, nie Sprache oder Text.

## Aufbau

| Ordner | Inhalt |
|---|---|
| `natives/` | whisper.cpp (Submodul, v1.9.6), `sdb_whisper.c` als schlanke C-Schnittstelle für JNA, CMake, lokaler Linux-Bau |
| `src/main/` | Server und Einzelspieler: Paket `sagdenblock:loeschen`, Löschen im Chunk, Grenze je Spieler, Sperrliste |
| `src/client/` | Natives laden, Mikrofon, Erkennung, Abgleich mit den Blocknamen, Anzeige, Einstellungen, Modell-Download |
| `werkzeuge/` | Abgleich-Prototyp in Python, Testsätze per Sprachausgabe (Piper) |
| `.github/workflows/bauen.yml` | Natives für Windows, Linux, macOS und danach das JAR mit allen |

## Bauen

Auf dem PC ist kein Java installiert, Gradle läuft im Container:

```
natives/build-linux.sh          # Linux-Natives lokal (für Tests), Ergebnis natives/out/linux-x86_64
./gradlew-docker.sh build       # JAR in build/libs/, nimmt alles aus natives/out/ mit
```

Das freigegebene JAR mit allen Plattformen kommt aus GitHub Actions (Artefakt `dont-say-the-block-mod`).

Test der Natives mit echtem Modell (ohne Minecraft): `SDB_MODELL=… ./gradlew test --tests '*NativTest*'`, siehe
`NativTest.java`; ohne Java: `python3 -I natives/test/probe.py natives/out/linux-x86_64 MODELL gpu de WAV…`.

## Erkennung

- Ein Lese-Thread nimmt das Mikrofon in 20-ms-Stücken auf und erkennt an der Lautstärke (oder mit Sprechtaste),
  wann jemand spricht. Während gesprochen wird, wertet die Mod alle 800 ms das Gesagte aus (höchstens 10 s), am Ende
  noch einmal. Jeder Block wird je Äußerung einmal gemeldet.
- Whisper bekommt eine Hinweisliste seltener Blocknamen (`src/client/resources/assets/sagdenblock/hinweise/`).
- Abgleich (`Abgleich.java`): ganzer Blockname als Wortfolge, deutsche/englische Endungen, unscharf ab 6 Buchstaben
  (1 Fehler) bzw. 12 (2 Fehler), anders getrennte Wörter („deep slate“) ohne Füllwort am Rand. Wahlweise „jedes Wort“
  wie die Original-Mod.
- Rechenweg Automatisch misst beim ersten Laden eines Modells GPU gegen CPU und merkt sich das Ergebnis.

## Server

`config/sagdenblock-server.json`: `anfragenProFenster` (8) je `fensterSekunden` (10), `gesperrt` (Liste von
Block-IDs), `protokoll`, `imChatMelden`.

Lizenzen: whisper.cpp MIT; die Modelle lädt jeder Spieler selbst von Hugging Face (ggerganov/whisper.cpp), mit
fester SHA-256-Prüfsumme. `probe.wav` ist die Rede von J. F. Kennedy aus whisper.cpp (gemeinfrei).
