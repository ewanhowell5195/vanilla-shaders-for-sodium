package com.ewanhowell.vanillashadersforsodium.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.caffeinemc.mods.sodium.client.checks.ResourcePackScanner;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ResourcePackScanner.class, remap = false)
public class ResourcePackScannerMixin {
  @Unique
  private static final Set<String> HANDLED = Set.of("terrain.vsh", "terrain.fsh", "light.glsl", "fog.glsl");

  @WrapOperation(method = "scanResources", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/PackResources;listResources(Lnet/minecraft/server/packs/PackType;Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/server/packs/PackResources$ResourceOutput;)V"))
  private static void vsfs$skipHandledShaders(PackResources pack, PackType type, String namespace, String directory, PackResources.ResourceOutput output, Operation<Void> original) {
    original.call(pack, type, namespace, directory, (PackResources.ResourceOutput) (id, supplier) -> {
      String path = id.getPath();
      if (!HANDLED.contains(path.substring(path.lastIndexOf('/') + 1))) output.accept(id, supplier);
    });
  }
}
