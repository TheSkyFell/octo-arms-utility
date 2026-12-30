package com.mintmachine.octoutility;

import com.mintmachine.octoutility.build.Builder;
import com.mintmachine.octoutility.network.BuildStatusPayload;
import com.mintmachine.octoutility.network.ToggleBuildPayload;
import com.mintmachine.octoutility.rig.AirRefill;
import com.mintmachine.octoutility.rig.FitModuleRecipe;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Octo Arms Utility: three things for Create: Octo Arms' Tentacle Rigs.
 * <ul>
 *   <li>Air refill: a worn Rig takes Air from the player's other Create air sources (backtanks, Sophisticated Air Tank
 *   backpacks), about once a second.</li>
 *   <li>Schematic Arm: a module fitted to a Rig; with a deployed Create schematic in the main hand, a key starts the
 *   Rig building it, block by block, from the player's inventory and backpacks (nearby containers by config).</li>
 *   <li>Letting go: turning the Rig off in midair lets go at once with a jetpack or an elytra on (client side).</li>
 * </ul>
 */
@Mod(OctoArmsUtility.MOD_ID)
public final class OctoArmsUtility {
    public static final String MOD_ID = "octo_arms_utility";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);

    public static final DeferredItem<Item> SCHEMATIC_ARM = ITEMS.registerSimpleItem(
            "schematic_arm", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** On a Rig stack: a Schematic Arm is fitted. Saved and sent to clients (tooltip). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FITTED_ARM =
            COMPONENTS.registerComponentType(
                    "schematic_arm", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<FitModuleRecipe>>
            FIT_MODULE = SERIALIZERS.register(
                    "fit_module", () -> new SimpleCraftingRecipeSerializer<>(FitModuleRecipe::new));

    public OctoArmsUtility(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, UtilityConfig.SPEC);
        modBus.addListener(OctoArmsUtility::payloads);
        modBus.addListener(OctoArmsUtility::creativeTab);

        NeoForge.EVENT_BUS.addListener(OctoArmsUtility::playerTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> Builder.forget(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(
                (PlayerEvent.PlayerChangedDimensionEvent e) -> Builder.stop(e.getEntity(), "dimension"));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> Builder.clear());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ToggleBuildPayload.TYPE, ToggleBuildPayload.STREAM_CODEC, ToggleBuildPayload::handle);
        registrar.playToClient(BuildStatusPayload.TYPE, BuildStatusPayload.STREAM_CODEC, BuildStatusPayload::handle);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(SCHEMATIC_ARM.get());
        }
    }

    private static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        AirRefill.tick(player);
        Builder.tick(player);
    }
}
