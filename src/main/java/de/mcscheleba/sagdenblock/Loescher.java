package de.mcscheleba.sagdenblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Führt Löschanfragen auf dem Server aus: alle Blöcke der genannten Art im Chunk jedes Spielers (oder nur des
 * Sprechers, siehe ServerEinstellungen.wirkung), über die ganze Höhe. Der Server prüft, was er prüfen kann: bekannter Block, nicht Luft, nicht gesperrt, Grenze je Spieler.
 * Läuft auf dem Server-Thread (Fabric ruft Empfänger dort auf).
 */
public final class Loescher {
    private volatile ServerEinstellungen einstellungen;
    private final Map<UUID, ArrayDeque<Long>> anfragen = new HashMap<>();

    public Loescher(ServerEinstellungen einstellungen) {
        this.einstellungen = einstellungen;
    }

    public ServerEinstellungen einstellungen() { return einstellungen; }

    /** Neue Einstellungen übernehmen (Befehl /sagdenblock reload). */
    public void setEinstellungen(ServerEinstellungen e) { this.einstellungen = e; }

    public void bearbeiten(ServerPlayer spieler, Identifier id) {
        ServerEinstellungen einstellungen = this.einstellungen;
        if (!einstellungen.aktiv) return;
        if (!BuiltInRegistries.BLOCK.containsKey(id)) return;
        Block ziel = BuiltInRegistries.BLOCK.getValue(id);
        if (ziel == Blocks.AIR || ziel == Blocks.CAVE_AIR || ziel == Blocks.VOID_AIR) return;
        if (einstellungen.gesperrt.contains(id.toString())) {
            if (einstellungen.protokoll) SagDenBlock.LOG.info("{}: {} ist gesperrt", spieler.getPlainTextName(), id);
            return;
        }
        if (!erlaubt(spieler.getUUID())) {
            if (einstellungen.protokoll) SagDenBlock.LOG.info("{}: Grenze erreicht, {} verworfen", spieler.getPlainTextName(), id);
            return;
        }

        // Ziel-Chunks: bei ALLE_SPIELER der Chunk jedes Spielers (jeweils in seiner Dimension), doppelte nur einmal
        List<ServerPlayer> betroffen = einstellungen.wirkung == ServerEinstellungen.Wirkung.ALLE_SPIELER
            ? spieler.level().getServer().getPlayerList().getPlayers() : List.of(spieler);
        Set<String> erledigt = new HashSet<>();
        int gesamt = 0;
        List<String> orte = new ArrayList<>();
        for (ServerPlayer p : betroffen) {
            if (p.isSpectator()) continue;
            ServerLevel welt = p.level();
            ChunkPos chunk = p.chunkPosition();
            if (!erledigt.add(welt.dimension().identifier() + " " + chunk.x + " " + chunk.z)) continue;
            int n = chunkLeeren(welt, chunk, ziel, einstellungen);
            gesamt += n;
            orte.add(p.getPlainTextName() + ": " + n);
        }
        if (einstellungen.protokoll) {
            SagDenBlock.LOG.info("{} sagte {}: {} gelöscht ({})", spieler.getPlainTextName(), id, gesamt, String.join(", ", orte));
        }
        if (einstellungen.imChatMelden && gesamt > 0) {
            Component text = Component.translatable("sagdenblock.chat.geloescht", spieler.getName(), ziel.getName(), gesamt);
            spieler.level().getServer().getPlayerList().broadcastSystemMessage(text, false);
        }
    }

    /** Alle Blöcke der Art im Chunk entfernen, über die ganze Höhe. Gibt die Zahl der entfernten Blöcke zurück. */
    private int chunkLeeren(ServerLevel welt, ChunkPos chunk, Block ziel, ServerEinstellungen einstellungen) {
        boolean wasser = ziel == Blocks.WATER && einstellungen.wasserAuchGeflutet;
        BlockState luft = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = welt.getMinY(), maxY = welt.getMaxY();
        int geloescht = 0;
        for (int x = chunk.getMinBlockX(); x < chunk.getMinBlockX() + 16; x++) {
            for (int z = chunk.getMinBlockZ(); z < chunk.getMinBlockZ() + 16; z++) {
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    BlockState st = welt.getBlockState(pos);
                    if (st.is(ziel) || (wasser && st.is(Blocks.BUBBLE_COLUMN))) {
                        welt.setBlock(pos, luft, Block.UPDATE_ALL);
                        geloescht++;
                    } else if (wasser && st.hasProperty(BlockStateProperties.WATERLOGGED) && st.getValue(BlockStateProperties.WATERLOGGED)) {
                        welt.setBlock(pos, st.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
                        geloescht++;
                    }
                }
            }
        }
        return geloescht;
    }

    private boolean erlaubt(UUID spieler) {
        ServerEinstellungen einstellungen = this.einstellungen;
        long jetzt = System.currentTimeMillis();
        ArrayDeque<Long> zeiten = anfragen.computeIfAbsent(spieler, k -> new ArrayDeque<>());
        long grenze = jetzt - einstellungen.fensterSekunden * 1000L;
        while (!zeiten.isEmpty() && zeiten.peekFirst() < grenze) zeiten.pollFirst();
        if (zeiten.size() >= einstellungen.anfragenProFenster) return false;
        zeiten.addLast(jetzt);
        return true;
    }

    public void vergessen(UUID spieler) {
        anfragen.remove(spieler);
    }
}
