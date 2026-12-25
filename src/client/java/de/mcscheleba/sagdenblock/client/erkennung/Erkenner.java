package de.mcscheleba.sagdenblock.client.erkennung;

import de.mcscheleba.sagdenblock.SagDenBlock;
import de.mcscheleba.sagdenblock.client.Einstellungen;
import de.mcscheleba.sagdenblock.client.abgleich.Abgleich;
import de.mcscheleba.sagdenblock.client.abgleich.Blocknamen;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Hört fortlaufend zu und meldet Blöcke, deren Name gesagt wurde.
 *
 * Ablauf: Ein Lese-Thread nimmt das Mikrofon in 20-ms-Stücken in einen Ringpuffer auf und erkennt an der Lautstärke,
 * wann jemand spricht (oder, mit Sprechtaste, solange die Taste gedrückt ist). Solange gesprochen wird, wertet der
 * Erkennungs-Thread alle {@code schrittMs} das bisher Gesagte aus (höchstens die letzten 10 s), am Ende der Äußerung
 * noch einmal das Ganze. So löst ein Blockwort mitten im Satz schon nach etwa einem Schritt aus. Je Äußerung wird
 * gezählt, an wie vielen Stellen ein Block genannt wurde: Jede weitere Nennung löst erneut aus, die wiederholte
 * Auswertung derselben Stelle nicht.
 */
public final class Erkenner {
    public enum Zustand { AUS, LAEDT, MISST, BEREIT, KEIN_MODELL, FEHLER }

    private static final int RATE = Mikrofon.RATE;
    private static final int FRAME = RATE / 50;              // 20 ms
    private static final int PUFFER = RATE * 32;             // 32 s Ringpuffer
    private static final int FENSTER_MAX = RATE * 10;        // höchstens 10 s je Auswertung
    private static final int AEUSSERUNG_MAX = RATE * 10;     // längere werden geteilt (so passt jede ganz ins Fenster)
    private static final int START_FRAMES = 3;               // 60 ms laut = Beginn
    private static final int ENDE_FRAMES = 30;               // 600 ms leise = Ende
    private static final int VORLAUF = RATE / 4;             // 250 ms vor dem Beginn mitnehmen
    private static final int MIN_LAENGE = RATE * 11 / 10;    // whisper.cpp braucht mindestens 1 s

    // Bekannte Einbildungen von Whisper bei Stille oder Rauschen
    private static final List<String> EINBILDUNG = List.of("untertitel", "vielen dank fürs zuschauen", "thanks for watching",
        "thank you for watching", "amara.org", "copyright", "swr ", "zdf", "bis zum nächsten mal", "grazie per la visione",
        "merci d'avoir regardé", "obrigado por assistir", "gracias por ver", "köszönöm", "dziękuję za obejrzenie",
        "продолжение следует", "субтитры");

    public record Meldung(String text, List<String> bloecke, long zeit, long millis) {}

    private final Path spielordner;
    private final Consumer<String> sender;
    private volatile Blocknamen.Stand stand;
    private volatile boolean laufen;
    private volatile boolean neuLaden = true;
    private volatile boolean tasteGedrueckt;
    private Thread erkennungThread;

    // Für die Anzeige
    private volatile Zustand zustand = Zustand.AUS;
    private volatile String zustandText = "";
    private volatile float pegel;
    private volatile boolean sprichtGerade;
    private volatile Meldung letzte;

    // Ringpuffer, vom Lese-Thread geschrieben
    private final float[] ring = new float[PUFFER];
    private volatile long geschrieben;                       // Zahl aller bisher geschriebenen Abtastwerte
    private volatile long aeusserungStart = -1;              // Position des Beginns, -1 = keine
    private volatile long aeusserungEnde = -1;               // Position des Endes, -1 = läuft noch

    public Erkenner(Path spielordner, Consumer<String> sender) {
        this.spielordner = spielordner;
        this.sender = sender;
    }

    public static Path modellordner(Path spielordner) {
        return spielordner.resolve("sagdenblock").resolve("modelle");
    }

    public void setStand(Blocknamen.Stand s) { this.stand = s; }
    public void neuLaden() { this.neuLaden = true; }
    public void setTaste(boolean gedrueckt) { this.tasteGedrueckt = gedrueckt; }
    public Zustand zustand() { return zustand; }
    public String zustandText() { return zustandText; }
    public float pegel() { return pegel; }
    public boolean sprichtGerade() { return sprichtGerade; }
    public Meldung letzte() { return letzte; }

    public synchronized void starten() {
        if (laufen) return;
        laufen = true;
        erkennungThread = new Thread(this::erkennungsSchleife, "Sag den Block – Erkennung");
        erkennungThread.setDaemon(true);
        erkennungThread.start();
    }

    public synchronized void stoppen() {
        laufen = false;
        if (erkennungThread != null) erkennungThread.interrupt();
    }

    private void setzen(Zustand z, String text) {
        zustand = z;
        zustandText = text;
        if (z == Zustand.FEHLER || z == Zustand.KEIN_MODELL) SagDenBlock.LOG.warn("{}", text);
    }

    // ---------------------------------------------------------------- Erkennungs-Thread

    private void erkennungsSchleife() {
        Modell modell = null;
        Mikrofon mikro = null;
        Thread leser = null;
        while (laufen) {
            try {
                if (neuLaden) {
                    neuLaden = false;
                    if (leser != null) { leser.interrupt(); leser = null; }
                    if (mikro != null) { mikro.close(); mikro = null; }
                    if (modell != null) { modell.close(); modell = null; }
                    modell = modellLaden();
                    if (modell == null) { schlafen(500); continue; }
                    mikro = Mikrofon.oeffnen(Einstellungen.get().mikrofon);
                    final Mikrofon m = mikro;
                    leser = new Thread(() -> leseSchleife(m), "Sag den Block – Mikrofon");
                    leser.setDaemon(true);
                    leser.start();
                    setzen(Zustand.BEREIT, (modell.gpu ? "GPU" : "CPU") + ", " + modell.datei.getFileName() + ", Mikrofon: " + mikro.name);
                }
                if (modell == null) { schlafen(500); continue; }
                auswertenWennNoetig(modell);
                schlafen(20);
            } catch (InterruptedException e) {
                break;
            } catch (Throwable t) {
                setzen(Zustand.FEHLER, "Fehler: " + t.getMessage());
                SagDenBlock.LOG.error("Erkennung", t);
                if (modell != null) { modell.close(); modell = null; }
                try { Thread.sleep(3000); } catch (InterruptedException e) { break; }
            }
        }
        if (leser != null) leser.interrupt();
        if (mikro != null) mikro.close();
        if (modell != null) modell.close();
        setzen(Zustand.AUS, "");
    }

    private static void schlafen(long ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    /** Lädt das eingestellte Modell auf GPU oder CPU; bei AUTO wird beim ersten Mal gemessen. */
    private Modell modellLaden() throws Exception {
        Einstellungen e = Einstellungen.get();
        setzen(Zustand.LAEDT, "Lade Whisper …");
        WhisperNativ.Sdb sdb = WhisperNativ.laden(spielordner);
        if (e.modell.isBlank()) {
            setzen(Zustand.KEIN_MODELL, "Kein Modell gewählt: Einstellungen öffnen und ein Modell herunterladen");
            return null;
        }
        Path datei = modellordner(spielordner).resolve(e.modell);
        if (!Files.isRegularFile(datei)) {
            setzen(Zustand.KEIN_MODELL, "Modell fehlt: " + e.modell);
            return null;
        }
        List<WhisperNativ.Geraet> gpus = WhisperNativ.gpus();
        int gpuIndex = Math.max(0, Math.min(e.gpu, Math.max(0, gpus.size() - 1)));
        boolean gpuDa = !gpus.isEmpty();
        float[] probe = probe();

        if (e.rechenweg == Einstellungen.Rechenweg.CPU || !gpuDa) {
            setzen(Zustand.LAEDT, "Lade " + e.modell + " (CPU) …");
            Modell m = new Modell(sdb, datei, false, 0);
            vorwaermen(m, probe, e);
            return m;
        }
        setzen(Zustand.LAEDT, "Lade " + e.modell + " (GPU: " + gpus.get(gpuIndex).beschreibung() + ") …");
        Modell gpu = new Modell(sdb, datei, true, gpuIndex);
        // Aufwärmen: Beim ersten Lauf baut Vulkan seine Programme auf (einige Sekunden)
        setzen(Zustand.MISST, "Bereite GPU vor (beim ersten Mal einige Sekunden) …");
        gpu.erkennen(probe, probe.length, "en", null, e.threadsWirklich());
        if (e.rechenweg == Einstellungen.Rechenweg.GPU) return gpu;

        String schluessel = e.modell + "|" + gpus.get(gpuIndex).beschreibung();
        String bekannt = e.messung.get(schluessel);
        if ("gpu".equals(bekannt)) return gpu;
        if (bekannt == null) {
            setzen(Zustand.MISST, "Messe GPU gegen CPU …");
            long tGpu = gpu.erkennen(probe, probe.length, "en", null, e.threadsWirklich()).millis();
            long tCpu;
            try (Modell cpu = new Modell(sdb, datei, false, 0)) {
                tCpu = cpu.erkennen(probe, probe.length, "en", null, e.threadsWirklich()).millis();
            }
            bekannt = tGpu <= tCpu ? "gpu" : "cpu";
            SagDenBlock.LOG.info("Messung {}: GPU {} ms, CPU {} ms → {}", schluessel, tGpu, tCpu, bekannt);
            e.messung.put(schluessel, bekannt);
            e.speichern();
            if (bekannt.equals("gpu")) return gpu;
        }
        gpu.close();
        setzen(Zustand.LAEDT, "Lade " + e.modell + " (CPU, schneller als die GPU) …");
        Modell cpu = new Modell(sdb, datei, false, 0);
        vorwaermen(cpu, probe, e);
        return cpu;
    }

    /** Erster Lauf auf der CPU ist langsam (Speicher, Caches): einmal mit 2 s Probe vorab, nicht mit der ersten Äußerung. */
    private void vorwaermen(Modell m, float[] probe, Einstellungen e) {
        setzen(Zustand.MISST, "Wärme CPU vor …");
        int n = Math.min(probe.length, RATE * 2);
        float[] kurz = java.util.Arrays.copyOf(probe, Math.max(n, MIN_LAENGE));
        m.erkennen(kurz, kurz.length, "en", null, e.threadsWirklich(), audioCtx(m, kurz.length, e));
    }

    /** Audio-Fenster für eine Auswertung: auf der CPU mit kleinen Modellen nur Sprechdauer + 192 Schritte (3,84 s). */
    static int audioCtx(Modell m, int samples, Einstellungen e) {
        if (m.gpu || !e.schnellAufCpu || m.grosses()) return 0;
        return Math.min(1500, samples / (RATE / 50) + 192);
    }

    private static float[] probe() throws Exception {
        try (InputStream roh = Erkenner.class.getResourceAsStream("/assets/sagdenblock/probe.wav")) {
            if (roh == null) return new float[RATE * 2];
            try (AudioInputStream in = AudioSystem.getAudioInputStream(new BufferedInputStream(roh))) {
                byte[] b = in.readAllBytes();
                int n = Math.min(b.length / 2, RATE * 5);  // 5 s reichen zum Messen
                float[] f = new float[n];
                for (int i = 0; i < n; i++) f[i] = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8)) / 32768f;
                return f;
            }
        }
    }

    // Zustand der laufenden Äußerung (nur Erkennungs-Thread)
    private long bearbeiteteAeusserung = -1;
    private long letzteAuswertung;
    private final java.util.Map<String, Integer> gemeldet = new java.util.HashMap<>();   // Block → schon gemeldete Nennungen

    private void auswertenWennNoetig(Modell modell) {
        long start = aeusserungStart, ende = aeusserungEnde, jetzt = geschrieben;
        if (start < 0) return;
        if (start != bearbeiteteAeusserung) {
            bearbeiteteAeusserung = start;
            gemeldet.clear();
            letzteAuswertung = 0;
        }
        Einstellungen e = Einstellungen.get();
        if (ende >= 0) {
            auswerten(modell, Math.max(start, ende - FENSTER_MAX), ende);
            // Äußerung abgeschlossen; der Lese-Thread setzt start zurück, wenn wir es tun
            synchronized (this) {
                if (aeusserungStart == start) { aeusserungStart = -1; aeusserungEnde = -1; }
            }
            return;
        }
        long t = System.currentTimeMillis();
        if (jetzt - start >= RATE * 6 / 10 && t - letzteAuswertung >= e.schrittMs) {
            letzteAuswertung = t;
            auswerten(modell, Math.max(start, jetzt - FENSTER_MAX), jetzt);
        }
    }

    private void auswerten(Modell modell, long von, long bis) {
        Blocknamen.Stand s = stand;
        if (s == null) return;
        int n = (int) Math.min(bis - von, PUFFER);
        if (n <= 0) return;
        float[] pcm = new float[Math.max(n, MIN_LAENGE)];
        for (int i = 0; i < n; i++) pcm[i] = ring[(int) ((von + i) % PUFFER)];
        Einstellungen e = Einstellungen.get();
        Modell.Ergebnis r = modell.erkennen(pcm, pcm.length, s.whisperSprache(), s.hinweis(), e.threadsWirklich(),
            audioCtx(modell, pcm.length, e));
        String text = Abgleich.wiederholungenKuerzen(r.text());
        boolean verworfen = text.isBlank() || r.keineSprache() > 0.6f || istEinbildung(text);
        if (e.allesProtokollieren) {
            SagDenBlock.LOG.info("Gehört ({} ms, {} s Audio, keine Sprache {}{}): \"{}\"", r.millis(),
                String.format(Locale.ROOT, "%.1f", n / (float) RATE), String.format(Locale.ROOT, "%.2f", r.keineSprache()),
                verworfen ? ", verworfen" : "", text);
        }
        if (verworfen) return;
        // Kandidaten aller Sprachen zusammen auswählen, damit z. B. der deutsche „Stein“ den englischen „End Stone“ schlägt
        List<Abgleich.Kandidat> kandidaten = new ArrayList<>();
        for (Abgleich a : s.abgleiche()) kandidaten.addAll(a.kandidaten(text));
        List<String> neu = new ArrayList<>();
        for (Abgleich.Treffer tr : Abgleich.waehlen(text, kandidaten)) {
            int schon = gemeldet.getOrDefault(tr.id(), 0);
            if (tr.anzahl() > schon) {
                gemeldet.put(tr.id(), tr.anzahl());
                neu.add(tr.id());
            }
        }
        for (String id : neu) sender.accept(id);
        letzte = new Meldung(text, neu.isEmpty() && letzte != null && letzte.text().equals(text) ? letzte.bloecke() : neu,
            System.currentTimeMillis(), r.millis());
        // Was gesagt wurde, steht nur mit „Alles ins Log schreiben“ im Log; sonst nur die Blöcke
        if (!neu.isEmpty()) {
            if (e.allesProtokollieren) SagDenBlock.LOG.info("Erkannt ({} ms): \"{}\" → {}", r.millis(), text, neu);
            else SagDenBlock.LOG.info("Erkannt ({} ms) → {}", r.millis(), neu);
        }
    }

    private static boolean istEinbildung(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        for (String e : EINBILDUNG) if (t.contains(e)) return true;
        return false;
    }

    // ---------------------------------------------------------------- Lese-Thread

    private void leseSchleife(Mikrofon m) {
        float[] frame = new float[FRAME];
        int laut = 0, leise = 0;
        boolean spricht = false;
        try {
            while (laufen && !Thread.currentThread().isInterrupted()) {
                if (!m.lesen(frame, FRAME)) break;
                long pos = geschrieben;
                double summe = 0;
                for (int i = 0; i < FRAME; i++) {
                    ring[(int) ((pos + i) % PUFFER)] = frame[i];
                    summe += frame[i] * frame[i];
                }
                geschrieben = pos + FRAME;
                float rms = (float) Math.sqrt(summe / FRAME);
                pegel = rms;
                Einstellungen e = Einstellungen.get();
                boolean an;
                if (e.stumm) {
                    an = false;
                } else if (e.sprechtaste) {
                    an = tasteGedrueckt;
                } else {
                    if (rms >= e.schwelle) { laut++; leise = 0; } else { leise++; laut = 0; }
                    an = spricht ? leise < ENDE_FRAMES : laut >= START_FRAMES;
                }
                synchronized (this) {
                    if (an && !spricht) {
                        if (aeusserungStart < 0) {           // neue Äußerung (die vorige ist ausgewertet)
                            aeusserungStart = Math.max(0, geschrieben - FRAME * (long) START_FRAMES - VORLAUF);
                            aeusserungEnde = -1;
                            spricht = true;
                        }
                    } else if (!an && spricht) {
                        aeusserungEnde = geschrieben;
                        spricht = false;
                    } else if (spricht && geschrieben - aeusserungStart >= AEUSSERUNG_MAX) {
                        aeusserungEnde = geschrieben;        // zu lang: abschließen, gleich danach neue beginnen
                        spricht = false;
                    }
                }
                sprichtGerade = spricht;
            }
        } catch (Exception ex) {
            setzen(Zustand.FEHLER, "Mikrofon: " + ex.getMessage());
        }
    }
}
