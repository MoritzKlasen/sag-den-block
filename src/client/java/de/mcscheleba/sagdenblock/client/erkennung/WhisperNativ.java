package de.mcscheleba.sagdenblock.client.erkennung;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.FloatByReference;
import de.mcscheleba.sagdenblock.SagDenBlock;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Lädt die nativen Bibliotheken (whisper.cpp + sdbwhisper) aus dem Mod-JAR. Sie werden nach
 * &lt;Spielordner&gt;/sagdenblock/natives/&lt;Prüfsumme&gt;/ entpackt (ein Ordner je Fassung, so stört eine alte Fassung
 * nie) und in fester Reihenfolge geladen: ggml-base, ggml, whisper, sdbwhisper. Die Rechen-Backends (CPU-Stufen,
 * Vulkan, Metal) lädt ggml danach selbst aus dem Ordner; fehlt am Rechner Vulkan, bleibt es bei der CPU.
 */
public final class WhisperNativ {
    /** Schnittstelle von natives/sdb_whisper.c. */
    public interface Sdb extends Library {
        void sdb_set_quiet(int quiet);
        int sdb_load_backends(String dir);
        int sdb_device_count();
        int sdb_device_info(int i, byte[] out, int outLen);
        String sdb_system_info();
        Pointer sdb_init(String modelPath, int useGpu, int gpuDevice, int flashAttn);
        void sdb_free(Pointer ctx);
        int sdb_transcribe(Pointer ctx, float[] pcm, int nSamples, String lang, String prompt, int nThreads, int audioCtx,
                           byte[] out, int outLen, byte[] langOut, FloatByReference noSpeechOut);
    }

    public record Geraet(int index, String typ, String name, String beschreibung, long freiMb, long gesamtMb) {
        public boolean istGpu() { return typ.equals("gpu") || typ.equals("igpu"); }
    }

    private static Sdb sdb;
    private static Path ordner;
    private static List<Geraet> geraete = List.of();

    private WhisperNativ() {}

    public static String ziel() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        String a = arch.equals("amd64") || arch.equals("x86_64") ? "x86_64" : arch.equals("aarch64") || arch.equals("arm64") ? "aarch64" : arch;
        String o = os.contains("win") ? "windows" : os.contains("mac") ? "macos" : "linux";
        return o + "-" + a;
    }

    /** Einmal laden; wirft eine Ausnahme mit verständlicher Meldung, wenn es für diese Plattform nichts gibt. */
    public static synchronized Sdb laden(Path spielordner) throws IOException {
        if (sdb != null) return sdb;
        String ziel = ziel();
        List<String> dateien = new ArrayList<>();
        try (InputStream index = WhisperNativ.class.getResourceAsStream("/natives/index.txt")) {
            if (index == null) throw new IOException("Das Mod-JAR enthält keine nativen Bibliotheken");
            for (String zeile : new String(index.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                zeile = zeile.trim();
                if (zeile.startsWith(ziel + "/")) dateien.add(zeile.substring(ziel.length() + 1));
            }
        }
        if (dateien.isEmpty()) throw new IOException("Keine nativen Bibliotheken für " + ziel + " im Mod-JAR");

        // Prüfsumme über alle Dateien als Ordnername
        MessageDigest sha;
        try { sha = MessageDigest.getInstance("SHA-256"); } catch (Exception e) { throw new IOException(e); }
        List<byte[]> inhalte = new ArrayList<>();
        for (String d : dateien) {
            try (InputStream in = WhisperNativ.class.getResourceAsStream("/natives/" + ziel + "/" + d)) {
                if (in == null) throw new IOException("Fehlt im JAR: " + d);
                byte[] b = in.readAllBytes();
                sha.update(d.getBytes(StandardCharsets.UTF_8));
                sha.update(b);
                inhalte.add(b);
            }
        }
        String kennung = HexFormat.of().formatHex(sha.digest()).substring(0, 16);
        ordner = spielordner.resolve("sagdenblock").resolve("natives").resolve(ziel + "-" + kennung);
        Files.createDirectories(ordner);
        for (int i = 0; i < dateien.size(); i++) {
            Path p = ordner.resolve(dateien.get(i));
            if (!Files.exists(p) || Files.size(p) != inhalte.get(i).length) {
                Path tmp = ordner.resolve(dateien.get(i) + ".tmp");
                Files.write(tmp, inhalte.get(i));
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
        }

        for (String basis : new String[] {"ggml-base", "ggml", "whisper"}) {
            Path p = finden(dateien, basis);
            if (p != null) System.load(p.toAbsolutePath().toString());
        }
        Path haupt = finden(dateien, "sdbwhisper");
        if (haupt == null) throw new IOException("sdbwhisper fehlt im Mod-JAR für " + ziel);
        Sdb s = Native.load(haupt.toAbsolutePath().toString(), Sdb.class);
        s.sdb_set_quiet(1);
        int n = s.sdb_load_backends(ordner.toAbsolutePath().toString());
        List<Geraet> liste = new ArrayList<>();
        byte[] buf = new byte[512];
        for (int i = 0; i < n; i++) {
            if (s.sdb_device_info(i, buf, buf.length) != 0) continue;
            String[] t = text(buf).split("\\|", -1);
            if (t.length < 5) continue;
            liste.add(new Geraet(i, t[0], t[1], t[2], parse(t[3]), parse(t[4])));
        }
        geraete = List.copyOf(liste);
        SagDenBlock.LOG.info("Whisper geladen aus {}; Geräte: {}", ordner, geraete);
        sdb = s;
        return s;
    }

    /** Datei zu einem Bibliotheksnamen, unabhängig von Präfix „lib“ und Endung (.dll, .so.1, .dylib …). */
    private static Path finden(List<String> dateien, String basis) {
        for (String d : dateien) {
            String n = d.startsWith("lib") ? d.substring(3) : d;
            int punkt = n.indexOf('.');
            String stamm = punkt < 0 ? n : n.substring(0, punkt);
            if (stamm.equals(basis)) return ordner.resolve(d);
        }
        return null;
    }

    private static long parse(String s) {
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return 0; }
    }

    static String text(byte[] b) {
        int n = 0;
        while (n < b.length && b[n] != 0) n++;
        return new String(b, 0, n, StandardCharsets.UTF_8);
    }

    public static List<Geraet> geraete() { return geraete; }

    /** Nur die GPUs (eigene und eingebaute), in der Reihenfolge, in der whisper.cpp sie zählt (gpu_device). */
    public static List<Geraet> gpus() { return geraete.stream().filter(Geraet::istGpu).toList(); }

    public static boolean geladen() { return sdb != null; }
}
