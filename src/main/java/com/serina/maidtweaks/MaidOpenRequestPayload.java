package com.serina.maidtweaks;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server request to open an owned maid GUI (bypasses vehicle interact suppression). */
public record MaidOpenRequestPayload(int entityId) implements CustomPacketPayload {
    public static final Type<MaidOpenRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MaidTweaksMod.MODID, "open_maid"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MaidOpenRequestPayload> STREAM_CODEC =
            StreamCodec.ofMember(MaidOpenRequestPayload::encode, MaidOpenRequestPayload::new);

    public MaidOpenRequestPayload(RegistryFriendlyByteBuf buf) {
        this(buf.readVarInt());
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
