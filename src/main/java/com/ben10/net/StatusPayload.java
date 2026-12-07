package com.ben10.net;

import com.ben10.Ben10Mod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Сервер -> владелец: данные для HUD. */
public record StatusPayload(int selected, int active, int ticksLeft, int cooldown, int ability1, int ability2,
                            boolean hasOmnitrix) implements CustomPayload {
    public static final Id<StatusPayload> ID = new Id<>(Ben10Mod.id("status"));
    public static final PacketCodec<RegistryByteBuf, StatusPayload> CODEC = new PacketCodec<>() {
        @Override
        public StatusPayload decode(RegistryByteBuf buf) {
            return new StatusPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        @Override
        public void encode(RegistryByteBuf buf, StatusPayload v) {
            buf.writeVarInt(v.selected);
            buf.writeVarInt(v.active);
            buf.writeVarInt(v.ticksLeft);
            buf.writeVarInt(v.cooldown);
            buf.writeVarInt(v.ability1);
            buf.writeVarInt(v.ability2);
            buf.writeBoolean(v.hasOmnitrix);
        }
    };

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
