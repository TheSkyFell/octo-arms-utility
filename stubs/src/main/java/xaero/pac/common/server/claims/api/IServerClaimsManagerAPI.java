package xaero.pac.common.server.claims.api;

import net.minecraft.resources.ResourceLocation;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;

/** Stub of Open Parties and Claims 0.34.1 (1.21.1); only the method the mods call. */
public interface IServerClaimsManagerAPI {
    IPlayerChunkClaimAPI get(ResourceLocation dimension, int x, int z);
}
