package com.blue.bluesclient.mixins.blockesp;

import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.IBlockStatePalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockStateContainer.class)
public interface BlockStateContainerAccessor {
    @Accessor("palette")
    IBlockStatePalette bluesclient$getPalette();

    @Accessor("storage")
    BitArray bluesclient$getStorage();

    @Accessor("bits")
    int bluesclient$getBits();
}
