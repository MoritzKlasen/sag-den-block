# Don't Say the Block

*Deutsch weiter unten.*

A Fabric mod for Minecraft 1.21.11. **Say a block's name and every block of that type disappears** — in the chunk of
every player on the server. Talk normally: if “dirt” slips out mid-sentence, the dirt is gone. German and English
names both work, also mixed.

- **Local speech recognition** with [whisper.cpp](https://github.com/ggml-org/whisper.cpp). Nothing but the block ID
  ever leaves your computer — no audio, no text.
- **GPU or CPU, your choice:** Vulkan (AMD, Intel, Nvidia, integrated graphics) on Windows and Linux, Metal on macOS
  (Apple Silicon), or the CPU. *Automatic* measures both once and picks the faster one.
- **Fast:** about 0.1 s per phrase on a mid-range GPU, about 0.4 s on a desktop CPU with the `small` model.
- **Forgiving matching:** plurals and German inflections, typos and sound-alikes (“Kressblock” → grass block,
  “o'clock” → oak log), “coal”/“Kohle” for coal ore, “… block” suffixes ignored. Adjustable: strict / normal / loose.
- **Server control:** blocks that can never be deleted, a per-player rate limit, all players or speaker only,
  `/sagdenblock status|on|off|reload|scope all|speaker` for operators.

## Requirements

- Minecraft 1.21.11, Fabric Loader ≥ 0.18.4, Fabric API. Mod Menu is optional (settings button).
- **Install on the server and on every client.** Single-player works out of the box.
- Supported clients: Windows x64, Linux x64, macOS on Apple Silicon. A microphone.
- A Whisper model (downloaded in game, verified by SHA-256): `large-v3-turbo-q5_0` (574 MB) with a GPU, `small`
  (488 MB) without.

## First start

1. Press **K** (or Mods → Don't Say the Block → Configure).
2. **Download model …** → pick one, it is selected automatically afterwards.
3. *Compute on:* Automatic · *Microphone:* pick yours · *Language:* German + English.
4. **Done.** The top left shows the status, the level meter, what was heard and what was deleted.

Keys: **K** settings, **M** mute, **V** push to talk (when enabled). Rebind under Options → Controls.

## Privacy

The microphone is processed only while Minecraft is running and you are not muted. Recognition happens on your
device. The server only receives “delete block X”. Recognized text is written to the local log only if you enable
*Log everything heard*. Models are downloaded from Hugging Face (`ggerganov/whisper.cpp`) on request.

## Server settings

`config/sagdenblock-server.json` (created on first start):

| Key | Default | Meaning |
|---|---|---|
| `aktiv` | `true` | accept delete requests at all |
| `wirkung` | `ALLE_SPIELER` | `ALLE_SPIELER` = every player's chunk, `SPRECHER` = speaker's chunk only |
| `anfragenProFenster` / `fensterSekunden` | 8 / 10 | rate limit per player |
| `gesperrt` | bedrock, reinforced deepslate, end portal frame, end portal | blocks that are never deleted |
| `wasserAuchGeflutet` | `true` | “water” also drains waterlogged blocks and bubble columns |
| `protokoll` / `imChatMelden` | `true` / `false` | log every deletion / announce it in chat |

## Building

See [ENTWICKLUNG.md](ENTWICKLUNG.md) (German). Short version: natives are built by GitHub Actions for all platforms
(`.github/workflows/bauen.yml`), the mod with `./gradlew build`.

## Credits

Idea inspired by “DO NOT SAY THE NAME OF THIS BLOCK!” by FNN (CC0). Speech recognition: whisper.cpp (MIT) and OpenAI
Whisper models (MIT). `probe.wav` is the J. F. Kennedy sample from whisper.cpp (public domain).

---

## Deutsch

Fabric-Mod für Minecraft 1.21.11: **Sag den Namen eines Blocks, und alle Blöcke dieser Art verschwinden** – im Chunk
jedes Spielers. Ganz normal reden reicht. Die Erkennung läuft lokal mit Whisper, auf GPU (Vulkan/Metal) oder CPU,
Deutsch und Englisch. Muss auf Server und allen Clients installiert sein. Einrichtung: Taste **K** → Modell
herunterladen → Fertig. Zum Server geht nur die Block-ID, nie Sprache oder Text. Details zu Aufbau und Bau in
[ENTWICKLUNG.md](ENTWICKLUNG.md).
