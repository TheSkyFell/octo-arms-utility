package com.mintmachine.octoutility.mixin;

import com.mintmachine.octoutility.client.LetGo;
import dev.tentaworks.rig.RigSettings;
import dev.tentaworks.rig.RigState;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Turning the Rig off lets go in midair, instead of setting the wearer down first: see {@link LetGo}. */
@Mixin(targets = "dev.tentaworks.client.RigClient")
abstract class RigClientMixin {
    @Shadow
    private static RigState state;

    @Shadow
    private static int ticks;

    @Shadow
    private static int lastPress;

    @Shadow
    private static int activatedAt;

    @Shadow
    private static void setState(LocalPlayer player, RigState next) {
        throw new AssertionError();
    }

    /** The key, or a double jump while the arms hold the player. */
    @Inject(method = "toggle", at = @At("HEAD"), cancellable = true)
    private static void octoArmsUtility$letGo(
            LocalPlayer player, RigSettings settings, CallbackInfoReturnable<Boolean> cir) {
        if (LetGo.now(state, player)) {
            setState(player, RigState.STOWED);
            cir.setReturnValue(true);
        }
    }

    /** Octo Arms doesn't look at double jumps while it sets the player down or has lost its hold. */
    @Inject(method = "onJumpPress", at = @At("HEAD"), cancellable = true)
    private static void octoArmsUtility$letGoOnDoubleJump(
            LocalPlayer player, RigSettings settings, CallbackInfoReturnable<Boolean> cir) {
        if (state != RigState.SETTING_DOWN && state != RigState.FALLING) {
            return;
        }
        if (ticks - lastPress > 7) {
            return;
        } // RigClient.DOUBLE_JUMP_TICKS
        if (player.getAbilities().mayfly && ticks - activatedAt <= 7) {
            return;
        } // creative: Octo Arms starts to fly
        if (LetGo.now(state, player)) {
            lastPress = -100;
            setState(player, RigState.STOWED);
            cir.setReturnValue(true);
        }
    }
}
