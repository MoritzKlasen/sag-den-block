package de.mcscheleba.sagdenblock.client.ui;

import de.mcscheleba.sagdenblock.client.Einstellungen;
import de.mcscheleba.sagdenblock.client.SagDenBlockClient;
import de.mcscheleba.sagdenblock.client.erkennung.Erkenner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;


/** Kleine Anzeige oben links: Zustand, Pegel, zuletzt erkannter Text und gelöschte Blöcke (verblasst nach 6 s). */
public final class Anzeige {
    private static final long SICHTBAR_MS = 6000;

    private Anzeige() {}

    public static void zeichnen(GuiGraphics g, DeltaTracker delta) {
        Einstellungen e = Einstellungen.get();
        Erkenner erk = SagDenBlockClient.erkenner();
        Minecraft mc = Minecraft.getInstance();
        if (!e.anzeige || erk == null || mc.options.hideGui) return;
        Font font = mc.font;
        int x = 4, y = 4;

        Component status = switch (erk.zustand()) {
            case BEREIT -> e.stumm ? Component.translatable("sagdenblock.anzeige.stumm")
                : e.sprechtaste && !erk.sprichtGerade() ? Component.translatable("sagdenblock.anzeige.taste")
                : erk.sprichtGerade() ? Component.translatable("sagdenblock.anzeige.hoert") : Component.translatable("sagdenblock.anzeige.bereit");
            case KEIN_MODELL, FEHLER, LAEDT, MISST -> Component.literal(erk.zustandText());
            case AUS -> Component.translatable("sagdenblock.anzeige.aus");
        };
        int farbe = switch (erk.zustand()) {
            case BEREIT -> e.stumm ? 0xFFAAAAAA : 0xFF55FF55;
            case FEHLER, KEIN_MODELL -> 0xFFFF5555;
            default -> 0xFFFFFF55;
        };
        if (!SagDenBlockClient.serverHatMod()) {
            status = Component.translatable("sagdenblock.anzeige.serverOhneMod");
            farbe = 0xFFFF9955;
        }
        // Pegel als kleiner Balken
        int breite = Math.min(40, (int) (erk.pegel() * 400));
        g.fill(x, y + 2, x + 40, y + 6, 0x80000000);
        g.fill(x, y + 2, x + breite, y + 6, erk.sprichtGerade() ? 0xFF55FF55 : 0xFF888888);
        g.drawString(font, status, x + 44, y, farbe, true);
        y += 11;

        Erkenner.Meldung m = erk.letzte();
        if (m != null && System.currentTimeMillis() - m.zeit() < SICHTBAR_MS) {
            String text = "„" + Anzeigetext.kuerzen(m.text()) + "“ (" + m.millis() + " ms)";
            for (String zeile : Anzeigetext.zeilen(text, 260, 2, font::width)) {
                g.drawString(font, Component.literal(zeile), x, y, 0xFFDDDDDD, true);
                y += 10;
            }
            for (String id : m.bloecke()) {
                var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
                g.drawString(font, Component.translatable("sagdenblock.anzeige.geloescht", block.getName()), x, y, 0xFFFF7777, true);
                y += 10;
            }
        }
    }
}
