package com.ben10.net;

import com.ben10.Ben10Mod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Сервер -> все клиенты: в каком пришельце сейчас сущность (-1 = человек). */
public record StatePayload(int entityId, int alienIndex) implements CustomPayload {
    public static final Id<StatePayload> ID = new Id<>(Ben10Mod.id("state"));
    public static final PacketCodec<RegistryByteBuf, StatePayload> CODEC = new PacketCodec<>() {
        @Override
        public StatePayload decode(RegistryByteBuf buf) {
            return new StatePayload(buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void encode(RegistryByteBuf buf, StatePayload value) {
            buf.writeVarInt(value.entityId);
            buf.writeVarInt(value.alienIndex);
        }
    };

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
