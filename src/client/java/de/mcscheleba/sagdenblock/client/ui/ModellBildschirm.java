package de.mcscheleba.sagdenblock.client.ui;

import de.mcscheleba.sagdenblock.SagDenBlock;
import de.mcscheleba.sagdenblock.client.Einstellungen;
import de.mcscheleba.sagdenblock.client.SagDenBlockClient;
import de.mcscheleba.sagdenblock.client.erkennung.Erkenner;
import de.mcscheleba.sagdenblock.client.erkennung.ModellKatalog;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

/** Modelle herunterladen (mit Prüfsumme). Nach dem Download wird das Modell gleich ausgewählt. */
public final class ModellBildschirm extends Screen {
    private final Screen zurueck;
    private volatile String meldung = "";
    private volatile Thread laden;

    public ModellBildschirm(Screen zurueck) {
        super(Component.translatable("sagdenblock.modell.titel"));
        this.zurueck = zurueck;
    }

    /** Zum Löschen vorgemerkte Datei und bis wann der zweite Klick gilt (Bestätigung). */
    private String loeschenVorgemerkt;
    private long loeschenBis;

    @Override
    protected void init() {
        Path ordner = Erkenner.modellordner(SagDenBlockClient.spielordner());
        List<String> vorhanden = ModellKatalog.vorhanden(ordner);
        String aktiv = Einstellungen.get().modell;
        int y = 40;
        java.util.Set<String> gezeigt = new java.util.HashSet<>();
        for (ModellKatalog.Eintrag m : ModellKatalog.LISTE) {
            boolean da = vorhanden.contains(m.datei());
            gezeigt.add(m.datei());
            Component text = Component.literal(kurzname(m.datei()) + " (" + m.groesse() + ") – ")
                .append(Component.translatable(m.empfehlung()))
                .append(da ? Component.literal(m.datei().equals(aktiv) ? " ● " : " ✔") : Component.empty());
            addRenderableWidget(Button.builder(text, knopf -> { if (da) auswaehlen(m.datei()); else starten(m, ordner); })
                .bounds(width / 2 - 170, y, 278, 20).build());
            Button weg = addRenderableWidget(Button.builder(loeschenText(m.datei()), knopf -> loeschen(m.datei(), ordner))
                .bounds(width / 2 + 112, y, 58, 20).build());
            weg.active = da;
            y += 24;
        }
        // Weitere Dateien im Modellordner (z. B. von Hand abgelegt): nur Auswählen und Löschen
        for (String datei : vorhanden) {
            if (gezeigt.contains(datei)) continue;
            addRenderableWidget(Button.builder(Component.literal(kurzname(datei) + (datei.equals(aktiv) ? " ● " : " ✔")), knopf -> auswaehlen(datei))
                .bounds(width / 2 - 170, y, 278, 20).build());
            addRenderableWidget(Button.builder(loeschenText(datei), knopf -> loeschen(datei, ordner)).bounds(width / 2 + 112, y, 58, 20).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose()).bounds(width / 2 - 100, y + 12, 200, 20).build());
    }

    private static String kurzname(String datei) {
        return datei.replace("ggml-", "").replace(".bin", "");
    }

    private Component loeschenText(String datei) {
        boolean bestaetigen = datei.equals(loeschenVorgemerkt) && System.currentTimeMillis() < loeschenBis;
        return Component.translatable(bestaetigen ? "sagdenblock.modell.sicher" : "sagdenblock.modell.loeschen");
    }

    private void auswaehlen(String datei) {
        Einstellungen.get().modell = datei;
        Einstellungen.get().speichern();
        meldung = kurzname(datei) + ": " + Component.translatable("sagdenblock.modell.ausgewaehlt").getString();
        rebuildWidgets();
    }

    /** Erster Klick merkt vor, zweiter innerhalb von 4 s löscht. Ist es das aktive Modell, wird ein anderes gewählt. */
    private void loeschen(String datei, Path ordner) {
        long jetzt = System.currentTimeMillis();
        if (!datei.equals(loeschenVorgemerkt) || jetzt > loeschenBis) {
            loeschenVorgemerkt = datei;
            loeschenBis = jetzt + 4000;
            rebuildWidgets();
            return;
        }
        loeschenVorgemerkt = null;
        try {
            java.nio.file.Files.deleteIfExists(ordner.resolve(datei));
            Einstellungen e = Einstellungen.get();
            if (datei.equals(e.modell)) {
                List<String> rest = ModellKatalog.vorhanden(ordner);
                e.modell = rest.isEmpty() ? "" : rest.get(0);
                e.speichern();
                SagDenBlockClient.einstellungenGeaendert();   // gibt das alte Modell frei, lädt das neue
            }
            meldung = kurzname(datei) + ": " + Component.translatable("sagdenblock.modell.geloescht").getString();
        } catch (Exception ex) {
            meldung = kurzname(datei) + ": " + ex.getMessage();
        }
        rebuildWidgets();
    }

    private void starten(ModellKatalog.Eintrag m, Path ordner) {
        if (laden != null && laden.isAlive()) return;
        meldung = "…";
        laden = new Thread(() -> {
            try {
                ModellKatalog.herunterladen(m, ordner, n -> meldung = m.datei() + ": " + (n * 100 / m.bytes()) + " %");
                meldung = m.datei() + ": fertig";
                Einstellungen.get().modell = m.datei();
                Einstellungen.get().speichern();
                minecraft.execute(this::rebuildWidgets);
            } catch (InterruptedException ex) {
                meldung = "abgebrochen";
            } catch (Exception ex) {
                meldung = m.datei() + ": " + ex.getMessage();
                SagDenBlock.LOG.warn("Download {} fehlgeschlagen", m.datei(), ex);
            }
        }, "Sag den Block – Download");
        laden.setDaemon(true);
        laden.start();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable("sagdenblock.modell.hinweis"), width / 2, 24, 0xFFAAAAAA);
        g.drawCenteredString(font, Component.literal(meldung), width / 2, height - 20, 0xFFFFFF55);
    }

    @Override
    public void onClose() {
        if (laden != null && laden.isAlive()) laden.interrupt();
        minecraft.setScreen(new EinstellungsBildschirm(zurueck instanceof EinstellungsBildschirm es ? es.zurueckFuerModell() : zurueck));
    }
}
