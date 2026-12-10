package net.mat0u5.lifeseries.network.packets;

import net.mat0u5.lifeseries.utils.other.IdentifierHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import java.util.List;

//? if <= 1.20.3 {
/*import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;

public record DungeonMenuPayload(List<String> rows) implements CustomPacketPayload {
    public static final Identifier ID = IdentifierHelper.lifeseries("dungeon_menu");

    @Override public void write(FriendlyByteBuf buf) {
        buf.writeInt(rows.size());
        for (String row : rows) buf.writeUtf(row);
    }

    public static DungeonMenuPayload read(FriendlyByteBuf buf) {
        int count = buf.readInt();
        if (count < 0 || count > 10) throw new IllegalArgumentException("Invalid dungeon menu row count");
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) rows.add(buf.readUtf());
        return new DungeonMenuPayload(List.copyOf(rows));
    }

    @Override public Identifier id() { return ID; }
}
*///?} else {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record DungeonMenuPayload(List<String> rows) implements CustomPacketPayload {
    public static final Type<DungeonMenuPayload> ID = new Type<>(IdentifierHelper.lifeseries("dungeon_menu"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonMenuPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), DungeonMenuPayload::rows,
            DungeonMenuPayload::new
    );

    @Override public Type<? extends CustomPacketPayload> type() { return ID; }
}
//?}
