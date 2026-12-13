package com.ewanhowell.vanillashadersforsodium.mixin;

import com.ewanhowell.vanillashadersforsodium.SectionFaces;
import com.ewanhowell.vanillashadersforsodium.SectionFacesHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = BuiltSectionMeshParts.class, remap = false)
public class BuiltSectionMeshPartsMixin implements SectionFacesHolder {
  @Unique
  private @Nullable SectionFaces vsfs$faces;

  @Override
  public @Nullable SectionFaces vsfs$faces() {
    return this.vsfs$faces;
  }

  @Override
  public void vsfs$setFaces(@Nullable SectionFaces faces) {
    this.vsfs$faces = faces;
  }
}
