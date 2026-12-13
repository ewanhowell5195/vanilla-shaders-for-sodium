package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.TerrainShaders;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.class)
public class ShaderManagerMixin {
  @Inject(method = "loadConfigs", at = @At("RETURN"))
  private static void vsfs$prepare(ResourceManager manager, CallbackInfoReturnable<ShaderManager.Configs> cir) {
    TerrainShaders.prepare(manager, cir.getReturnValue());
  }

  @Inject(method = "apply", at = @At("HEAD"))
  private void vsfs$apply(CallbackInfo ci) {
    TerrainShaders.apply();
  }
}
