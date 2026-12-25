package de.mcscheleba.sagdenblock.client.erkennung;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.function.LongConsumer;

/**
 * Die Modelle, die die Mod zum Herunterladen anbietet, mit fester Größe und SHA-256 (von Hugging Face,
 * ggerganov/whisper.cpp, Stand 25.12.2026). Eine Datei mit anderer Prüfsumme wird verworfen.
 */
public final class ModellKatalog {
    public record Eintrag(String datei, long bytes, String sha256, String empfehlung) {
        public String url() { return "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + datei; }
        public String groesse() { return bytes >= 1_000_000_000 ? String.format("%.1f GB", bytes / 1e9) : (bytes / 1_000_000) + " MB"; }
    }

    public static final List<Eintrag> LISTE = List.of(
        new Eintrag("ggml-large-v3-turbo-q5_0.bin", 574041195L, "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2", "sagdenblock.modell.gpu"),
        new Eintrag("ggml-small.bin", 487601967L, "1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b", "sagdenblock.modell.cpu"),
        new Eintrag("ggml-base.bin", 147951465L, "60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe", "sagdenblock.modell.schwach"),
        new Eintrag("ggml-medium-q5_0.bin", 539212467L, "19fea4b380c3a618ec4723c3eef2eb785ffba0d0538cf43f8f235e7b3b34220f", "sagdenblock.modell.mittel"),
        new Eintrag("ggml-small.en.bin", 487614201L, "c6138d6d58ecc8322097e0f987c32f1be8bb0a18532a3f88f734d1bbf9c41e5d", "sagdenblock.modell.nurEnglisch"),
        new Eintrag("ggml-large-v3-turbo.bin", 1624555275L, "1fc70f774d38eb169993ac391eea357ef47c88757ef72ee5943879b7e8e2bc69", "sagdenblock.modell.gross"));

    private ModellKatalog() {}

    /** Lädt herunter, prüft Größe und SHA-256 und legt die Datei erst danach unter ihrem Namen ab. */
    public static void herunterladen(Eintrag e, Path ordner, LongConsumer fortschritt) throws Exception {
        Files.createDirectories(ordner);
        Path ziel = ordner.resolve(e.datei());
        Path tmp = ordner.resolve(e.datei() + ".teil");
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(e.url())).header("User-Agent", "dont-say-the-block-mod").GET().build();
        HttpResponse<InputStream> res = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode());
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long gesamt = 0;
        try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                out.write(buf, 0, n);
                sha.update(buf, 0, n);
                gesamt += n;
                fortschritt.accept(gesamt);
                if (gesamt > e.bytes()) throw new IOException("Datei größer als erwartet");
            }
        } catch (Exception ex) {
            Files.deleteIfExists(tmp);
            throw ex;
        }
        String ist = HexFormat.of().formatHex(sha.digest());
        if (gesamt != e.bytes() || !ist.equals(e.sha256())) {
            Files.deleteIfExists(tmp);
            throw new IOException("Prüfsumme stimmt nicht, Datei verworfen");
        }
        Files.move(tmp, ziel, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static List<String> vorhanden(Path ordner) {
        try (var s = Files.list(ordner)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("ggml-") && n.endsWith(".bin")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
