package amigos.wathe.mixin;

import amigos.wathe.client.AmigosClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class SkinMixin {
    @Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true)
    private void amigos$disfraz(CallbackInfoReturnable<SkinTextures> cir) {
        UUID objetivo = AmigosClient.DISFRACES.get(((AbstractClientPlayerEntity) (Object) this).getUuid());
        if (objetivo == null || MinecraftClient.getInstance().getNetworkHandler() == null) return;
        PlayerListEntry entrada = MinecraftClient.getInstance().getNetworkHandler().getPlayerListEntry(objetivo);
        if (entrada != null) cir.setReturnValue(entrada.getSkinTextures());
    }
}
