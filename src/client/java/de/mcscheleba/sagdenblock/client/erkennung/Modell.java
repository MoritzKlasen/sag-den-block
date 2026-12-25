package de.mcscheleba.sagdenblock.client.erkennung;

import com.sun.jna.Pointer;
import com.sun.jna.ptr.FloatByReference;

import java.nio.file.Path;

/** Ein geladenes Whisper-Modell auf CPU oder GPU. Nicht threadsicher: nur vom Erkennungs-Thread benutzen. */
public final class Modell implements AutoCloseable {
    public record Ergebnis(String text, String sprache, float keineSprache, long millis) {}

    private final WhisperNativ.Sdb sdb;
    private Pointer ctx;
    public final boolean gpu;
    public final int gpuIndex;
    public final Path datei;
    private final byte[] out = new byte[8192];
    private final byte[] lang = new byte[8];

    public Modell(WhisperNativ.Sdb sdb, Path datei, boolean gpu, int gpuIndex) {
        this.sdb = sdb;
        this.datei = datei;
        this.gpu = gpu;
        this.gpuIndex = gpuIndex;
        this.ctx = sdb.sdb_init(datei.toAbsolutePath().toString(), gpu ? 1 : 0, gpuIndex, 1);
        if (ctx == null) throw new IllegalStateException("Modell konnte nicht geladen werden: " + datei.getFileName());
    }

    /** Große Modelle (large, turbo) neigen mit kurzem Audio-Fenster zu Wiederholungsschleifen (Messung 25.12.). */
    public boolean grosses() {
        String n = datei.getFileName().toString();
        return n.contains("large") || n.contains("turbo");
    }

    /** Wie erkennen(…, audioCtx), mit vollem Fenster. */
    public Ergebnis erkennen(float[] pcm, int n, String sprache, String hinweis, int threads) {
        return erkennen(pcm, n, sprache, hinweis, threads, 0);
    }

    /**
     * pcm: 16 kHz mono, -1..1. sprache: "de", "en" oder "auto". hinweis darf null sein. audioCtx: Audio-Fenster in
     * 20-ms-Schritten (0 = volle 30 s); kürzer ist auf der CPU drei- bis fünfmal schneller.
     */
    public Ergebnis erkennen(float[] pcm, int n, String sprache, String hinweis, int threads, int audioCtx) {
        if (ctx == null) throw new IllegalStateException("Modell ist geschlossen");
        FloatByReference ns = new FloatByReference();
        long t = System.nanoTime();
        int r = sdb.sdb_transcribe(ctx, pcm, n, sprache, hinweis, threads, audioCtx, out, out.length, lang, ns);
        long ms = (System.nanoTime() - t) / 1_000_000;
        if (r < 0) throw new IllegalStateException("Erkennung fehlgeschlagen (" + r + ")");
        return new Ergebnis(WhisperNativ.text(out).trim(), WhisperNativ.text(lang), ns.getValue(), ms);
    }

    @Override
    public void close() {
        if (ctx != null) {
            sdb.sdb_free(ctx);
            ctx = null;
        }
    }
}
