package com.mintmachine.octoutility.client;

import com.mintmachine.octoutility.OctoArmsUtility;
import com.mintmachine.octoutility.compat.WornItems;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import dev.tentaworks.rig.RigState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Turning a Rig off in midair. Octo Arms sets the wearer down to the ground first, and nothing else works until then.
 * With this, the arms let go at once when the wearer has something to fly with; without it they still set the wearer
 * down, and turning the Rig off again on the way lets go. A Rig that lost its hold can be turned off as well.
 */
public final class LetGo {
    /** Worn items that can catch a fall: jetpacks, elytras. */
    public static final TagKey<Item> FLIGHT_GEAR = TagKey.create(Registries.ITEM, OctoArmsUtility.id("flight_gear"));
    /** Create's backtanks, and Create Jetpack's jetpacks. */
    private static final TagKey<Item> RUNS_ON_AIR = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("create", "pressurized_air_sources"));

    public enum Mode {
        WITH_FLIGHT_GEAR,
        ALWAYS,
        NEVER
    }

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Mode> MODE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MODE = b.comment(
                        "Turning the Rig off in midair.",
                        "WITH_FLIGHT_GEAR: the arms let go at once if you wear a jetpack with fuel or air, or an elytra;"
                                + " otherwise they set you down, and turning the Rig off again lets go",
                        "ALWAYS: they let go at once, whatever you wear",
                        "NEVER: Octo Arms' own way, they always set you down first")
                .defineEnum("letGo", Mode.WITH_FLIGHT_GEAR);
        SPEC = b.build();
    }

    private LetGo() {}

    /** Whether turning the Rig off in this state lets go now, instead of what Octo Arms does. */
    public static boolean now(RigState state, Player player) {
        Mode mode = SPEC.isLoaded() ? MODE.get() : MODE.getDefault();
        if (mode == Mode.NEVER) {
            return false;
        }
        return switch (state) {
            case SETTING_DOWN, FALLING -> true;
            case ACTIVE -> !player.onGround() && (mode == Mode.ALWAYS || canFly(player));
            default -> false;
        };
    }

    private static boolean canFly(LivingEntity wearer) {
        for (ItemStack stack : wearer.getArmorSlots()) {
            if (ready(stack)) {
                return true;
            }
        }
        for (ItemStack stack : WornItems.accessories(wearer)) {
            if (ready(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Flight gear that isn't worn out, with air left if it runs on air, and something in each of its tanks if any. */
    private static boolean ready(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(FLIGHT_GEAR)) {
            return false;
        }
        if (stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1) {
            return false;
        }
        if (stack.is(RUNS_ON_AIR) && BacktankUtil.getAir(stack) <= 0) {
            return false;
        }
        IFluidHandlerItem tanks = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (tanks != null) {
            for (int i = 0; i < tanks.getTanks(); i++) {
                if (tanks.getFluidInTank(i).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
