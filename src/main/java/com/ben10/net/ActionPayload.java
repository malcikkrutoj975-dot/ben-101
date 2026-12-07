package com.ben10.net;

import com.ben10.Ben10Mod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Клиент -> сервер: действие игрока. */
public record ActionPayload(int action, int arg) implements CustomPayload {
    public static final int TOGGLE = 0;   // превратиться / вернуться
    public static final int CYCLE = 1;    // arg = +1 / -1
    public static final int ABILITY1 = 2;
    public static final int ABILITY2 = 3;

    public static final Id<ActionPayload> ID = new Id<>(Ben10Mod.id("action"));
    public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC = new PacketCodec<>() {
        @Override
        public ActionPayload decode(RegistryByteBuf buf) {
            return new ActionPayload(buf.readVarInt(), buf.readVarInt());
        }

        @Override
        public void encode(RegistryByteBuf buf, ActionPayload value) {
            buf.writeVarInt(value.action);
            buf.writeVarInt(value.arg);
        }
    };

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
