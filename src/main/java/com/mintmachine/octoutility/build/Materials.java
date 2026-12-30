package com.mintmachine.octoutility.build;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.UtilityConfig;
import com.mintmachine.octoutility.compat.Claims;
import com.mintmachine.octoutility.compat.WornItems;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Where a Schematic Arm takes its blocks from, in order: the wearer's inventory (main slots and off hand, never armor),
 * then their backpacks (items in the {@code octo_arms_utility:backpacks} tag that hold an inventory: worn in an
 * accessory slot or the chest slot, or carried), then, if the server allows it, containers nearby that the wearer may
 * use.
 */
public final class Materials {
    public static final TagKey<Item> BACKPACKS = TagKey.create(Registries.ITEM, OctoArmsUtility.id("backpacks"));
    /** Player inventory: 36 main slots, then armor 36-39, then the off hand at 40. */
    private static final int OFFHAND = 40;

    private final List<IItemHandler> handlers;
    private final boolean free;

    private Materials(List<IItemHandler> handlers, boolean free) {
        this.handlers = handlers;
        this.free = free;
    }

    /** {@code containers}: the nearby containers found by {@link #containers}, or an empty list. */
    public static Materials of(ServerPlayer player, List<IItemHandler> containers) {
        List<IItemHandler> out = new ArrayList<>();
        InvWrapper inv = new InvWrapper(player.getInventory());
        out.add(new RangedWrapper(inv, 0, 36));
        out.add(new RangedWrapper(inv, OFFHAND, OFFHAND + 1));
        if (UtilityConfig.get(UtilityConfig.FROM_BACKPACKS)) {
            out.addAll(backpacks(player));
        }
        out.addAll(containers);
        return new Materials(out, player.getAbilities().instabuild);
    }

    static List<IItemHandler> backpacks(ServerPlayer player) {
        Set<ItemStack> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<IItemHandler> out = new ArrayList<>();
        List<ItemStack> candidates = new ArrayList<>(WornItems.accessories(player));
        candidates.add(player.getItemBySlot(EquipmentSlot.CHEST));
        candidates.addAll(player.getInventory().items);
        candidates.add(player.getOffhandItem());
        for (ItemStack s : candidates) {
            if (s.isEmpty() || !s.is(BACKPACKS) || !seen.add(s)) {
                continue;
            }
            IItemHandler h = s.getCapability(Capabilities.ItemHandler.ITEM);
            if (h != null) {
                out.add(h);
            }
        }
        return out;
    }

    /** Containers with an item handler within {@code range} blocks of the player that the player may use. */
    public static List<IItemHandler> containers(ServerPlayer player, int range) {
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition();
        double max = (double) range * range;
        List<IItemHandler> out = new ArrayList<>();
        int cx0 = (at.getX() - range) >> 4, cx1 = (at.getX() + range) >> 4;
        int cz0 = (at.getZ() - range) >> 4, cz1 = (at.getZ() + range) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null || !Claims.mayUse(player, level, new ChunkPos(cx, cz))) {
                    continue;
                }
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos pos = be.getBlockPos();
                    if (pos.distSqr(at) > max || !level.mayInteract(player, pos)) {
                        continue;
                    }
                    IItemHandler h =
                            level.getCapability(Capabilities.ItemHandler.BLOCK, pos, be.getBlockState(), be, null);
                    if (h != null) {
                        out.add(h);
                    }
                }
            }
        }
        return out;
    }

    /** Whether every stack of the requirement can be had right now (creative: always). */
    public boolean has(ItemRequirement requirement) {
        if (free) {
            return true;
        }
        for (ItemRequirement.StackRequirement r : requirement.getRequiredItems()) {
            if (!take(r, true)) {
                return false;
            }
        }
        return true;
    }

    /** The first stack of the requirement that cannot be had right now, or EMPTY. */
    public ItemStack firstMissing(ItemRequirement requirement) {
        if (free) {
            return ItemStack.EMPTY;
        }
        for (ItemRequirement.StackRequirement r : requirement.getRequiredItems()) {
            if (!take(r, true)) {
                return r.stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Take what the requirement needs; returns the consumed stacks (for a refund), or null if something was missing.
     */
    public List<ItemStack> takeAll(ItemRequirement requirement) {
        List<ItemStack> taken = new ArrayList<>();
        if (free) {
            return taken;
        }
        if (!has(requirement)) {
            return null;
        }
        for (ItemRequirement.StackRequirement r : requirement.getRequiredItems()) {
            if (r.usage == ItemRequirement.ItemUseType.CONSUME) {
                taken.add(r.stack.copy());
            }
            take(r, false);
        }
        return taken;
    }

    /** How many items matching {@code r} the sources hold, counting up to {@code cap}. */
    public int count(ItemRequirement.StackRequirement r, int cap) {
        int n = 0;
        for (IItemHandler h : handlers) {
            for (int slot = 0; slot < h.getSlots() && n < cap; slot++) {
                ItemStack s = h.getStackInSlot(slot);
                if (!s.isEmpty() && r.matches(s)) {
                    n += s.getCount();
                }
            }
            if (n >= cap) {
                break;
            }
        }
        return Math.min(n, cap);
    }

    private boolean take(ItemRequirement.StackRequirement r, boolean simulate) {
        if (r.usage == ItemRequirement.ItemUseType.DAMAGE) {
            // A tool that wears by one use (Schematicannon rules)
            for (IItemHandler h : handlers) {
                for (int slot = 0; slot < h.getSlots(); slot++) {
                    ItemStack peek = h.extractItem(slot, 1, true);
                    if (peek.isEmpty() || !r.matches(peek) || !peek.isDamageableItem()) {
                        continue;
                    }
                    if (!simulate) {
                        ItemStack tool = h.extractItem(slot, 1, false);
                        tool.setDamageValue(tool.getDamageValue() + 1);
                        if (tool.getDamageValue() < tool.getMaxDamage()) {
                            ItemStack rest = h.insertItem(slot, tool, false);
                            for (IItemHandler other : handlers) {
                                if (rest.isEmpty()) {
                                    break;
                                }
                                for (int s2 = 0; s2 < other.getSlots() && !rest.isEmpty(); s2++) {
                                    rest = other.insertItem(s2, rest, false);
                                }
                            }
                        }
                    }
                    return true;
                }
            }
            return false;
        }
        int need = r.stack.getCount();
        if (count(r, need) < need) {
            return false;
        }
        if (simulate) {
            return true;
        }
        for (IItemHandler h : handlers) {
            for (int slot = 0; slot < h.getSlots() && need > 0; slot++) {
                ItemStack s = h.getStackInSlot(slot);
                if (s.isEmpty() || !r.matches(s)) {
                    continue;
                }
                need -= h.extractItem(slot, need, false).getCount();
            }
            if (need <= 0) {
                break;
            }
        }
        return true;
    }
}
