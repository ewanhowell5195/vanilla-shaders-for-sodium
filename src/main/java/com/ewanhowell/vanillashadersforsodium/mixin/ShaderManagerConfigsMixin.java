package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.TerrainShaders;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderManager.Configs.class)
public class ShaderManagerConfigsMixin {
  @Inject(method = "getShader", at = @At("HEAD"), cancellable = true)
  private void vsfs$getShader(Identifier id, ShaderType type, CallbackInfoReturnable<String> cir) {
    String source = TerrainShaders.source((ShaderManager.Configs) (Object) this, id, type);
    if (source != null) cir.setReturnValue(source);
  }
}
