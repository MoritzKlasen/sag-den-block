package de.mcscheleba.sagdenblock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Einstellungen des Servers in config/sagdenblock-server.json. Fehlt die Datei, wird sie mit den Standardwerten
 * angelegt. Gilt auch im Einzelspieler (dort läuft der Server im Spiel).
 */
public final class ServerEinstellungen {
    /** Ausgeschaltet nimmt der Server keine Löschanfragen an (Befehl /sagdenblock an|aus). */
    public boolean aktiv = true;
    /** Höchstens so viele Löschanfragen je Spieler im Zeitfenster; weitere werden verworfen. */
    public int anfragenProFenster = 8;
    /** Länge des Zeitfensters in Sekunden. */
    public int fensterSekunden = 10;
    /** Wo gelöscht wird: ALLE_SPIELER (im Chunk jedes Spielers, jeweils in seiner Dimension) oder nur beim SPRECHER. */
    public Wirkung wirkung = Wirkung.ALLE_SPIELER;
    /**
     * Blöcke, die nie gelöscht werden. Standard: Grundgestein und verstärkter Tiefenschiefer (unzerstörbar),
     * Endportalrahmen und Endportal (sonst kommt niemand mehr ins End).
     */
    public List<String> gesperrt = new ArrayList<>(List.of("minecraft:bedrock", "minecraft:reinforced_deepslate",
        "minecraft:end_portal_frame", "minecraft:end_portal"));
    /** Bei Wasser auch das Wasser in gefluteten Blöcken (Stufen, Zäune …) und Blasensäulen entfernen. */
    public boolean wasserAuchGeflutet = true;

    public enum Wirkung { ALLE_SPIELER, SPRECHER }
    /** Jede Löschung im Server-Log festhalten. */
    public boolean protokoll = true;
    /** Allen im Chat zeigen, wer was gelöscht hat. */
    public boolean imChatMelden = false;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static ServerEinstellungen laden() {
        Path datei = datei();
        ServerEinstellungen e = null;
        if (Files.exists(datei)) {
            try {
                e = GSON.fromJson(Files.readString(datei, StandardCharsets.UTF_8), ServerEinstellungen.class);
            } catch (Exception ex) {
                SagDenBlock.LOG.error("{} nicht lesbar, nehme Standardwerte: {}", datei, ex.toString());
            }
        }
        if (e == null) e = new ServerEinstellungen();
        if (e.gesperrt == null) e.gesperrt = new ArrayList<>();
        if (e.wirkung == null) e.wirkung = Wirkung.ALLE_SPIELER;
        e.anfragenProFenster = Math.max(1, e.anfragenProFenster);
        e.fensterSekunden = Math.max(1, e.fensterSekunden);
        e.speichern();
        return e;
    }

    static Path datei() {
        return FabricLoader.getInstance().getConfigDir().resolve("sagdenblock-server.json");
    }

    public void speichern() {
        try {
            Files.writeString(datei(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            SagDenBlock.LOG.warn("{} nicht schreibbar: {}", datei(), ex.toString());
        }
    }
}
