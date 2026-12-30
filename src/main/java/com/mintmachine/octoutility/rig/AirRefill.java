package com.mintmachine.octoutility.rig;

import com.mintmachine.octoutility.UtilityConfig;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Keeps a worn Rig's Air topped up from the wearer's other Create air sources: backtanks in armor or accessory slots,
 * and the Pressurized Air upgrades of worn Sophisticated Backpacks (Sophisticated Air Tank adds those to Create's
 * list). Ars Technica's Pressure thread counts as air without end: while it's worn, Create lists only that piece of
 * armor, which holds no Air of its own, and every tool that uses it works for free. Runs once a second per player. Air
 * moves 1:1, the emptiest source first, so partly used tanks run out one at a time.
 */
public final class AirRefill {
    static final int PERIOD = 20;
    private static final String SAT = "sophisticatedairtank";
    private static final TagKey<Item> AIR_TANKS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("create", "pressurized_air_sources"));

    private AirRefill() {}

    public static void tick(ServerPlayer player) {
        if (!UtilityConfig.get(UtilityConfig.REFILL)) {
            return;
        }
        if ((player.tickCount + player.getId()) % PERIOD != 0) {
            return;
        }
        if (player.isSpectator() || RigAccess.freeAir(player)) {
            return;
        }
        ItemStack rig = RigAccess.worn(player);
        if (rig.isEmpty()) {
            return;
        }
        int air = BacktankUtil.getAir(rig);
        int max = BacktankUtil.maxAir(rig);
        if (air >= max) {
            return;
        }

        if (UtilityConfig.get(UtilityConfig.REFILL_FROM_PRESSURE_THREAD) && hasEndlessAir(player, rig)) {
            rig.set(
                    AllDataComponents.BACKTANK_AIR,
                    Math.min(max, air + UtilityConfig.get(UtilityConfig.REFILL_PER_SECOND)));
            return;
        }
        List<ItemStack> sources = sources(player, rig);
        if (sources.isEmpty()) {
            return;
        }
        int[] have = new int[sources.size()];
        for (int i = 0; i < have.length; i++) {
            have[i] = BacktankUtil.getAir(sources.get(i));
        }
        int[] take = plan(air, max, UtilityConfig.get(UtilityConfig.REFILL_PER_SECOND), have);

        int moved = 0;
        for (int i = 0; i < take.length; i++) {
            if (take[i] <= 0) {
                continue;
            }
            // consumeAir: Sophisticated Air Tank writes the new amount back into the backpack's upgrade
            BacktankUtil.consumeAir(player, sources.get(i), take[i]);
            moved += take[i];
        }
        if (moved > 0) {
            rig.set(AllDataComponents.BACKTANK_AIR, air + moved);
        }
    }

    /**
     * Create only lists tanks that hold Air. A worn piece that is listed without any, and is no tank, is one that
     * another mod gives air to without counting it (Ars Technica's Pressure thread).
     */
    private static boolean hasEndlessAir(ServerPlayer player, ItemStack rig) {
        for (ItemStack s : BacktankUtil.getAllWithAir(player)) {
            if (s != rig
                    && !s.isEmpty()
                    && !RigAccess.isRig(s)
                    && !s.is(AIR_TANKS)
                    && !isBackpackUpgrade(s)
                    && BacktankUtil.getAir(s) <= 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBackpackUpgrade(ItemStack stack) {
        return SAT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    /**
     * How much to take from each source (in the given order) to fill a Rig holding {@code air} of {@code max},
     * at most {@code perSecond} in all.
     */
    static int[] plan(int air, int max, int perSecond, int[] sourceAir) {
        int[] take = new int[sourceAir.length];
        int want = Math.min(Math.max(0, max - air), Math.max(0, perSecond));
        for (int i = 0; i < sourceAir.length && want > 0; i++) {
            int t = Math.min(want, Math.max(0, sourceAir[i]));
            take[i] = t;
            want -= t;
        }
        return take;
    }

    /** The wearer's air sources with Air, emptiest first, each stack once, never a Rig, filtered by the config. */
    static List<ItemStack> sources(ServerPlayer player, ItemStack rig) {
        boolean backpacks = UtilityConfig.get(UtilityConfig.REFILL_FROM_BACKPACKS);
        boolean backtanks = UtilityConfig.get(UtilityConfig.REFILL_FROM_BACKTANKS);
        if (!backpacks && !backtanks) {
            return List.of();
        }
        // The same stack can be listed twice (a slot seen through both Curios and Accessories)
        Set<ItemStack> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.add(rig);
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : BacktankUtil.getAllWithAir(player)) {
            if (s.isEmpty() || RigAccess.isRig(s) || !seen.add(s)) {
                continue;
            }
            if (isBackpackUpgrade(s) ? backpacks : backtanks) {
                out.add(s);
            }
        }
        return out;
    }
}
