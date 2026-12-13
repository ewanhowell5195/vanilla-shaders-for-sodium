package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceBuffers;
import com.ewanhowell.vanillashadersforsodium.TerrainShaders;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class DefaultChunkRendererMixin extends ShaderChunkRenderer {
  private DefaultChunkRendererMixin(ChunkVertexType vertexType) {
    super(vertexType);
  }

  @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
  private CompiledRenderPipeline vsfs$fallBackOnCompileFailure(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Operation<CompiledRenderPipeline> original, ChunkRenderMatrices matrices, ChunkRenderListIterable renderLists, TerrainRenderPass renderPass, CameraTransform camera, FogParameters parameters, boolean indexedRenderingEnabled, RenderPass pass, GpuBufferSlice uniformData, GpuBuffer sectionTimeInfo, @Nullable OitStage stage, boolean hasWaterMask) {
    if (!TerrainShaders.isActive()) return original.call(pipeline, subpass);
    try {
      return original.call(pipeline, subpass);
    } catch (IllegalStateException e) {
      TerrainShaders.fail(e);
      this.begin(renderPass, stage, hasWaterMask);
      return original.call(this.activeProgram, subpass);
    }
  }

  @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setUniform(Ljava/lang/String;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V", shift = At.Shift.AFTER))
  private void vsfs$bindVanillaUniforms(ChunkRenderMatrices matrices, ChunkRenderListIterable renderLists, TerrainRenderPass renderPass, CameraTransform camera, FogParameters parameters, boolean indexedRenderingEnabled, RenderPass pass, GpuBufferSlice uniformData, GpuBuffer sectionTimeInfo, @Nullable OitStage stage, boolean hasWaterMask, CallbackInfo ci) {
    if (!TerrainShaders.isActive()) return;
    RenderSystem.bindDefaultUniforms(pass);
    GpuTextureView atlas = renderPass.getAtlas();
    pass.setUniform("TerrainUniform", RenderSystem.getDynamicUniforms().writeTerrainTransform(matrices.modelView(), atlas.getWidth(0), atlas.getHeight(0)));
  }

  @Inject(method = "prepare", at = @At("TAIL"))
  private void vsfs$prepareFaceBuffers(ChunkRenderListIterable renderLists, CameraTransform cameraTransform, boolean indexedRenderingEnabled, CallbackInfo ci) {
    FaceBuffers.prepare(renderLists);
  }

  @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/gpu/device/batch/MultiDrawBatch;draw(Lnet/caffeinemc/mods/sodium/client/gpu/device/context/DrawContext;)V"))
  private void vsfs$bindFaceBuffer(ChunkRenderMatrices matrices, ChunkRenderListIterable renderLists, TerrainRenderPass renderPass, CameraTransform camera, FogParameters parameters, boolean indexedRenderingEnabled, RenderPass pass, GpuBufferSlice uniformData, GpuBuffer sectionTimeInfo, @Nullable OitStage stage, boolean hasWaterMask, CallbackInfo ci, @Local RenderRegion region) {
    if (TerrainShaders.usesFaceBuffer()) FaceBuffers.bind(pass, region, renderPass);
  }
}
