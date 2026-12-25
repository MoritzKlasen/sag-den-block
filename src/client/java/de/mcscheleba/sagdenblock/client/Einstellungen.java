package de.mcscheleba.sagdenblock.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.mcscheleba.sagdenblock.SagDenBlock;
import de.mcscheleba.sagdenblock.client.abgleich.Abgleich;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Einstellungen des Clients in config/sagdenblock.json. */
public final class Einstellungen {
    public enum Rechenweg { AUTO, GPU, CPU }
    public enum Sprache { SPIEL, DE, EN, BEIDE }

    /** AUTO misst beim ersten Laden eines Modells GPU und CPU und nimmt den schnelleren Weg. */
    public Rechenweg rechenweg = Rechenweg.AUTO;
    /** Index unter den GPUs (eigene und eingebaute), wie in der Geräteliste angezeigt. */
    public int gpu = 0;
    /** CPU-Threads, 0 = automatisch (Hälfte der Kerne, mindestens 2). */
    public int threads = 0;
    /** Dateiname im Modellordner; leer = noch keins gewählt. */
    public String modell = "";
    /** Teil des Gerätenamens, leer = Standardmikrofon. */
    public String mikrofon = "";
    /** BEIDE: deutsche und englische Blocknamen zählen; Whisper hört in der Sprache des Spiels (Denglisch geht). */
    public Sprache sprache = Sprache.BEIDE;
    public Abgleich.Modus modus = Abgleich.Modus.GANZER_NAME;
    /** Wie großzügig unscharf verglichen wird (Verhörer wie „Kressblock“ oder „o'clock“). */
    public Abgleich.Empfindlichkeit empfindlichkeit = Abgleich.Empfindlichkeit.NORMAL;
    /** „Kohle“/„Coal“ reicht für Kohleerz usw. */
    public boolean erzKurzform = true;
    /** Nur aufnehmen, solange die Sprechtaste gedrückt ist. */
    public boolean sprechtaste = false;
    public boolean stumm = false;
    public boolean anzeige = true;
    /** Abstand der Zwischenauswertungen während man spricht, in Millisekunden. */
    public int schrittMs = 800;
    /** Mindestlautstärke (RMS, 0..1), ab der etwas als Sprache gilt. */
    public float schwelle = 0.012f;
    /**
     * Auf der CPU nur so viel Audio rechnen, wie gesprochen wurde (plus knapp 4 s Rand) statt immer 30 s: dreimal
     * schneller bei gleicher Qualität mit small/base. Bei großen Modellen (turbo) und auf der GPU nie (Schleifen).
     */
    public boolean schnellAufCpu = true;
    /** Jeden erkannten Satz ins Log schreiben (nur lokal, zum Testen und Einstellen), nicht nur Treffer. */
    public boolean allesProtokollieren = false;
    /** Zusätzliche Wörter für die Hinweisliste (durch Komma getrennt). */
    public String eigeneHinweise = "";
    /** Ergebnis der automatischen Messung je Modell und GPU: "gpu" oder "cpu". */
    public Map<String, String> messung = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Einstellungen aktuell;

    public static Path datei() {
        return FabricLoader.getInstance().getConfigDir().resolve("sagdenblock.json");
    }

    public static synchronized Einstellungen get() {
        if (aktuell == null) aktuell = laden();
        return aktuell;
    }

    private static Einstellungen laden() {
        Einstellungen e = null;
        try {
            if (Files.exists(datei())) e = GSON.fromJson(Files.readString(datei(), StandardCharsets.UTF_8), Einstellungen.class);
        } catch (Exception ex) {
            SagDenBlock.LOG.error("{} nicht lesbar, nehme Standardwerte: {}", datei(), ex.toString());
        }
        if (e == null) e = new Einstellungen();
        if (e.messung == null) e.messung = new HashMap<>();
        if (e.rechenweg == null) e.rechenweg = Rechenweg.AUTO;
        if (e.sprache == null) e.sprache = Sprache.SPIEL;
        if (e.modus == null) e.modus = Abgleich.Modus.GANZER_NAME;
        if (e.empfindlichkeit == null) e.empfindlichkeit = Abgleich.Empfindlichkeit.NORMAL;
        if (e.modell == null) e.modell = "";
        if (e.mikrofon == null) e.mikrofon = "";
        if (e.eigeneHinweise == null) e.eigeneHinweise = "";
        e.schrittMs = Math.max(300, Math.min(3000, e.schrittMs));
        e.schwelle = Math.max(0.001f, Math.min(0.2f, e.schwelle));
        return e;
    }

    public synchronized void speichern() {
        try {
            Files.writeString(datei(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            SagDenBlock.LOG.error("{} nicht schreibbar: {}", datei(), ex.toString());
        }
    }

    public int threadsWirklich() {
        return threads > 0 ? threads : Math.max(2, Runtime.getRuntime().availableProcessors() / 2);
    }
}
