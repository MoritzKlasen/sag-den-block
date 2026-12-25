# Changelog

## 0.3.0 (unreleased)
- Overlay: long or stretched words („Broooo“, „hahaha…“) are shortened and wrapped, at most two lines.
- Models can be selected and deleted in game (Download screen, second click confirms).
- Faster matching (about twice as fast, same results).
- Server command `/sagdenblock status|on|off|reload|scope all|speaker` (operators), setting `aktiv`.
- Privacy: recognized text is only logged with *Log everything heard*.
- Mod Menu name/description translations, contact links, English README.

## 0.2.3
- Repeated mentions of a block within one long phrase trigger again.
- Stricter sound-alike matching, fewer false hits; fixed replacement words (o'clock, taff, dört).

## 0.2.2
- CPU: short audio window (3× faster with `small`), CPU warm-up.

## 0.2.1
- German and English candidates are chosen together; equal hits with the same name all count.

## 0.2.0
- Delete in every player's chunk, protected blocks, waterlogged blocks, ore short forms, matching strictness.

## 0.1.x
- First versions: Whisper on GPU/CPU, matching, settings, model download.
