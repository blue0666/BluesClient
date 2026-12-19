package com.blue.bluesclient.mixins.damagepipeline;

import com.blue.bluesclient.event.forge.damagepipeline.DamageTrace;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.IEventListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EventBus.class, remap = false)
public abstract class EventBusTraceMixin {
    private static boolean blues$tracked(Event e) {
        if (e instanceof LivingDamageEvent || e instanceof LivingHurtEvent || e instanceof LivingAttackEvent)
            return DamageTrace.targets(((LivingEvent) e).getEntityLiving());
        if (e instanceof AttackEntityEvent) return DamageTrace.targets(((AttackEntityEvent) e).getTarget());
        return e instanceof CriticalHitEvent && DamageTrace.targets(((CriticalHitEvent) e).getTarget());
    }

    private static float blues$amount(Event event) {
        if (event instanceof LivingHurtEvent) return ((LivingHurtEvent) event).getAmount();
        if (event instanceof LivingDamageEvent) return ((LivingDamageEvent) event).getAmount();
        return ((CriticalHitEvent) event).getDamageModifier();
    }

    @Inject(method = "post", at = @At("HEAD"))
    private void blues$critical(Event event, CallbackInfoReturnable<Boolean> ci) {
        if (event instanceof CriticalHitEvent && DamageTrace.targets(((CriticalHitEvent) event).getTarget())) {
            DamageTrace.report().critical(event.getClass().getSimpleName());
        }
    }

    @ModifyReturnValue(method = "post", at = @At("RETURN"))
    private boolean blues$cancelled(boolean cancelled, Event event) {
        if (cancelled && event instanceof AttackEntityEvent
                && DamageTrace.targets(((AttackEntityEvent) event).getTarget())) {
            DamageTrace.report().rejected(event.getClass().getSimpleName());
        }
        return cancelled;
    }

    @WrapOperation(method = "post", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/common/eventhandler/IEventListener;invoke(Lnet/minecraftforge/fml/common/eventhandler/Event;)V"))
    private void blues$listener(IEventListener listener, Event event, Operation<Void> original) {
        if (!DamageTrace.active() || !blues$tracked(event)) {
            original.call(listener, event);
            return;
        }
        boolean hasAmount = !(event instanceof LivingAttackEvent || event instanceof AttackEntityEvent);
        float before = hasAmount ? blues$amount(event) : 0F;
        boolean cancelled = event.isCanceled();
        Event.Result result = event.getResult();
        Object previous = DamageTrace.swapListener(listener);
        try {
            original.call(listener, event);
        } finally {
            DamageTrace.swapListener(previous);
        }
        if (!hasAmount) return;
        float after = blues$amount(event);
        if (before == after && cancelled == event.isCanceled() && result == event.getResult()) return;
        String from = DamageTrace.number(before);
        String to = DamageTrace.number(after);
        if (event instanceof CriticalHitEvent) {
            from += " " + result;
            to += " " + event.getResult();
        }
        DamageTrace.line(DamageTrace.label(listener) + "：" + from + (cancelled ? " canceled" : "")
                + "->" + to + (event.isCanceled() ? " canceled" : ""));
    }
}
