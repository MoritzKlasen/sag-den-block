"""Probe der nativen Bibliotheken ohne Java: Geräte auflisten, Modell laden, WAV-Dateien erkennen, Zeit messen.
Aufruf: python3 -I probe.py LIBDIR MODELL cpu|gpu[:n] SPRACHE [PROMPT] WAV...
WAV: 16 kHz, mono, 16 bit."""
import ctypes, sys, time, wave, array, os

libdir, model, backend, lang = sys.argv[1:5]
rest = sys.argv[5:]
prompt = None
if rest and not rest[0].endswith(".wav"):
    prompt, rest = rest[0], rest[1:]
for n in ("libggml-base.so", "libggml.so", "libwhisper.so"):
    ctypes.CDLL(os.path.join(libdir, n), mode=ctypes.RTLD_GLOBAL)
L = ctypes.CDLL(os.path.join(libdir, "libsdbwhisper.so"))
L.sdb_init.restype = ctypes.c_void_p
L.sdb_init.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.c_int, ctypes.c_int]
L.sdb_transcribe.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_float), ctypes.c_int, ctypes.c_char_p, ctypes.c_char_p,
                             ctypes.c_int, ctypes.c_int, ctypes.c_char_p, ctypes.c_int, ctypes.c_char_p, ctypes.POINTER(ctypes.c_float)]
L.sdb_system_info.restype = ctypes.c_char_p
L.sdb_set_quiet(1)
n = L.sdb_load_backends(libdir.encode())
buf = ctypes.create_string_buffer(512)
for i in range(n):
    L.sdb_device_info(i, buf, 512); print("Gerät", i, buf.value.decode())
use_gpu = backend.startswith("gpu"); dev = int(backend.split(":")[1]) if ":" in backend else 0
t = time.time(); ctx = L.sdb_init(model.encode(), int(use_gpu), dev, 1)
if not ctx: sys.exit("Modell nicht geladen")
print(f"Modell geladen in {time.time()-t:.2f} s ({backend})")
out = ctypes.create_string_buffer(4096); lo = ctypes.create_string_buffer(8); ns = ctypes.c_float()
for w in rest:
    with wave.open(w) as f:
        assert f.getframerate() == 16000 and f.getnchannels() == 1 and f.getsampwidth() == 2, w
        a = array.array("h", f.readframes(f.getnframes()))
    pcm = (ctypes.c_float * len(a))(*[x / 32768.0 for x in a])
    t = time.time()
    actx = int(os.environ.get("AUDIO_CTX", "0"))
    if actx < 0: actx = min(1500, int(len(a) / 16000 * 50) - actx)   # negativ: Länge + Rand
    r = L.sdb_transcribe(ctx, pcm, len(a), lang.encode(), prompt.encode() if prompt else None, os.cpu_count() // 2, actx, out, 4096, lo, ctypes.byref(ns))
    dt = time.time() - t
    print(f"{os.path.basename(w)}: {len(a)/16000:.1f} s Audio, {dt:.2f} s Rechenzeit, Sprache {lo.value.decode()}, keine Sprache {ns.value:.2f}: {out.value.decode().strip()}")
