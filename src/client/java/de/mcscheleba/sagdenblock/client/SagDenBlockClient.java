package de.mcscheleba.sagdenblock.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.mcscheleba.sagdenblock.LoeschPaket;
import de.mcscheleba.sagdenblock.SagDenBlock;
import de.mcscheleba.sagdenblock.client.abgleich.Blocknamen;
import de.mcscheleba.sagdenblock.client.erkennung.Erkenner;
import de.mcscheleba.sagdenblock.client.ui.Anzeige;
import de.mcscheleba.sagdenblock.client.ui.EinstellungsBildschirm;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;

/**
 * Client: Erkennung starten, Tasten, Anzeige. Gesendet wird nur, wenn der Server die Mod hat; sonst steht das in der
 * Anzeige. Im Einzelspieler läuft der Server im Spiel und hat die Mod immer.
 */
public final class SagDenBlockClient implements ClientModInitializer {
    private static Erkenner erkenner;
    private static KeyMapping tasteEinstellungen, tasteStumm, tasteSprechen;
    private static String letzteSprache = "";
    private static boolean standVeraltet = true;

    public static Erkenner erkenner() { return erkenner; }

    public static Path spielordner() { return FabricLoader.getInstance().getGameDir(); }

    /** In einer Welt und der Server nimmt das Paket an (oder kein Spiel offen). */
    public static boolean serverHatMod() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getConnection() == null || ClientPlayNetworking.canSend(LoeschPaket.TYPE);
    }

    /** Nach „Fertig“ in den Einstellungen: Blocknamen neu bauen, Modell und Mikrofon neu laden. */
    public static void einstellungenGeaendert() {
        standVeraltet = true;
        if (erkenner != null) erkenner.neuLaden();
    }

    @Override
    public void onInitializeClient() {
        Einstellungen.get();
        KeyMapping.Category kategorie = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(SagDenBlock.MOD_ID, "tasten"));
        tasteEinstellungen = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.sagdenblock.einstellungen", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, kategorie));
        tasteStumm = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.sagdenblock.stumm", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, kategorie));
        tasteSprechen = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.sagdenblock.sprechen", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, kategorie));

        erkenner = new Erkenner(spielordner(), id -> Minecraft.getInstance().execute(() -> senden(id)));
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            standAktualisieren(mc);
            erkenner.starten();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> erkenner.stoppen());
        ClientTickEvents.END_CLIENT_TICK.register(SagDenBlockClient::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(SagDenBlock.MOD_ID, "anzeige"), Anzeige::zeichnen);
    }

    private static void tick(Minecraft mc) {
        while (tasteEinstellungen.consumeClick()) mc.setScreen(new EinstellungsBildschirm(mc.screen));
        while (tasteStumm.consumeClick()) {
            Einstellungen e = Einstellungen.get();
            e.stumm = !e.stumm;
            e.speichern();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable(e.stumm ? "sagdenblock.anzeige.stumm" : "sagdenblock.anzeige.bereit"), true);
            }
        }
        erkenner.setTaste(tasteSprechen.isDown());
        // Sprache des Spiels geändert? Dann Blocknamen neu bauen (Ressourcen sind dann geladen)
        String sprache = mc.getLanguageManager().getSelected();
        if (!sprache.equals(letzteSprache)) standVeraltet = true;
        if (standVeraltet && mc.getOverlay() == null) standAktualisieren(mc);
    }

    private static void standAktualisieren(Minecraft mc) {
        try {
            Blocknamen.Stand s = Blocknamen.bauen(Einstellungen.get());
            erkenner.setStand(s);
            letzteSprache = mc.getLanguageManager().getSelected();
            standVeraltet = false;
        } catch (Exception ex) {
            SagDenBlock.LOG.error("Blocknamen konnten nicht gebaut werden", ex);
            standVeraltet = false;
        }
    }

    private static void senden(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) return;
        if (!ClientPlayNetworking.canSend(LoeschPaket.TYPE)) return;
        ClientPlayNetworking.send(new LoeschPaket(Identifier.parse(id)));
    }
}
