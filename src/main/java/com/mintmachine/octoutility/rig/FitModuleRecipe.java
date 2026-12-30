package com.mintmachine.octoutility.rig;

import com.mintmachine.octoutility.OctoArmsUtility;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Crafting grid, any shape: a Tentacle Rig and a Schematic Arm give the Rig with the Arm fitted (Air, enchantments and
 * Rig Settings stay). A Rig with an Arm, alone, gives the Rig back without it and leaves the Arm in the grid.
 */
public class FitModuleRecipe extends CustomRecipe {
    public FitModuleRecipe(CraftingBookCategory category) {
        super(category);
    }

    /**
     * What the grid holds: the Rig's slot, and whether this fits or takes off an Arm; null when it is no such recipe.
     */
    record Match(int rigSlot, boolean fit) {}

    static Match match(CraftingInput input) {
        int rig = -1;
        int arms = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (RigAccess.isRig(s)) {
                if (rig >= 0) {
                    return null;
                }
                rig = i;
            } else if (s.is(OctoArmsUtility.SCHEMATIC_ARM.get())) {
                arms++;
            } else {
                return null;
            }
        }
        if (rig < 0 || arms > 1) {
            return null;
        }
        boolean fitted = RigAccess.hasArm(input.getItem(rig));
        if (arms == 1) {
            return fitted ? null : new Match(rig, true);
        }
        return fitted ? new Match(rig, false) : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return match(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Match m = match(input);
        if (m == null) {
            return ItemStack.EMPTY;
        }
        ItemStack out = input.getItem(m.rigSlot()).copyWithCount(1);
        if (m.fit()) {
            out.set(OctoArmsUtility.FITTED_ARM.get(), true);
        } else {
            out.remove(OctoArmsUtility.FITTED_ARM.get());
        }
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = super.getRemainingItems(input);
        Match m = match(input);
        if (m != null && !m.fit()) {
            left.set(m.rigSlot(), new ItemStack(OctoArmsUtility.SCHEMATIC_ARM.get()));
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return OctoArmsUtility.FIT_MODULE.get();
    }
}
