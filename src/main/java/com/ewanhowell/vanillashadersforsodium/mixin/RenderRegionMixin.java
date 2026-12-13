package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderRegion.class, remap = false)
public class RenderRegionMixin {
  @Inject(method = "removeSection", at = @At("HEAD"))
  private void vsfs$removeSection(RenderSection section, CallbackInfo ci) {
    FaceBuffers.remove((RenderRegion) (Object) this, section.getSectionIndex());
  }

  @Inject(method = "delete", at = @At("HEAD"))
  private void vsfs$delete(CallbackInfo ci) {
    FaceBuffers.removeRegion((RenderRegion) (Object) this);
  }
}
