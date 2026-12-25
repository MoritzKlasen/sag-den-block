import wave, audioop, csv, subprocess, os
for lang, key, text in csv.reader(open("/werkzeug/saetze.tsv"), delimiter="\t"):
    voice = {"de": "de_DE-thorsten-medium", "en": "en_US-lessac-medium"}[lang]
    raw = f"/tmp/{key}.wav"
    subprocess.run(["piper", "-m", f"/stimmen/{voice}.onnx", "-f", raw], input=text.encode(), check=True, capture_output=True)
    with wave.open(raw) as f:
        rate, data = f.getframerate(), f.readframes(f.getnframes())
    data, _ = audioop.ratecv(data, 2, 1, rate, 16000, None)
    pad = b"\x00\x00" * 8000  # 0,5 s Stille davor und danach
    with wave.open(f"/aus/{key}.wav", "wb") as o:
        o.setnchannels(1); o.setsampwidth(2); o.setframerate(16000); o.writeframes(pad + data + pad)
    print(key, text)
