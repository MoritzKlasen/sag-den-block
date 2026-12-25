package de.mcscheleba.sagdenblock;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → Server: „In meinem Chunk alle Blöcke dieser Art löschen.“ Mehr schickt der Client nie, auch keine Sprache. */
public record LoeschPaket(Identifier block) implements CustomPacketPayload {
    public static final Type<LoeschPaket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(SagDenBlock.MOD_ID, "loeschen"));
    public static final StreamCodec<FriendlyByteBuf, LoeschPaket> CODEC =
        CustomPacketPayload.codec(LoeschPaket::schreiben, LoeschPaket::new);

    private LoeschPaket(FriendlyByteBuf buf) {
        this(buf.readIdentifier());
    }

    private void schreiben(FriendlyByteBuf buf) {
        buf.writeIdentifier(block);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
