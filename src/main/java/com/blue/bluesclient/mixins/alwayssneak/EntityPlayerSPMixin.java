package com.blue.bluesclient.mixins.alwayssneak;

import com.blue.bluesclient.ModReference;
import com.blue.bluesclient.config.BCConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.MovementInput;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerSP.class)
public class EntityPlayerSPMixin {
    @Redirect(
            method = "onLivingUpdate",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/util/MovementInput;sneak:Z",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 1
            )
    )
    private boolean bluesFlightDescendByRealKey(MovementInput input) {
        if (BCConfig.AlwaysSneak.getBooleanValue()) {
            return Minecraft.getMinecraft().gameSettings.keyBindSneak.isKeyDown();
        }
        return input.sneak;
    }

    // Aqua Acrobatics slows horizontal input just before this write, ahead of vanilla's flight compensation.
    @Inject(
            method = "onLivingUpdate",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/entity/EntityPlayerSP;wasFallFlying:Z",
                    opcode = Opcodes.PUTFIELD,
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void bluesRestoreSneakFlyingSpeed(CallbackInfo ci) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (!player.capabilities.isFlying || !player.movementInput.sneak) return;
        if (Minecraft.getMinecraft().getRenderViewEntity() != player) return;
        if (!ModReference.hasMod("aquaacrobatics")) return;

        player.movementInput.moveStrafe = (float) (player.movementInput.moveStrafe / 0.3D);
        player.movementInput.moveForward = (float) (player.movementInput.moveForward / 0.3D);
    }
}
