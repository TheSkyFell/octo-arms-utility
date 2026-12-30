package com.mintmachine.octoutility.network;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.build.BuildState;
import com.mintmachine.octoutility.client.BuildHud;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Server to client, for the wearer's HUD: what the Schematic Arm is doing, blocks done of all, and the items most
 * short (one stack each, with how many are short in {@code missingCounts}; {@code missingKinds} counts all short
 * kinds).
 */
public record BuildStatusPayload(
        int state, int done, int total, List<ItemStack> missing, List<Integer> missingCounts, int missingKinds)
        implements CustomPacketPayload {
    public static final Type<BuildStatusPayload> TYPE = new Type<>(OctoArmsUtility.id("build_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BuildStatusPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            BuildStatusPayload::state,
            ByteBufCodecs.VAR_INT,
            BuildStatusPayload::done,
            ByteBufCodecs.VAR_INT,
            BuildStatusPayload::total,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC,
            BuildStatusPayload::missing,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()),
            BuildStatusPayload::missingCounts,
            ByteBufCodecs.VAR_INT,
            BuildStatusPayload::missingKinds,
            BuildStatusPayload::new);

    public static BuildStatusPayload off() {
        return new BuildStatusPayload(BuildState.OFF.ordinal(), 0, 0, List.of(), List.of(), 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BuildStatusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> BuildHud.receive(payload));
    }
}
