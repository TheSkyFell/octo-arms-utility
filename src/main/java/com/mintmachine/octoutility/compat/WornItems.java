package com.mintmachine.octoutility.compat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.List;

/** Items worn in accessory slots: through the Curios API (Curios, or Accessories with its Curios compatibility layer). */
public final class WornItems {
    private static final boolean CURIOS = ModList.get() != null && ModList.get().isLoaded("curios");

    private WornItems() {
    }

    /** The live stacks in the entity's accessory slots (may hold empties); none without Curios. */
    public static List<ItemStack> accessories(LivingEntity entity) {
        return CURIOS ? CuriosWorn.all(entity) : List.of();
    }
}
