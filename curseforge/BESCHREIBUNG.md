# Don't Say the Block

**Summary (CurseForge, max. 50 characters):** Say a block's name – and it's gone. For everyone.

---

Talk to your friends like you always do. But if a block's name slips out – *“look, dirt over there”* – every block of
that type disappears in **every player's chunk**. Say *“stone”* while your friend is mining and watch them fall.

A party mod for playing with friends, in **English and German** (also mixed).

## Features

- **Local speech recognition** with whisper.cpp. Your voice never leaves your PC; the server only receives *“delete
  block X”*.
- **GPU or CPU:** Vulkan on Windows and Linux (Nvidia, AMD, Intel, integrated graphics), Metal on macOS (Apple
  Silicon), or the CPU. *Automatic* measures both and picks the faster one.
- **Fast:** about 0.1 s per phrase on a GPU, about 0.4 s on a desktop CPU.
- **Understands normal speech:** plurals, typos and sound-alikes, ore short forms (*“coal”* = coal ore,
  *“iron”*, *“gold”*, *“diamond”* …), *“… block”* suffix ignored. Strictness adjustable.
- **For servers:** protected blocks (bedrock, reinforced deepslate, end portal by default), rate limit per player,
  all players or speaker only, `/sagdenblock status | on | off | reload | scope all | speaker` for operators.
- In-game model download (checksum verified), model selection and deletion, overlay with what was heard and deleted,
  mute key and push-to-talk.

## Requirements

- Minecraft **1.21.11**, **Fabric Loader** and **Fabric API**. Mod Menu recommended (settings button).
- **Required on both client and server.** Works in single-player too.
- Windows x64, Linux x64 or macOS on Apple Silicon, and a microphone.

## Getting started

1. Join a world, press **K**.
2. **Download model …** – `large-v3-turbo-q5_0` (574 MB) if you have a graphics card, `small` (488 MB) otherwise.
3. Compute on *Automatic*, pick your microphone, language *German + English* (or English only).
4. **Done** – the top left says *Listening*. Now just talk.

Keys: **K** settings · **M** mute · **V** push-to-talk (if enabled).

## About native code and downloads

This mod contains native libraries (whisper.cpp / ggml, MIT) for Windows, Linux and macOS, built from source in public
GitHub Actions: https://github.com/MoritzKlasen/dont-say-the-block. Speech models are **not** included; on request the mod
downloads them from Hugging Face (`ggerganov/whisper.cpp`) and verifies their SHA-256 checksum. No other network access.

## Privacy

Audio is processed only on your device while Minecraft is running and you are not muted (key M). Nothing is uploaded.
Recognized text is written to your local log only if you enable *Log everything heard*.

## Credits

Inspired by *“DO NOT SAY THE NAME OF THIS BLOCK!”* by FNN. Speech recognition by whisper.cpp (MIT) with OpenAI Whisper
models (MIT).

---

### CurseForge-Angaben (für Moritz, nicht in die Beschreibung)

- Projekttyp: Mod · Spielversion 1.21.11 · Loader: Fabric · Umgebung: Client **und** Server
- Kategorien: Miscellaneous (dazu passend z. B. Server Utility)
- Abhängigkeiten: Fabric API (Required), Mod Menu (Optional)
- Lizenz: MIT · Quellcode-Link: https://github.com/MoritzKlasen/dont-say-the-block
- Datei: `dont-say-the-block-<Version>.jar` aus dem GitHub-Release, Release-Typ *Beta* für die erste Version
- Icon: `src/main/resources/assets/sagdenblock/icon.png` (128 × 128; CurseForge will mindestens 400 × 400, das Bild
  lässt sich pixelgenau vergrößern)
