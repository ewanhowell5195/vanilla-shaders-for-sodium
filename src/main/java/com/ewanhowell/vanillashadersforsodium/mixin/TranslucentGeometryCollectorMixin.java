package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceCapture;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.QuadSplittingMode;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TranslucentGeometryCollector.class, remap = false)
public class TranslucentGeometryCollectorMixin {
  @Shadow
  @Final
  @Mutable
  private QuadSplittingMode quadSplittingMode;

  @Inject(method = "<init>", at = @At("RETURN"))
  private void vsfs$keepQuadsWhole(CallbackInfo ci) {
    if (FaceCapture.enabled()) this.quadSplittingMode = QuadSplittingMode.OFF;
  }
}
