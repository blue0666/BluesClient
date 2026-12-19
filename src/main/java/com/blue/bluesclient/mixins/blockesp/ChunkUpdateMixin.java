package com.blue.bluesclient.mixins.blockesp;

import com.blue.bluesclient.feat.blockesp.BlockEspScanner;
import net.minecraft.block.state.IBlockState;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Chunk.class)
public abstract class ChunkUpdateMixin {
    // Client ChunkEvent.Load fires before the packet has populated the sections.
    @Inject(method = "read", at = @At("RETURN"))
    private void bluesclient$onChunkRead(PacketBuffer data, int mask, boolean full, CallbackInfo ci) {
        BlockEspScanner.onChunkData((Chunk) (Object) this, mask, full);
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void bluesclient$onBlockChange(BlockPos pos, IBlockState state, CallbackInfoReturnable<IBlockState> cir) {
        if (cir.getReturnValue() == null) return;
        Chunk chunk = (Chunk) (Object) this;
        if (chunk.getWorld().isRemote) BlockEspScanner.onBlockChange(chunk, pos, state);
    }
}
