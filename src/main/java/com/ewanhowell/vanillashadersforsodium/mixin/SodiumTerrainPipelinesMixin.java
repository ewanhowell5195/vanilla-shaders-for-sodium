package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.TerrainShaders;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Map;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderCompilationParameters;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SodiumTerrainPipelines.class, remap = false)
public class SodiumTerrainPipelinesMixin {
  @Shadow
  @Final
  private static Map<ShaderCompilationParameters, RenderPipeline> programs;

  @Inject(method = "compileProgram", at = @At("HEAD"))
  private static void vsfs$clearPrograms(ShaderCompilationParameters parameters, CallbackInfoReturnable<RenderPipeline> cir) {
    if (TerrainShaders.takeDirty()) programs.clear();
  }

  @WrapOperation(method = "createShader", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;build()Lcom/mojang/blaze3d/pipeline/RenderPipeline;"))
  private static RenderPipeline vsfs$addVanillaUniforms(RenderPipeline.Builder builder, Operation<RenderPipeline> original) {
    if (TerrainShaders.isActive()) {
      builder.withBindGroupLayout(BindGroupLayouts.GLOBALS).withBindGroupLayout(BindGroupLayouts.FOG).withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(TerrainShaders.usesFaceBuffer() ? BindGroupLayouts.TERRAIN_INFO : TerrainShaders.TERRAIN_UNIFORM);
    }
    return original.call(builder);
  }
}
