package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceBuffers;
import com.ewanhowell.vanillashadersforsodium.VanillaTerrain;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortBehavior;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderSectionManager.class, remap = false)
public class RenderSectionManagerMixin {
  @Shadow
  @Final
  private ClientLevel level;

  @Inject(method = "<init>", at = @At("RETURN"))
  private void vsfs$created(ClientLevel level, int renderDistance, SortBehavior sortBehavior, CallbackInfo ci) {
    VanillaTerrain.onSodiumCreated((RenderSectionManager) (Object) this, this.level);
  }

  @Inject(method = "destroy", at = @At("HEAD"))
  private void vsfs$destroyed(CallbackInfo ci) {
    VanillaTerrain.onSodiumDestroyed((RenderSectionManager) (Object) this);
    FaceBuffers.clear();
  }

  @Inject(method = "createRebuildTask", at = @At("HEAD"))
  private void vsfs$rebuild(RenderSection render, int frame, boolean blocking, long chunkCaptureTime, CallbackInfoReturnable<ChunkBuilderMeshingTask> cir) {
    VanillaTerrain.onRebuild(render.getPosition(), blocking);
  }

  @Inject(method = "onSectionRemoved", at = @At("HEAD"))
  private void vsfs$removed(int x, int y, int z, CallbackInfo ci) {
    VanillaTerrain.onSectionRemoved(x, y, z);
  }
}
