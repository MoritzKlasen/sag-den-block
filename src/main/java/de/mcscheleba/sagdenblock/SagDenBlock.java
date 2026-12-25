package de.mcscheleba.sagdenblock;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Gemeinsamer Teil (Server und Einzelspieler): Paket anmelden, Löschanfragen annehmen. */
public final class SagDenBlock implements ModInitializer {
    public static final String MOD_ID = "sagdenblock";
    public static final Logger LOG = LoggerFactory.getLogger("Sag den Block");

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(LoeschPaket.TYPE, LoeschPaket.CODEC);
        ServerEinstellungen einstellungen = ServerEinstellungen.laden();
        Loescher loescher = new Loescher(einstellungen);
        ServerPlayNetworking.registerGlobalReceiver(LoeschPaket.TYPE,
            (paket, kontext) -> loescher.bearbeiten(kontext.player(), paket.block()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> loescher.vergessen(handler.getPlayer().getUUID()));
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, umgebung) -> SagDenBlockBefehl.registrieren(dispatcher, loescher));
        LOG.info("bereit ({}, Wirkung {}, Grenze {} Anfragen je {} s, gesperrt: {})", einstellungen.aktiv ? "an" : "aus", einstellungen.wirkung,
            einstellungen.anfragenProFenster, einstellungen.fensterSekunden, einstellungen.gesperrt);
    }
}
