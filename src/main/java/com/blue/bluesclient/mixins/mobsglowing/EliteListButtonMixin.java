package com.blue.bluesclient.mixins.mobsglowing;

import com.blue.bluesclient.config.BCConfig;
import com.blue.bluesclient.feat.entityglowing.EliteGlowScreen;
import com.blue.bluesclient.feat.entityglowing.VillagerGlowScreen;
import fi.dy.masa.malilib.config.options.IConfigStringList;
import fi.dy.masa.malilib.gui.button.ConfigButtonStringList;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ConfigButtonStringList.class, remap = false)
public class EliteListButtonMixin {
    @Shadow @Final private IConfigStringList config;

    @Inject(method = "onMouseClickedImpl", at = @At("HEAD"), cancellable = true)
    private void bluesclient$editEliteList(int x, int y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (config == BCConfig.HighlightEliteMobList || config == BCConfig.HighlightVillagerList) {
            Minecraft mc = Minecraft.getMinecraft();
            mc.displayGuiScreen(config == BCConfig.HighlightVillagerList
                    ? new VillagerGlowScreen(mc.currentScreen) : new EliteGlowScreen(mc.currentScreen));
            cir.setReturnValue(true);
        }
    }
}
