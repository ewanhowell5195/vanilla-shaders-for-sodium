package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceBuffers;
import com.ewanhowell.vanillashadersforsodium.FaceCapture;
import com.ewanhowell.vanillashadersforsodium.SectionFacesHolder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RenderRegionManager.class, remap = false)
public class RenderRegionManagerMixin {
  @WrapOperation(method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;Lnet/caffeinemc/mods/sodium/client/render/chunk/UniformBufferManager;)V", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;getMesh(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/render/chunk/data/BuiltSectionMeshParts;"))
  private BuiltSectionMeshParts vsfs$storeFaces(ChunkBuildOutput output, TerrainRenderPass pass, Operation<BuiltSectionMeshParts> original, @Local(argsOnly = true) RenderRegion region) {
    BuiltSectionMeshParts mesh = original.call(output, pass);
    if (FaceCapture.enabled()) FaceBuffers.set(region, output.section.getSectionIndex(), pass, mesh == null ? null : ((SectionFacesHolder) mesh).vsfs$faces());
    return mesh;
  }
}
