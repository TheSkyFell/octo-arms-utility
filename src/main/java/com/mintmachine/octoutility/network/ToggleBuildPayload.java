package com.mintmachine.octoutility.network;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.build.Builder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the Build key was pressed. */
public record ToggleBuildPayload() implements CustomPacketPayload {
    public static final Type<ToggleBuildPayload> TYPE = new Type<>(OctoArmsUtility.id("toggle_build"));
    public static final StreamCodec<ByteBuf, ToggleBuildPayload> STREAM_CODEC =
            StreamCodec.unit(new ToggleBuildPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ToggleBuildPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                Builder.toggle(player);
            }
        });
    }
}
