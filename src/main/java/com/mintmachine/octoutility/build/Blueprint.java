package com.mintmachine.octoutility.build;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The blocks of a deployed Create schematic, in world positions, as a Schematicannon would print them: the schematic's
 * rotation and mirror applied, crops at age 0, block entity data cut down to what Create lets survival players copy
 * (Create's schematic processor and {@code BlockHelper.prepareBlockEntityData}). Second halves (door tops, bed heads,
 * piston heads) are left out: placing the first half places them. Brittle blocks (torches, levers...) come last.
 */
public final class Blueprint {
    private static final ResourceLocation BELT = ResourceLocation.fromNamespaceAndPath("create", "belt");

    /** Which deployed schematic a stack is: the same file at the same place, turned the same way. */
    public record Key(String owner, String file, BlockPos anchor, Rotation rotation, Mirror mirror) {
        @Nullable
        public static Key of(ItemStack stack) {
            if (!(stack.getItem() instanceof SchematicItem)) {
                return null;
            }
            if (!Boolean.TRUE.equals(stack.get(AllDataComponents.SCHEMATIC_DEPLOYED))) {
                return null;
            }
            String owner = stack.get(AllDataComponents.SCHEMATIC_OWNER);
            String file = stack.get(AllDataComponents.SCHEMATIC_FILE);
            BlockPos anchor = stack.get(AllDataComponents.SCHEMATIC_ANCHOR);
            if (owner == null || file == null || anchor == null) {
                return null;
            }
            return new Key(
                    owner,
                    file,
                    anchor,
                    stack.getOrDefault(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE),
                    stack.getOrDefault(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE));
        }
    }

    /**
     * One block to place. {@code data} is the block entity data to load after placing (null for none), {@code deferred}
     * a block that hangs on others, {@code unsupported} one only a Schematicannon can place (belts, and blocks Create
     * cannot name an item for).
     */
    public record Target(
            BlockPos pos,
            BlockState state,
            @Nullable CompoundTag data,
            ItemRequirement requirement,
            boolean deferred,
            boolean unsupported) {}

    public enum Problem {
        NOT_DEPLOYED,
        NO_FILE,
        TOO_BIG,
        EMPTY
    }

    public record Loaded(@Nullable Blueprint blueprint, @Nullable Problem problem, int blocks) {}

    public final Key key;
    public final List<Target> targets;

    private Blueprint(Key key, List<Target> targets) {
        this.key = key;
        this.targets = targets;
    }

    /** Read the schematic file the server keeps for this stack (uploaded with Create's Schematic Table). */
    @SuppressWarnings("deprecation") // BlockState.rotate(Rotation), as StructureTemplate.placeInWorld uses it
    public static Loaded load(ServerLevel level, ItemStack stack, int maxBlocks) {
        Key key = Key.of(stack);
        if (key == null) {
            return new Loaded(null, Problem.NOT_DEPLOYED, 0);
        }
        StructureTemplate template = SchematicItem.loadSchematic(level, stack);
        if (template.palettes.isEmpty()) {
            return new Loaded(null, Problem.NO_FILE, 0);
        }
        StructurePlaceSettings settings = SchematicItem.getSettings(stack, true);
        List<StructureTemplate.StructureBlockInfo> raw =
                settings.getRandomPalette(template.palettes, key.anchor()).blocks();
        if (maxBlocks > 0 && raw.size() > maxBlocks) {
            return new Loaded(null, Problem.TOO_BIG, raw.size());
        }

        List<StructureTemplate.StructureBlockInfo> infos =
                StructureTemplate.processBlockInfos(level, key.anchor(), key.anchor(), settings, raw, template);
        StructureTransform transform = new StructureTransform(
                settings.getRotationPivot(), Direction.Axis.Y, settings.getRotation(), settings.getMirror());
        List<Target> targets = new ArrayList<>(infos.size());
        for (StructureTemplate.StructureBlockInfo info : infos) {
            BlockPos pos = info.pos();
            if (level.isOutsideBuildHeight(pos)) {
                continue;
            }
            BlockState state = BlockHelper.setZeroAge(
                    info.state().mirror(settings.getMirror()).rotate(settings.getRotation()));
            if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) {
                continue;
            }
            if (placedByOtherHalf(state)) {
                continue;
            }

            BlockEntity be = null;
            CompoundTag data = null;
            if (info.nbt() != null && state.hasBlockEntity()) {
                try {
                    be = BlockEntity.loadStatic(pos, state, info.nbt(), level.registryAccess());
                    if (be != null) {
                        transform.apply(be);
                        data = BlockHelper.prepareBlockEntityData(level, state, be);
                    }
                } catch (Exception e) {
                    be = null;
                    data = null;
                }
            }
            ItemRequirement requirement;
            try {
                requirement = ItemRequirement.of(state, be);
            } catch (Exception e) {
                requirement = ItemRequirement.INVALID;
            }
            boolean belt = BELT.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            targets.add(new Target(
                    pos.immutable(),
                    state,
                    data,
                    requirement,
                    SchematicPrinter.shouldDeferBlock(state),
                    belt || requirement.isInvalid()));
        }
        if (targets.isEmpty()) {
            return new Loaded(null, Problem.EMPTY, 0);
        }
        targets.sort(ORDER);
        return new Loaded(new Blueprint(key, List.copyOf(targets)), null, targets.size());
    }

    /** Hanging blocks last, then bottom layer first, like a Schematicannon (rows along X, then Z, then up). */
    static final Comparator<Target> ORDER = Comparator.<Target>comparingInt(t -> t.deferred() ? 1 : 0)
            .thenComparingInt(t -> t.pos().getY())
            .thenComparingInt(t -> t.pos().getZ())
            .thenComparingInt(t -> t.pos().getX());

    /** The second half of a two-block block: the first half's placement puts it there (Schematicannon rules). */
    static boolean placedByOtherHalf(BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return true;
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)
                && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) {
            return true;
        }
        return state.getBlock() instanceof PistonHeadBlock;
    }
}
