package com.mintmachine.octoutility.client;

import com.mintmachine.octoutility.build.BuildState;
import com.mintmachine.octoutility.network.BuildStatusPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The Schematic Arm's status in the top left corner while a build runs. */
public final class BuildHud {
    private static BuildStatusPayload status = BuildStatusPayload.off();

    private BuildHud() {}

    public static void receive(BuildStatusPayload payload) {
        status = payload;
    }

    public static void reset() {
        status = BuildStatusPayload.off();
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        BuildStatusPayload s = status;
        BuildState state = BuildState.of(s.state());
        Minecraft mc = Minecraft.getInstance();
        if (state == BuildState.OFF || mc.options.hideGui || mc.player == null) {
            return;
        }
        Font font = mc.font;
        int x = 6;
        int y = 6;
        Component title = Component.translatable("octo_arms_utility.hud.title", s.done(), s.total())
                .withStyle(ChatFormatting.GOLD);
        g.drawString(font, title, x, y, 0xFFFFFF, true);
        y += 11;
        ChatFormatting colour =
                switch (state) {
                    case BUILDING, DONE -> ChatFormatting.GREEN;
                    case OUT_OF_REACH, WAITING, HOLD_SCHEMATIC -> ChatFormatting.YELLOW;
                    default -> ChatFormatting.RED;
                };
        g.drawString(font, Component.translatable(state.key()).withStyle(colour), x, y, 0xFFFFFF, true);
        y += 11;
        if (s.missing().isEmpty()) {
            return;
        }
        g.drawString(
                font,
                Component.translatable("octo_arms_utility.hud.missing", s.missingKinds())
                        .withStyle(ChatFormatting.GRAY),
                x,
                y,
                0xFFFFFF,
                true);
        y += 10;
        int ix = x;
        for (int i = 0; i < s.missing().size(); i++) {
            ItemStack item = s.missing().get(i);
            int count = i < s.missingCounts().size() ? s.missingCounts().get(i) : 0;
            g.renderItem(item, ix, y);
            String label = count > 999 ? (count / 1000) + "k" : String.valueOf(count);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, label, ix + 17 - font.width(label), y + 9, 0xFFFFFF, true);
            g.pose().popPose();
            ix += 20;
        }
    }
}
