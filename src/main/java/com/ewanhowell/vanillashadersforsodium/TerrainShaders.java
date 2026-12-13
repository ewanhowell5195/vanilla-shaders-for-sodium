package com.ewanhowell.vanillashadersforsodium;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.OverlayedPackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TerrainShaders {
  public static final Logger LOGGER = LoggerFactory.getLogger("Vanilla Shaders for Sodium");
  public static final Identifier SODIUM_SHADER = Identifier.fromNamespaceAndPath("sodium", "blocks/block_layer_opaque");
  public static final BindGroupLayout TERRAIN_UNIFORM = BindGroupLayout.builder().withUniform("TerrainUniform", UniformType.UNIFORM_BUFFER).build();

  private static final Identifier TERRAIN = Identifier.withDefaultNamespace("core/terrain");
  private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*#\\s*include\\s+<(?:minecraft:)?([^:>]+)>");

  private static volatile @Nullable Translation latest;
  private static volatile boolean pendingPackShader;
  private static volatile boolean packShader;
  private static volatile boolean active;
  private static volatile boolean faceBuffer;
  private static volatile boolean dirty;

  private TerrainShaders() {
  }

  public record Translation(ShaderManager.Configs configs, String vertex, String fragment, boolean faceBuffer) {
  }

  public static void prepare(ResourceManager manager, ShaderManager.Configs configs) {
    latest = null;
    pendingPackShader = false;
    String vertex = configs.getShader(TERRAIN, ShaderType.VERTEX);
    String fragment = configs.getShader(TERRAIN, ShaderType.FRAGMENT);
    if (vertex == null || fragment == null) throw new IllegalStateException("No core/terrain shader source loaded");
    List<String> packs = Stream.of(externalPack(manager, "shaders/core/terrain.vsh"), externalPack(manager, "shaders/core/terrain.fsh")).filter(Objects::nonNull).distinct().toList();
    List<String> includes = INCLUDE.matcher(vertex + "\n" + fragment).results().map(e -> e.group(1)).distinct().filter(e -> externalPack(manager, "shaders/include/" + e) != null).toList();
    if (packs.isEmpty() && includes.isEmpty()) return;
    pendingPackShader = true;
    LOGGER.info("Found a resource pack terrain shader, packs {}, includes {}", packs, includes);
    try {
      String inlined = inlineIncludes(manager, vertex, new HashSet<>());
      boolean buffer = GlslTranslator.readsVertexBuffer(inlined);
      latest = new Translation(configs, GlslTranslator.vertex(inlined, buffer), GlslTranslator.fragment(fragment), buffer);
    } catch (IllegalArgumentException e) {
      LOGGER.error("Could not translate the resource pack terrain shader", e);
    }
  }

  public static void apply() {
    packShader = pendingPackShader;
    active = latest != null;
    faceBuffer = latest != null && latest.faceBuffer();
    dirty = true;
  }

  public static boolean usesFaceBuffer() {
    return faceBuffer && isActive();
  }

  public static void markDirty() {
    dirty = true;
  }

  public static boolean wantsVanillaTerrain() {
    return packShader && ModConfig.mode() == TerrainMode.EXACT;
  }

  public static void fail(RuntimeException e) {
    LOGGER.error("The translated terrain shader failed to compile, using Sodium's shader instead", e);
    latest = null;
    active = false;
    faceBuffer = false;
    dirty = true;
  }

  public static boolean isActive() {
    return active && ModConfig.mode() == TerrainMode.FAST;
  }

  public static boolean takeDirty() {
    boolean was = dirty;
    dirty = false;
    return was;
  }

  public static @Nullable String source(ShaderManager.Configs configs, Identifier id, ShaderType type) {
    Translation translation = latest;
    if (translation == null || translation.configs() != configs || !id.equals(SODIUM_SHADER) || ModConfig.mode() != TerrainMode.FAST) return null;
    return switch (type) {
      case VERTEX -> translation.vertex();
      case FRAGMENT -> translation.fragment();
      default -> null;
    };
  }

  private static String inlineIncludes(ResourceManager manager, String source, Set<String> seen) {
    Matcher matcher = INCLUDE.matcher(source);
    StringBuilder out = new StringBuilder();
    while (matcher.find()) {
      String path = matcher.group(1);
      String replacement = matcher.group();
      if (externalPack(manager, "shaders/include/" + path) != null) {
        replacement = seen.add(path) ? "\n" + inlineIncludes(manager, readInclude(manager, path), seen) + "\n" : "\n";
      }
      matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
    }
    matcher.appendTail(out);
    return out.toString();
  }

  private static String readInclude(ResourceManager manager, String path) {
    try (BufferedReader reader = manager.getResourceOrThrow(Identifier.withDefaultNamespace("shaders/include/" + path)).openAsReader()) {
      return reader.lines().collect(Collectors.joining("\n"));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static @Nullable String externalPack(ResourceManager manager, String path) {
    return manager.getResource(Identifier.withDefaultNamespace(path)).map(Resource::source).filter(e -> e instanceof PathPackResources || e instanceof FilePackResources || e instanceof OverlayedPackResources).map(PackResources::packId).orElse(null);
  }
}
