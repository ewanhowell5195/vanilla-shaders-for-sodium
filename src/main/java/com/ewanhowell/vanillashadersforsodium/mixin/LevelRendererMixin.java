package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.VanillaTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
  @Shadow
  @Final
  private LevelRenderState levelRenderState;

  @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 0)
  private ChunkSectionsToRender vsfs$useVanillaTerrain(ChunkSectionsToRender original) {
    CameraRenderState camera = this.levelRenderState.cameraRenderState;
    ChunkSectionsToRender vanilla = VanillaTerrain.prepare(new Matrix4f(camera.viewRotationMatrix), camera.pos, Minecraft.getInstance().gameRenderer.useImprovedTransparency());
    return vanilla != null ? vanilla : original;
  }
}
