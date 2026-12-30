package com.mintmachine.octoutility.compat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

import java.util.UUID;

/** Only loaded when Open Parties and Claims is present. */
final class OpacClaims {
    private OpacClaims() {}

    static boolean mayUse(ServerPlayer player, ServerLevel level, ChunkPos chunk) {
        OpenPACServerAPI api = OpenPACServerAPI.get(level.getServer());
        IPlayerChunkClaimAPI claim =
                api.getServerClaimsManager().get(level.dimension().location(), chunk.x, chunk.z);
        if (claim == null) {
            return true;
        }
        UUID owner = claim.getPlayerId();
        UUID me = player.getUUID();
        if (me.equals(owner)) {
            return true;
        }
        IServerPartyAPI mine = api.getPartyManager().getPartyByMember(me);
        IServerPartyAPI theirs = api.getPartyManager().getPartyByMember(owner);
        return mine != null && theirs != null && mine.getId().equals(theirs.getId());
    }
}
