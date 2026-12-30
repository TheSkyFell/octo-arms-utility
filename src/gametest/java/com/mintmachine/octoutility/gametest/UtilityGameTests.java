package com.mintmachine.octoutility.gametest;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.build.Builder;
import com.mintmachine.octoutility.rig.AirRefill;
import com.mintmachine.octoutility.rig.RigAccess;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.CreatePaths;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.core.Vec3i;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import top.theillusivec4.curios.api.CuriosApi;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** In a real server with Create, Octo Arms, Curios and Sophisticated Backpacks / Air Tank. */
@GameTestHolder(OctoArmsUtility.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UtilityGameTests {
    private static final String OWNER = "oau-test";

    private UtilityGameTests() {}

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A survival player in the test's level (the vanilla mock player is creative, and creative Rigs need no Air). */
    private static ServerPlayer survivalPlayer(GameTestHelper helper, BlockPos relative) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "oau-test-player"), false);
        ServerPlayer player =
                new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return false;
                    }

                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        // As if the client had the same mods: Curios and this mod send it payloads
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL); // a game test server makes new players creative
        BlockPos at = helper.absolutePos(relative);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        Builder.forget(player);
        player.getInventory().clearContent();
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static ItemStack withAir(String id, int air) {
        ItemStack s = new ItemStack(item(id));
        s.set(AllDataComponents.BACKTANK_AIR, air);
        return s;
    }

    /** Runs the refill for one full second of ticks. */
    private static void oneSecondOfRefill(ServerPlayer player) {
        for (int t = 0; t < 20; t++) {
            player.tickCount = t;
            AirRefill.tick(player);
        }
    }

    @GameTest(template = "platform")
    public static void refillTakesAirFromABacktank(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new BlockPos(4, 1, 4));
        ItemStack rig = withAir("tentaworks:copper_tentacle_rig", 0);
        ItemStack tank = withAir("create:copper_backtank", 500);
        player.setItemSlot(EquipmentSlot.CHEST, tank);
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio("back", 0, rig);
        ItemStack worn = RigAccess.worn(player);
        helper.assertTrue(RigAccess.isRig(worn), "the Rig in the Back slot is worn, got " + worn);

        oneSecondOfRefill(player);
        int rigAir = BacktankUtil.getAir(RigAccess.worn(player));
        int tankAir = BacktankUtil.getAir(player.getItemBySlot(EquipmentSlot.CHEST));
        helper.assertTrue(rigAir == 10, "one second moves the per-second limit (10), Rig has " + rigAir);
        helper.assertTrue(tankAir == 490, "the backtank gave 10 (no double count), has " + tankAir);

        // A full Rig takes nothing
        RigAccess.worn(player).set(AllDataComponents.BACKTANK_AIR, BacktankUtil.maxAir(RigAccess.worn(player)));
        oneSecondOfRefill(player);
        helper.assertTrue(
                BacktankUtil.getAir(player.getItemBySlot(EquipmentSlot.CHEST)) == 490, "a full Rig takes no Air");
        leave(helper, player);
        helper.succeed();
    }

    @GameTest(template = "platform", timeoutTicks = 300)
    public static void refillTakesAirFromAWornBackpack(GameTestHelper helper) {
        // Sophisticated Backpacks learns which Curios slots hold backpacks only after the world's first 100 ticks
        helper.runAfterDelay(Math.max(1, 120 - helper.getLevel().getGameTime()), () -> refillFromBackpack(helper));
    }

    private static void refillFromBackpack(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new BlockPos(4, 1, 4));
        ItemStack upgrade = withAir("sophisticatedairtank:pressurized_air_upgrade", 300);
        ItemStack backpack = new ItemStack(item("sophisticatedbackpacks:iron_backpack"));
        IBackpackWrapper wrapper = BackpackWrapper.fromStack(backpack);
        wrapper.setContentsUuid(UUID.randomUUID()); // a backpack gets its storage when first used
        wrapper.getUpgradeHandler().setStackInSlot(0, upgrade);
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio("back", 0, backpack);
        player.setItemSlot(EquipmentSlot.CHEST, withAir("tentaworks:copper_tentacle_rig", 0));
        // Sophisticated Air Tank sets the upgrade's capacity from the backpack on the backpack's tick
        ItemStack worn = CuriosApi.getCuriosInventory(player)
                .orElseThrow()
                .getStacksHandler("back")
                .orElseThrow()
                .getStacks()
                .getStackInSlot(0);
        int before = airInUpgrade(worn);
        helper.assertTrue(before == 300, "the upgrade holds 300, got " + before);
        List<ItemStack> sources = BacktankUtil.getAllWithAir(player);
        helper.assertTrue(!sources.isEmpty(), "Sophisticated Air Tank lists the worn backpack's upgrade");

        oneSecondOfRefill(player);
        int rigAir = BacktankUtil.getAir(player.getItemBySlot(EquipmentSlot.CHEST));
        int after = airInUpgrade(worn);
        helper.assertTrue(rigAir == 10, "the Rig got 10, has " + rigAir);
        helper.assertTrue(after == 290, "the backpack's upgrade kept the change: 290, has " + after);
        leave(helper, player);
        helper.succeed();
    }

    private static int airInUpgrade(ItemStack backpack) {
        ItemStack u = BackpackWrapper.fromStack(backpack).getUpgradeHandler().getStackInSlot(0);
        return u.getOrDefault(AllDataComponents.BACKTANK_AIR, -1);
    }

    @GameTest(template = "platform")
    public static void armFitsAndComesOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack rig = withAir("tentaworks:netherite_tentacle_rig", 123);
        ItemStack arm = new ItemStack(OctoArmsUtility.SCHEMATIC_ARM.get());
        CraftingInput fit = CraftingInput.of(2, 1, List.of(rig, arm));
        Optional<RecipeHolder<CraftingRecipe>> r =
                level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, fit, level);
        helper.assertTrue(r.isPresent(), "Rig + Schematic Arm is a recipe");
        ItemStack fitted = r.get().value().assemble(fit, level.registryAccess());
        helper.assertTrue(RigAccess.hasArm(fitted), "the result has the Arm");
        helper.assertTrue(BacktankUtil.getAir(fitted) == 123, "Air stays with the Rig");

        CraftingInput off = CraftingInput.of(1, 1, List.of(fitted));
        Optional<RecipeHolder<CraftingRecipe>> r2 =
                level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, off, level);
        helper.assertTrue(r2.isPresent(), "a fitted Rig alone is a recipe");
        ItemStack bare = r2.get().value().assemble(off, level.registryAccess());
        helper.assertTrue(RigAccess.isRig(bare) && !RigAccess.hasArm(bare), "the Arm comes off");
        NonNullList<ItemStack> left = r2.get().value().getRemainingItems(off);
        helper.assertTrue(left.get(0).is(OctoArmsUtility.SCHEMATIC_ARM.get()), "the Arm stays in the grid");

        CraftingInput two = CraftingInput.of(2, 1, List.of(fitted, arm));
        helper.assertTrue(
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, two, level)
                        .isEmpty(),
                "no second Arm");
        helper.succeed();
    }

    @GameTest(template = "platform", timeoutTicks = 200)
    public static void armBuildsASchematic(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        // The schematic: a 3x1x3 stone floor at y=1 (relative), a torch on its middle, an oak door on one corner
        BlockPos origin = helper.absolutePos(new BlockPos(3, 1, 3));
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        level.setBlock(origin.offset(1, 1, 1), Blocks.TORCH.defaultBlockState(), 3);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(origin.offset(0, 1, 0), door, 3);
        level.setBlock(origin.offset(0, 2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, origin, new Vec3i(3, 3, 3), false, Blocks.AIR);
        Path dir = CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(OWNER);
        Files.createDirectories(dir);
        NbtIo.writeCompressed(template.save(new CompoundTag()), dir.resolve("oau_test.nbt"));
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        ItemStack schematic = SchematicItem.create(level, "oau_test.nbt", OWNER);
        schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, origin);

        ServerPlayer player = survivalPlayer(helper, new BlockPos(6, 1, 6));
        ItemStack rig = withAir("tentaworks:copper_tentacle_rig", 100);
        rig.set(OctoArmsUtility.FITTED_ARM.get(), true);
        player.setItemSlot(EquipmentSlot.CHEST, rig);
        player.setItemInHand(InteractionHand.MAIN_HAND, schematic);
        player.getInventory().add(new ItemStack(Items.STONE, 9));
        player.getInventory().add(new ItemStack(Items.TORCH, 1));
        player.getInventory().add(new ItemStack(Items.OAK_DOOR, 1));

        Builder.toggle(player);
        // 11 blocks, one every 4 ticks by default; a few spare steps
        for (int i = 0; i < 11 * 4 + 40; i++) {
            Builder.tick(player);
        }

        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.assertTrue(
                        level.getBlockState(origin.offset(x, 0, z)).is(Blocks.STONE), "stone at " + x + ",0," + z);
            }
        }
        helper.assertTrue(level.getBlockState(origin.offset(1, 1, 1)).is(Blocks.TORCH), "the torch, after the floor");
        BlockState lower = level.getBlockState(origin.offset(0, 1, 0));
        BlockState upper = level.getBlockState(origin.offset(0, 2, 0));
        helper.assertTrue(
                lower.is(Blocks.OAK_DOOR) && lower.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER,
                "the door's lower half, got " + lower);
        helper.assertTrue(
                upper.is(Blocks.OAK_DOOR) && upper.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER,
                "the door's upper half, got " + upper);
        helper.assertTrue(player.getInventory().countItem(Items.STONE) == 0, "the stone was used");
        helper.assertTrue(player.getInventory().countItem(Items.TORCH) == 0, "the torch was used");
        helper.assertTrue(player.getInventory().countItem(Items.OAK_DOOR) == 0, "the door was used");
        int air = BacktankUtil.getAir(RigAccess.worn(player));
        helper.assertTrue(air == 100 - 11, "1 Air per block: 89 left, got " + air);
        leave(helper, player);
        helper.succeed();
    }

    @GameTest(template = "platform", timeoutTicks = 200)
    public static void armWaitsForItemsAndLeavesBlocksInTheWay(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(origin, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(origin.east(), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, origin, new Vec3i(2, 1, 1), false, Blocks.AIR);
        Path dir = CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(OWNER);
        Files.createDirectories(dir);
        NbtIo.writeCompressed(template.save(new CompoundTag()), dir.resolve("oau_test2.nbt"));
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(origin.east(), Blocks.COBBLESTONE.defaultBlockState(), 3); // in the way: never broken

        ItemStack schematic = SchematicItem.create(level, "oau_test2.nbt", OWNER);
        schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, origin);
        ServerPlayer player = survivalPlayer(helper, new BlockPos(5, 1, 5));
        ItemStack rig = withAir("tentaworks:copper_tentacle_rig", 100);
        rig.set(OctoArmsUtility.FITTED_ARM.get(), true);
        player.setItemSlot(EquipmentSlot.CHEST, rig);
        player.setItemInHand(InteractionHand.MAIN_HAND, schematic);

        Builder.toggle(player);
        for (int i = 0; i < 40; i++) {
            Builder.tick(player);
        }
        helper.assertTrue(level.getBlockState(origin).isAir(), "no planks yet: nothing placed without items");
        player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 5));
        for (int i = 0; i < 60; i++) {
            Builder.tick(player);
        }
        helper.assertTrue(level.getBlockState(origin).is(Blocks.OAK_PLANKS), "placed once the planks came");
        helper.assertTrue(
                level.getBlockState(origin.east()).is(Blocks.COBBLESTONE), "the cobblestone in the way stays");
        helper.assertTrue(player.getInventory().countItem(Items.OAK_PLANKS) == 4, "one plank used");
        leave(helper, player);
        helper.succeed();
    }
}
