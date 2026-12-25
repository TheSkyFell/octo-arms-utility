package dev.tentaworks.rig;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Stub of Create: Octo Arms 1.8.0 (1.21.1). */
public record WornRig(ItemStack stack, @Nullable RigSlot slot) {
    public static WornRig of(LivingEntity entity) {
        throw new AssertionError("stub");
    }
}
