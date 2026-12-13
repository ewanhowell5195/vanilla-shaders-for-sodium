package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceCapture;
import com.ewanhowell.vanillashadersforsodium.SectionFacesHolder;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

@Mixin(value = ChunkBuildBuffers.class, remap = false)
public class ChunkBuildBuffersMixin {
  @Inject(method = "createMesh", at = @At("HEAD"))
  private void vsfs$begin(TerrainRenderPass pass, int visibleSlices, boolean forceUnassigned, boolean sliceReordering, CallbackInfoReturnable<BuiltSectionMeshParts> cir) {
    FaceCapture.beginMesh();
  }

  @WrapOperation(method = "createMesh", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;slice()Ljava/nio/ByteBuffer;"))
  private ByteBuffer vsfs$slice(ChunkMeshBufferBuilder builder, Operation<ByteBuffer> original) {
    FaceCapture.sliced(builder);
    return original.call(builder);
  }

  @ModifyReturnValue(method = "createMesh", at = @At("RETURN"))
  private BuiltSectionMeshParts vsfs$attachFaces(BuiltSectionMeshParts mesh) {
    if (mesh != null && FaceCapture.enabled()) ((SectionFacesHolder) mesh).vsfs$setFaces(FaceCapture.endMesh());
    return mesh;
  }
}
