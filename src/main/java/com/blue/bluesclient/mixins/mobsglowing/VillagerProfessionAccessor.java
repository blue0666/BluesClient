package com.blue.bluesclient.mixins.mobsglowing;

import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerCareer;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = VillagerProfession.class, remap = false)
public interface VillagerProfessionAccessor {
    @Accessor("careers")
    List<VillagerCareer> bluesclient$getCareers();
}
