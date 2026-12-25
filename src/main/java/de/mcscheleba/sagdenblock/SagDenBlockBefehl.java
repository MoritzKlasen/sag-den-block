package de.mcscheleba.sagdenblock;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * /sagdenblock status | an | aus | reload | wirkung alle|sprecher – für Operatoren (Stufe 2). Änderungen werden in
 * config/sagdenblock-server.json gespeichert.
 */
final class SagDenBlockBefehl {
    private SagDenBlockBefehl() {}

    static void registrieren(CommandDispatcher<CommandSourceStack> d, Loescher loescher) {
        d.register(Commands.literal("sagdenblock")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .executes(c -> status(c.getSource(), loescher))
            .then(Commands.literal("status").executes(c -> status(c.getSource(), loescher)))
            .then(Commands.literal("an").executes(c -> setzeAktiv(c.getSource(), loescher, true)))
            .then(Commands.literal("on").executes(c -> setzeAktiv(c.getSource(), loescher, true)))
            .then(Commands.literal("aus").executes(c -> setzeAktiv(c.getSource(), loescher, false)))
            .then(Commands.literal("off").executes(c -> setzeAktiv(c.getSource(), loescher, false)))
            .then(Commands.literal("reload").executes(c -> {
                loescher.setEinstellungen(ServerEinstellungen.laden());
                c.getSource().sendSuccess(() -> Component.translatable("sagdenblock.befehl.neu"), true);
                return status(c.getSource(), loescher);
            }))
            .then(Commands.literal("wirkung")
                .then(Commands.literal("alle").executes(c -> setzeWirkung(c.getSource(), loescher, ServerEinstellungen.Wirkung.ALLE_SPIELER)))
                .then(Commands.literal("sprecher").executes(c -> setzeWirkung(c.getSource(), loescher, ServerEinstellungen.Wirkung.SPRECHER))))
            .then(Commands.literal("scope")
                .then(Commands.literal("all").executes(c -> setzeWirkung(c.getSource(), loescher, ServerEinstellungen.Wirkung.ALLE_SPIELER)))
                .then(Commands.literal("speaker").executes(c -> setzeWirkung(c.getSource(), loescher, ServerEinstellungen.Wirkung.SPRECHER)))));
    }

    private static int status(CommandSourceStack q, Loescher l) {
        ServerEinstellungen e = l.einstellungen();
        q.sendSuccess(() -> Component.translatable("sagdenblock.befehl.status",
            Component.translatable(e.aktiv ? "sagdenblock.befehl.an" : "sagdenblock.befehl.aus"),
            Component.translatable(e.wirkung == ServerEinstellungen.Wirkung.ALLE_SPIELER ? "sagdenblock.befehl.alle" : "sagdenblock.befehl.sprecher"),
            e.anfragenProFenster, e.fensterSekunden, String.join(", ", e.gesperrt)), false);
        return 1;
    }

    private static int setzeAktiv(CommandSourceStack q, Loescher l, boolean an) {
        ServerEinstellungen e = l.einstellungen();
        e.aktiv = an;
        e.speichern();
        SagDenBlock.LOG.info("{} schaltete Sag den Block {}", q.getTextName(), an ? "an" : "aus");
        return status(q, l);
    }

    private static int setzeWirkung(CommandSourceStack q, Loescher l, ServerEinstellungen.Wirkung w) {
        ServerEinstellungen e = l.einstellungen();
        e.wirkung = w;
        e.speichern();
        SagDenBlock.LOG.info("{} setzte die Wirkung auf {}", q.getTextName(), w);
        return status(q, l);
    }
}
