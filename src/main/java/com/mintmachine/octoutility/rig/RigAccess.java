package com.mintmachine.octoutility.rig;

import com.mintmachine.octoutility.OctoArmsUtility;
import dev.tentaworks.rig.RigAir;
import dev.tentaworks.rig.TentacleRigItem;
import dev.tentaworks.rig.WornRig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Everything this mod asks Octo Arms (1.8): the worn Rig, its Reach, creative Air. Kept in one place for later
 * versions.
 */
public final class RigAccess {
    private RigAccess() {}

    /** The Rig the player wears (chest slot, else the Back slot), the live stack; EMPTY when none. */
    public static ItemStack worn(Player player) {
        return WornRig.of(player).stack();
    }

    public static boolean isRig(ItemStack stack) {
        return stack.getItem() instanceof TentacleRigItem;
    }

    /** Tier Reach plus Far Reach, in blocks; 0 without a Rig. */
    public static double reach(Player player) {
        return TentacleRigItem.reach(player);
    }

    /** Creative players use no Air. */
    public static boolean freeAir(Player player) {
        return RigAir.free(player);
    }

    public static boolean hasArm(ItemStack rig) {
        return isRig(rig) && Boolean.TRUE.equals(rig.get(OctoArmsUtility.FITTED_ARM.get()));
    }
}
