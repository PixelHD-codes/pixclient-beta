package com.example.pixclient.mixin;

import com.example.pixclient.PixClientMod;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void pixclient$cancelMovePacketsInFreecam(Packet<?> packet, CallbackInfo ci) {
        if (PixClientMod.freecamEnabled && packet instanceof ServerboundMovePlayerPacket) {
            ci.cancel();
        }
    }
}
