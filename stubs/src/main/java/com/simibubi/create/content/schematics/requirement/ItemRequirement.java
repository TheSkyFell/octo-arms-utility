package com.simibubi.create.content.schematics.requirement;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Stub of Create 6.0.10 (1.21.1). */
public class ItemRequirement {
    public static final ItemRequirement NONE = null;
    public static final ItemRequirement INVALID = null;

    public ItemRequirement(List<StackRequirement> requiredItems) {
        throw new AssertionError("stub");
    }

    public static ItemRequirement of(BlockState state, @Nullable BlockEntity be) {
        throw new AssertionError("stub");
    }

    public boolean isEmpty() {
        throw new AssertionError("stub");
    }

    public boolean isInvalid() {
        throw new AssertionError("stub");
    }

    public List<StackRequirement> getRequiredItems() {
        throw new AssertionError("stub");
    }

    public enum ItemUseType {
        CONSUME, DAMAGE
    }

    public static class StackRequirement {
        public final ItemStack stack;
        public final ItemUseType usage;

        public StackRequirement(ItemStack stack, ItemUseType usage) {
            this.stack = stack;
            this.usage = usage;
        }

        public boolean matches(ItemStack other) {
            throw new AssertionError("stub");
        }
    }
}
