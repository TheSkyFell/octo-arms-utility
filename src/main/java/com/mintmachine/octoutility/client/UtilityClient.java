package com.mintmachine.octoutility.client;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.network.ToggleBuildPayload;
import com.mintmachine.octoutility.rig.RigAccess;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Client side: the Build key, the HUD, tooltips, the setting for letting go ({@link LetGo}). */
@Mod(value = OctoArmsUtility.MOD_ID, dist = Dist.CLIENT)
public final class UtilityClient {
    /** Ctrl + B by default (free in Create: Mint & Machine). */
    public static final KeyMapping BUILD = new KeyMapping(
            "key.octo_arms_utility.build",
            KeyConflictContext.IN_GAME,
            KeyModifier.CONTROL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.octo_arms_utility");

    public UtilityClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, LetGo.SPEC);
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(BUILD));
        modBus.addListener(
                (RegisterGuiLayersEvent e) -> e.registerAboveAll(OctoArmsUtility.id("build_status"), BuildHud::render));
        NeoForge.EVENT_BUS.addListener(UtilityClient::clientTick);
        NeoForge.EVENT_BUS.addListener(UtilityClient::tooltip);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> BuildHud.reset());
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (BUILD.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                PacketDistributor.sendToServer(new ToggleBuildPayload());
            }
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (stack.is(OctoArmsUtility.SCHEMATIC_ARM.get())) {
            lines.add(Component.translatable("item.octo_arms_utility.schematic_arm.tooltip.fit")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(
                            "item.octo_arms_utility.schematic_arm.tooltip.use", BUILD.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GRAY));
        } else if (RigAccess.hasArm(stack)) {
            lines.add(
                    Component.translatable("item.octo_arms_utility.rig.fitted").withStyle(ChatFormatting.GOLD));
        }
    }
}
