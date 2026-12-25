package de.mcscheleba.sagdenblock.client.erkennung;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aufnahme mit 16 kHz, mono, 16 bit. „Port …“-Einträge (nur Mischpulte, keine Aufnahme) erscheinen nicht in der Liste.
 */
public final class Mikrofon implements AutoCloseable {
    public static final int RATE = 16000;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private final TargetDataLine line;
    public final String name;

    private Mikrofon(TargetDataLine line, String name) {
        this.line = line;
        this.name = name;
    }

    /** Namen aller Geräte, die mit 16 kHz mono aufnehmen können. */
    public static List<String> geraete() {
        List<String> namen = new ArrayList<>();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            if (mi.getName().startsWith("Port ")) continue;
            try {
                if (AudioSystem.getMixer(mi).isLineSupported(info)) namen.add(mi.getName());
            } catch (Exception ignored) {
                // Gerät verweigert die Abfrage: nicht anbieten
            }
        }
        return namen;
    }

    /** Öffnet das Gerät, dessen Name wunsch enthält (Groß-/Kleinschreibung egal); leer oder nicht gefunden: Standard. */
    public static Mikrofon oeffnen(String wunsch) throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        if (wunsch != null && !wunsch.isBlank()) {
            String w = wunsch.toLowerCase(Locale.ROOT);
            for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
                if (mi.getName().startsWith("Port ") || !mi.getName().toLowerCase(Locale.ROOT).contains(w)) continue;
                Mixer m = AudioSystem.getMixer(mi);
                if (!m.isLineSupported(info)) continue;
                TargetDataLine l = (TargetDataLine) m.getLine(info);
                l.open(FORMAT, RATE / 5 * 2); // 200 ms Puffer
                l.start();
                return new Mikrofon(l, mi.getName());
            }
        }
        TargetDataLine l = (TargetDataLine) AudioSystem.getLine(info);
        l.open(FORMAT, RATE / 5 * 2);
        l.start();
        return new Mikrofon(l, "Standard");
    }

    /** Liest genau n Abtastwerte (blockiert), skaliert auf -1..1. Gibt false zurück, wenn die Leitung zu ist. */
    public boolean lesen(float[] ziel, int n) {
        byte[] b = new byte[n * 2];
        int gelesen = 0;
        while (gelesen < b.length) {
            int r = line.read(b, gelesen, b.length - gelesen);
            if (r <= 0) return false;
            gelesen += r;
        }
        for (int i = 0; i < n; i++) ziel[i] = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8)) / 32768f;
        return true;
    }

    @Override
    public void close() {
        line.stop();
        line.close();
    }
}
