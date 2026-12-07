package com.example.pixhack.mixin;

import com.example.pixhack.PixHackClient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class AbstractBlockStateMixin {
    @Shadow
    public abstract Block getBlock();

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void pixhack$hideNonXrayBlocks(CallbackInfoReturnable<RenderShape> cir) {
        if (!PixHackClient.areCheatsBlocked() && PixHackClient.isPremiumUnlocked && PixHackClient.visualXrayEnabled && !PixHackClient.isXrayVisibleBlock(this.getBlock())) {
            cir.setReturnValue(RenderShape.INVISIBLE);
        }
    }

    @Inject(method = "canOcclude", at = @At("HEAD"), cancellable = true)
    private void pixhack$disableFaceCulling(CallbackInfoReturnable<Boolean> cir) {
        if (!PixHackClient.areCheatsBlocked() && PixHackClient.isPremiumUnlocked && PixHackClient.visualXrayEnabled && !PixHackClient.isXrayVisibleBlock(this.getBlock())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getLightEmission", at = @At("HEAD"), cancellable = true)
    private void pixhack$brightenXrayBlocks(CallbackInfoReturnable<Integer> cir) {
        if (!PixHackClient.areCheatsBlocked() && PixHackClient.isPremiumUnlocked && PixHackClient.visualXrayEnabled && PixHackClient.isXrayVisibleBlock(this.getBlock())) {
            cir.setReturnValue(15);
        }
    }
}
