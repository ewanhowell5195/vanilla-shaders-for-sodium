package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.FaceCapture;
import com.ewanhowell.vanillashadersforsodium.QuadRecords;
import com.ewanhowell.vanillashadersforsodium.QuadRecordsHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChunkMeshBufferBuilder.class, remap = false)
public class ChunkMeshBufferBuilderMixin implements QuadRecordsHolder {
  @Unique
  private final QuadRecords vsfs$records = new QuadRecords();

  @Override
  public QuadRecords vsfs$records() {
    return this.vsfs$records;
  }

  @Inject(method = "start", at = @At("HEAD"))
  private void vsfs$clear(int sectionIndex, CallbackInfo ci) {
    this.vsfs$records.clear();
  }

  @Inject(method = "push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V", at = @At("HEAD"))
  private void vsfs$record(ChunkVertexEncoder.Vertex[] vertices, int materialBits, CallbackInfo ci) {
    if (FaceCapture.enabled()) FaceCapture.record(this.vsfs$records, vertices);
  }
}
