package com.mintmachine.octoutility.build;

import com.mintmachine.octoutility.UtilityConfig;
import com.mintmachine.octoutility.network.BuildStatusPayload;
import com.mintmachine.octoutility.rig.RigAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The running builds, one per player at most. Server side only. */
public final class Builder {
    private static final Map<UUID, BuildSession> SESSIONS = new HashMap<>();

    private Builder() {}

    /** The wearer pressed the Build key: stop the running build, else start building the held schematic. */
    public static void toggle(ServerPlayer player) {
        BuildSession running = SESSIONS.remove(player.getUUID());
        if (running != null) {
            end(player, running, Component.translatable("octo_arms_utility.build.stopped"));
            return;
        }
        if (player.isSpectator()) {
            return;
        }
        if (!UtilityConfig.get(UtilityConfig.BUILDER)) {
            tell(player, Component.translatable("octo_arms_utility.build.disabled"));
            return;
        }
        if (!RigAccess.hasArm(RigAccess.worn(player))) {
            tell(player, Component.translatable("octo_arms_utility.build.no_arm"));
            return;
        }
        int max = UtilityConfig.get(UtilityConfig.MAX_BLOCKS);
        Blueprint.Loaded loaded = Blueprint.load(player.serverLevel(), player.getMainHandItem(), max);
        if (loaded.blueprint() == null) {
            Blueprint.Problem p = loaded.problem() == null ? Blueprint.Problem.NOT_DEPLOYED : loaded.problem();
            Component why =
                    switch (p) {
                        case NOT_DEPLOYED -> Component.translatable("octo_arms_utility.build.no_schematic");
                        case NO_FILE -> Component.translatable("octo_arms_utility.build.no_file");
                        case TOO_BIG -> Component.translatable("octo_arms_utility.build.too_big", loaded.blocks(), max);
                        case EMPTY -> Component.translatable("octo_arms_utility.build.empty");
                    };
            tell(player, why);
            return;
        }
        SESSIONS.put(player.getUUID(), new BuildSession(loaded.blueprint(), player.serverLevel()));
        tell(player, Component.translatable("octo_arms_utility.build.started", loaded.blocks()));
    }

    public static void tick(ServerPlayer player) {
        BuildSession s = SESSIONS.get(player.getUUID());
        if (s == null) {
            return;
        }
        if (!player.isAlive() || player.level() != s.level()) {
            SESSIONS.remove(player.getUUID());
            end(player, s, Component.translatable("octo_arms_utility.build.stopped"));
            return;
        }
        if (s.tick(player)) {
            SESSIONS.remove(player.getUUID());
            player.level()
                    .playSound(
                            null,
                            player.blockPosition(),
                            SoundEvents.NOTE_BLOCK_CHIME.value(),
                            SoundSource.PLAYERS,
                            0.8F,
                            1.2F);
            end(player, s, Component.translatable("octo_arms_utility.build.finished"));
        }
    }

    public static void stop(Player player, String why) {
        if (player instanceof ServerPlayer sp) {
            BuildSession s = SESSIONS.remove(sp.getUUID());
            if (s != null) {
                end(sp, s, Component.translatable("octo_arms_utility.build.stopped"));
            }
        }
    }

    public static void forget(Player player) {
        SESSIONS.remove(player.getUUID());
    }

    public static void clear() {
        SESSIONS.clear();
    }

    private static void end(ServerPlayer player, BuildSession s, Component headline) {
        player.sendSystemMessage(headline.copy()
                .withStyle(ChatFormatting.GOLD)
                .append(" ")
                .append(s.summary().copy().withStyle(ChatFormatting.GRAY)));
        if (player.connection.hasChannel(BuildStatusPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, BuildStatusPayload.off());
        }
    }

    private static void tell(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }
}
