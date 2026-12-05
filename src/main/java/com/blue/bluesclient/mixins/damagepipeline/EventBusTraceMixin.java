package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.*;
@Mixin(value = EventBus.class, remap = false)
public abstract class EventBusTraceMixin {
    private static boolean tracked(Event e) {
        return e instanceof LivingDamageEvent || e instanceof LivingHurtEvent || e instanceof LivingAttackEvent
                || e instanceof AttackEntityEvent || e instanceof CriticalHitEvent;
    }
    private static String snapshot(Event e) {
        String value = "";
        if (e instanceof LivingHurtEvent) value = DamageTrace.number(((LivingHurtEvent)e).getAmount());
        if (e instanceof LivingDamageEvent) value = DamageTrace.number(((LivingDamageEvent)e).getAmount());
        if (e instanceof LivingAttackEvent) value += DamageTrace.number(((LivingAttackEvent)e).getAmount());
        if (e instanceof CriticalHitEvent) value += DamageTrace.number(((CriticalHitEvent)e).getDamageModifier()) + " " + e.getResult();
        return value + (e.isCancelable() && e.isCanceled() ? " canceled" : value.isEmpty() ? "active" : "");
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "post", at = @At("HEAD"))
    private void blues$section(Event event, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci) {
        if (DamageTrace.active() && tracked(event)) {
            String name = event.getClass().getSimpleName();
            DamageTrace.section(name);
        }
    }

    @WrapOperation(method = "post", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/common/eventhandler/IEventListener;invoke(Lnet/minecraftforge/fml/common/eventhandler/Event;)V"))
    private void blues$listener(IEventListener listener, Event event, Operation<Void> original) {
        if (!DamageTrace.active() || !tracked(event)) {
            original.call(listener, event);
            return;
        }
        String before = snapshot(event);
        Object previous = DamageTrace.swapListener(listener);
        try {
            original.call(listener, event);
        } finally {
            DamageTrace.swapListener(previous);
        }
        String after = snapshot(event);
        if (!(event instanceof LivingAttackEvent) && !before.equals(after)) DamageTrace.line(DamageTrace.label(listener) + "：" + before + "->" + after);
    }
}
