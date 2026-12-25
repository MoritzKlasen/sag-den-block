package de.mcscheleba.sagdenblock.client.erkennung;

import de.mcscheleba.sagdenblock.client.abgleich.Abgleich;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prüft die nativen Bibliotheken über JNA mit einem echten Modell, ohne Minecraft. Läuft nur mit
 * SDB_MODELL=/pfad/zu/ggml-….bin (optional SDB_WAVS=Ordner mit Testsätzen).
 */
@EnabledIfEnvironmentVariable(named = "SDB_MODELL", matches = ".+")
class NativTest {
    @Test
    void ladenUndErkennen() throws Exception {
        Path tmp = Files.createTempDirectory("sdb-nativ");
        WhisperNativ.Sdb sdb = WhisperNativ.laden(tmp);
        List<WhisperNativ.Geraet> geraete = WhisperNativ.geraete();
        System.out.println("Geräte: " + geraete);
        assertFalse(geraete.isEmpty());
        try (Modell m = new Modell(sdb, Path.of(System.getenv("SDB_MODELL")), false, 0)) {
            float[] probe = lesen(new File(getClass().getResource("/assets/sagdenblock/probe.wav").toURI()));
            Modell.Ergebnis r = m.erkennen(probe, probe.length, "en", null, 4);
            System.out.println("Probe (" + r.millis() + " ms): " + r.text());
            assertTrue(r.text().toLowerCase().contains("country"));

            String wavs = System.getenv("SDB_WAVS");
            if (wavs != null) {
                Abgleich de = new Abgleich(List.of(new Abgleich.Eintrag("dirt", "Erde"), new Abgleich.Eintrag("andesite", "Andesit"),
                    new Abgleich.Eintrag("water", "Wasser"), new Abgleich.Eintrag("bedrock", "Grundgestein")), "de", Abgleich.Modus.GANZER_NAME);
                Abgleich en = new Abgleich(List.of(new Abgleich.Eintrag("dirt", "Dirt"), new Abgleich.Eintrag("andesite", "Andesite"),
                    new Abgleich.Eintrag("water", "Water"), new Abgleich.Eintrag("glowstone", "Glowstone")), "en", Abgleich.Modus.GANZER_NAME);
                File[] dateien = new File(wavs).listFiles((d, n) -> n.endsWith(".wav"));
                java.util.Arrays.sort(dateien);
                for (File f : dateien) {
                    boolean istDe = f.getName().startsWith("de");
                    String hinweis = istDe ? "Minecraft: Andesit, Diorit, Tiefenschiefer, Grundgestein." : "Minecraft: andesite, diorite, deepslate, netherrack, glowstone.";
                    float[] pcm = lesen(f);
                    float[] mind = pcm.length < 17600 ? java.util.Arrays.copyOf(pcm, 17600) : pcm;
                    Modell.Ergebnis e = m.erkennen(mind, mind.length, istDe ? "de" : "en", hinweis, 4);
                    System.out.println(f.getName() + " (" + e.millis() + " ms): " + e.text() + " -> " + (istDe ? de : en).finden(e.text()));
                }
            }
        }
    }

    private static float[] lesen(File f) throws Exception {
        try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
            byte[] b = in.readAllBytes();
            float[] p = new float[b.length / 2];
            for (int i = 0; i < p.length; i++) p[i] = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8)) / 32768f;
            return p;
        }
    }
}
