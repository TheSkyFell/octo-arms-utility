package com.mintmachine.octoutility.build;

import com.mintmachine.octoutility.UtilityConfig;
import com.mintmachine.octoutility.network.BuildStatusPayload;
import com.mintmachine.octoutility.rig.RigAccess;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One player's build of one deployed schematic. Each step places at most one block: the first one (bottom layer first,
 * hanging blocks last) that is within the Rig's Reach, can stand there now, and whose items the wearer has. Blocks out
 * of Reach wait until the wearer comes closer. Existing blocks are never broken: a different block in the way is left
 * and counted.
 */
final class BuildSession {
    private static final DustParticleOptions COPPER = new DustParticleOptions(new Vector3f(0.86F, 0.52F, 0.33F), 0.8F);
    private static final int SCAN_EVERY = 20;
    private static final int RECHECK_ALL_EVERY = 100;
    private static final int MISSING_EVERY = 100;
    private static final int CONTAINERS_EVERY = 40;
    private static final int STATUS_EVERY = 10;
    private static final int IDLE_DELAY = 10;
    private static final int MAX_CANDIDATES = 4096;
    private static final int MISSING_SHOWN = 5;

    final Blueprint blueprint;
    private final ServerLevel level;
    private final List<Blueprint.Target> targets;
    private final BitSet done;
    private int pending;
    private final IntArrayList candidates = new IntArrayList();

    private int tick;
    private int cooldown;
    private int nextScan;
    private int nextRecheck;
    private int nextMissing;
    private int nextContainers;
    private List<IItemHandler> containers = List.of();

    private int placed;
    private int inTheWay;
    private int unsupported;
    private int refused;

    private BuildState state = BuildState.BUILDING;
    private List<ItemStack> missing = List.of();
    private List<Integer> missingCounts = List.of();
    private boolean statusDirty = true;

    BuildSession(Blueprint blueprint, ServerLevel level) {
        this.blueprint = blueprint;
        this.level = level;
        this.targets = blueprint.targets;
        this.done = new BitSet(targets.size());
        this.pending = targets.size();
    }

    ServerLevel level() {
        return level;
    }

    BuildState state() {
        return state;
    }

    /** One server tick for the wearer; returns true when the build is over (everything placed or left). */
    boolean tick(ServerPlayer player) {
        tick++;
        boolean over = advance(player);
        if (statusDirty || tick % STATUS_EVERY == 0) {
            sendStatus(player);
        }
        return over;
    }

    private boolean advance(ServerPlayer player) {
        if (tick >= nextRecheck) {
            nextRecheck = tick + RECHECK_ALL_EVERY;
            recheckAll();
        }
        if (pending == 0) {
            setState(BuildState.DONE);
            return true;
        }
        ItemStack rig = RigAccess.worn(player);
        if (!RigAccess.hasArm(rig)) {
            return setState(BuildState.NO_ARM);
        }
        if (!blueprint.key.equals(Blueprint.Key.of(player.getMainHandItem()))) {
            return setState(BuildState.HOLD_SCHEMATIC);
        }
        boolean freeAir = RigAccess.freeAir(player);
        int air = UtilityConfig.get(UtilityConfig.AIR_PER_BLOCK);
        if (!freeAir && air > 0 && BacktankUtil.getAir(rig) < air) {
            return setState(BuildState.NO_AIR);
        }

        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        cooldown = UtilityConfig.get(UtilityConfig.TICKS_PER_BLOCK) - 1;

        double reach = RigAccess.reach(player) + 0.5;
        if (candidates.isEmpty() || tick >= nextScan) {
            scan(player, reach * reach);
        }
        if (UtilityConfig.get(UtilityConfig.FROM_CONTAINERS) && tick >= nextContainers) {
            nextContainers = tick + CONTAINERS_EVERY;
            containers = Materials.containers(player, UtilityConfig.get(UtilityConfig.CONTAINER_RANGE));
        } else if (!UtilityConfig.get(UtilityConfig.FROM_CONTAINERS)) {
            containers = List.of();
        }
        Materials materials = Materials.of(player, containers);
        if (tick >= nextMissing) {
            nextMissing = tick + MISSING_EVERY;
            updateMissing(materials);
        }

        boolean anyMissing = false;
        for (int ci = 0; ci < candidates.size(); ci++) {
            int index = candidates.getInt(ci);
            if (done.get(index)) {
                candidates.removeInt(ci--);
                continue;
            }
            Blueprint.Target t = targets.get(index);
            Check check = check(t);
            if (check == Check.WAIT) {
                continue;
            }
            if (check != Check.READY) {
                leave(index, check);
                candidates.removeInt(ci--);
                continue;
            }
            if (!materials.has(t.requirement())) {
                anyMissing = true;
                continue;
            }
            candidates.removeInt(ci);
            if (!mayBuild(player, t.pos()) || !place(player, t, materials)) {
                leave(index, Check.REFUSED);
                ci--;
                continue;
            }
            finish(index);
            placed++;
            if (!freeAir && air > 0) {
                BacktankUtil.consumeAir(player, rig, air);
            }
            effects(player, t);
            setState(BuildState.BUILDING);
            return false;
        }
        cooldown = Math.max(cooldown, IDLE_DELAY);
        nextScan = Math.min(nextScan, tick + SCAN_EVERY);
        if (pending == 0) {
            setState(BuildState.DONE);
            return true;
        }
        if (candidates.isEmpty()) {
            return setState(BuildState.OUT_OF_REACH);
        }
        if (anyMissing) {
            if (state != BuildState.MISSING) {
                nextMissing = tick;
            }
            return setState(BuildState.MISSING);
        }
        return setState(BuildState.WAITING);
    }

    /** The blocks still to place within {@code reachSqr} (squared) of the wearer's middle, in build order. */
    private void scan(ServerPlayer player, double reachSqr) {
        nextScan = tick + SCAN_EVERY;
        candidates.clear();
        Vec3 middle = player.position().add(0, player.getBbHeight() / 2, 0);
        for (int i = done.nextClearBit(0);
                i < targets.size() && candidates.size() < MAX_CANDIDATES;
                i = done.nextClearBit(i + 1)) {
            if (Vec3.atCenterOf(targets.get(i).pos()).distanceToSqr(middle) <= reachSqr) {
                candidates.add(i);
            }
        }
    }

    /**
     * Every few seconds: blocks already in place (built by hand, or before), anywhere in the schematic, count as done.
     */
    private void recheckAll() {
        for (int i = done.nextClearBit(0); i < targets.size(); i = done.nextClearBit(i + 1)) {
            Blueprint.Target t = targets.get(i);
            if (t.unsupported()) {
                leave(i, Check.UNSUPPORTED);
            } else if (level.isLoaded(t.pos()) && same(level.getBlockState(t.pos()), t.state())) {
                finish(i);
            }
        }
    }

    enum Check {
        READY,
        WAIT,
        ALREADY,
        IN_THE_WAY,
        UNSUPPORTED,
        REFUSED
    }

    private Check check(Blueprint.Target t) {
        BlockPos pos = t.pos();
        if (!level.isLoaded(pos)) {
            return Check.WAIT;
        }
        BlockState now = level.getBlockState(pos);
        if (same(now, t.state())) {
            return Check.ALREADY;
        }
        if (t.unsupported()) {
            return Check.UNSUPPORTED;
        }
        if (!level.getWorldBorder().isWithinBounds(pos) || !now.canBeReplaced()) {
            return Check.IN_THE_WAY;
        }
        BlockPos other = otherHalf(t.state(), pos);
        if (other != null && !level.getBlockState(other).canBeReplaced()) {
            return Check.IN_THE_WAY;
        }
        if (!t.state().canSurvive(level, pos)) {
            return Check.WAIT;
        }
        if (t.state().getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below()))) {
            return Check.WAIT;
        }
        if (!level.isUnobstructed(t.state(), pos, CollisionContext.empty())) {
            return Check.WAIT;
        }
        return Check.READY;
    }

    /** The same block and state, waterlogging aside (schematic blocks are placed dry, as by a Schematicannon). */
    static boolean same(BlockState a, BlockState b) {
        if (a == b) {
            return true;
        }
        if (a.getBlock() != b.getBlock()) {
            return false;
        }
        return dry(a) == dry(b);
    }

    private static BlockState dry(BlockState s) {
        return s.hasProperty(BlockStateProperties.WATERLOGGED)
                ? s.setValue(BlockStateProperties.WATERLOGGED, false)
                : s;
    }

    /** The other cell a two-block block needs free: above a door's lower half, the head of a bed. */
    @Nullable
    static BlockPos otherHalf(BlockState state, BlockPos pos) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
            return pos.above();
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)
                && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT) {
            return pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        }
        return null;
    }

    /** Spawn protection, adventure mode and the world border, before anything is placed; claims are asked after. */
    private boolean mayBuild(ServerPlayer player, BlockPos pos) {
        return level.mayInteract(player, pos)
                && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer());
    }

    /**
     * Place the block as the wearer: the block-place event goes out with the wearer as the placer, so claim mods
     * (Open Parties and Claims, FTB Chunks...) can refuse it; then the block is taken back and the items returned.
     */
    private boolean place(ServerPlayer player, Blueprint.Target t, Materials materials) {
        BlockPos pos = t.pos();
        BlockPos other = otherHalf(t.state(), pos);
        BlockSnapshot snap = BlockSnapshot.create(level.dimension(), level, pos);
        BlockSnapshot otherSnap = other == null ? null : BlockSnapshot.create(level.dimension(), level, other);
        List<ItemStack> taken = materials.takeAll(t.requirement());
        if (taken == null) {
            return false;
        }
        List<ItemRequirement.StackRequirement> required = t.requirement().getRequiredItems();
        ItemStack icon =
                required.isEmpty() ? ItemStack.EMPTY : required.get(0).stack.copy();
        BlockHelper.placeSchematicBlock(
                level, t.state(), pos, icon, t.data() == null ? null : t.data().copy());
        boolean cancelled = otherSnap == null
                ? EventHooks.onBlockPlace(player, snap, Direction.UP)
                : EventHooks.onMultiBlockPlace(player, List.of(snap, otherSnap), Direction.UP);
        if (!cancelled) {
            return true;
        }
        if (otherSnap != null) {
            otherSnap.restore(Block.UPDATE_ALL);
        }
        snap.restore(Block.UPDATE_ALL);
        for (ItemStack s : taken) {
            player.getInventory().placeItemBackInInventory(s);
        }
        return false;
    }

    private void effects(ServerPlayer player, Blueprint.Target t) {
        BlockPos pos = t.pos();
        SoundType sound = t.state().getSoundType(level, pos, player);
        level.playSound(
                null,
                pos,
                sound.getPlaceSound(),
                SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F,
                sound.getPitch() * 0.8F);
        Vec3 look = player.getLookAngle();
        Vec3 from = player.position().add(-look.x * 0.3, player.getBbHeight() * 0.6, -look.z * 0.3);
        Vec3 to = Vec3.atCenterOf(pos);
        int steps = Math.max(3, (int) (from.distanceTo(to) * 2));
        for (int i = 1; i < steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(COPPER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.POOF, to.x, to.y, to.z, 2, 0.2, 0.2, 0.2, 0.01);
    }

    private void finish(int index) {
        if (done.get(index)) {
            return;
        }
        done.set(index);
        pending--;
        statusDirty = true;
    }

    private void leave(int index, Check why) {
        if (done.get(index)) {
            return;
        }
        switch (why) {
            case ALREADY -> {}
            case UNSUPPORTED -> unsupported++;
            case REFUSED -> refused++;
            default -> inTheWay++;
        }
        finish(index);
    }

    /** What the blocks left still need that none of the sources hold, most first. */
    private void updateMissing(Materials materials) {
        Map<Item, ItemRequirement.StackRequirement> example = new LinkedHashMap<>();
        Map<Item, Integer> need = new LinkedHashMap<>();
        for (int i = done.nextClearBit(0); i < targets.size(); i = done.nextClearBit(i + 1)) {
            Blueprint.Target t = targets.get(i);
            if (t.unsupported()) {
                continue;
            }
            for (ItemRequirement.StackRequirement r : t.requirement().getRequiredItems()) {
                if (r.usage != ItemRequirement.ItemUseType.CONSUME) {
                    continue;
                }
                Item item = r.stack.getItem();
                example.putIfAbsent(item, r);
                need.merge(item, r.stack.getCount(), Integer::sum);
            }
        }
        List<Map.Entry<Item, Integer>> short_ = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : need.entrySet()) {
            int have = materials.count(example.get(e.getKey()), e.getValue());
            if (have < e.getValue()) {
                short_.add(Map.entry(e.getKey(), e.getValue() - have));
            }
        }
        short_.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<ItemStack> items = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (int i = 0; i < short_.size() && i < MISSING_SHOWN; i++) {
            items.add(new ItemStack(short_.get(i).getKey()));
            counts.add(short_.get(i).getValue());
        }
        if (!items.equals(missing) || !counts.equals(missingCounts)) {
            statusDirty = true;
        }
        missing = items;
        missingCounts = counts;
        missingKinds = short_.size();
    }

    private int missingKinds;

    private boolean setState(BuildState s) {
        if (s != state) {
            statusDirty = true;
        }
        state = s;
        return false;
    }

    void sendStatus(ServerPlayer player) {
        statusDirty = false;
        if (!player.connection.hasChannel(BuildStatusPayload.TYPE)) {
            return;
        }
        PacketDistributor.sendToPlayer(
                player,
                new BuildStatusPayload(
                        state.ordinal(),
                        targets.size() - pending,
                        targets.size(),
                        missing,
                        missingCounts,
                        missingKinds));
    }

    /** The chat line when a build ends: what was placed and what was left, and why. */
    Component summary() {
        Component line = Component.translatable("octo_arms_utility.build.summary", placed);
        if (inTheWay > 0) {
            line = line.copy()
                    .append(" ")
                    .append(Component.translatable("octo_arms_utility.build.summary.in_the_way", inTheWay));
        }
        if (unsupported > 0) {
            line = line.copy()
                    .append(" ")
                    .append(Component.translatable("octo_arms_utility.build.summary.unsupported", unsupported));
        }
        if (refused > 0) {
            line = line.copy()
                    .append(" ")
                    .append(Component.translatable("octo_arms_utility.build.summary.refused", refused));
        }
        return line;
    }

    int placed() {
        return placed;
    }
}
