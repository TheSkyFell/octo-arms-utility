package com.mintmachine.octoutility.compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.ModList;

/**
 * Whether a player may take items from containers in a chunk. With Open Parties and Claims: unclaimed chunks, the
 * player's own claims and claims of their party's members. Without it: everywhere (spawn protection is checked apart).
 */
public final class Claims {
    private static final boolean OPAC = ModList.get() != null && ModList.get().isLoaded("openpartiesandclaims");

    private Claims() {
    }

    public static boolean mayUse(ServerPlayer player, ServerLevel level, ChunkPos chunk) {
        return !OPAC || OpacClaims.mayUse(player, level, chunk);
    }
}
