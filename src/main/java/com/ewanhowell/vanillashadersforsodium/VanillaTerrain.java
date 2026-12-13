package com.ewanhowell.vanillashadersforsodium;

import com.ewanhowell.vanillashadersforsodium.mixin.SectionRenderDispatcherAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.caffeinemc.mods.sodium.client.render.chunk.LocalSectionIndex;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.util.iterator.ByteIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.SectionBufferBuilderPool;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;

public final class VanillaTerrain {
  private static final double NEARBY_DISTANCE_SQR = 32.0 * 32.0;

  private static @Nullable VanillaTerrain instance;
  private static @Nullable RenderSectionManager sodium;
  private static @Nullable ClientLevel sodiumLevel;

  private final ClientLevel level;
  private final SectionRenderDispatcher dispatcher;
  private final SectionBufferBuilderPool bufferPool;
  private final Long2ObjectOpenHashMap<SectionRenderDispatcher.RenderSection> sections = new Long2ObjectOpenHashMap<>();
  private final List<SectionRenderDispatcher.RenderSection> visible = new ArrayList<>();
  private final List<SectionRenderDispatcher.RenderSection> nearby = new ArrayList<>();
  private @Nullable RenderRegionCache regionCache;
  private @Nullable BlockPos lastSortBlockPos;
  private int resortIndex;

  private VanillaTerrain(ClientLevel level) {
    Minecraft minecraft = Minecraft.getInstance();
    this.level = level;
    SectionCompiler compiler = new SectionCompiler(minecraft.options.ambientOcclusion().get(), minecraft.options.cutoutLeaves().get(), minecraft.getModelManager().getBlockStateModelSet(), minecraft.getModelManager().getFluidStateModelSet(), minecraft.getBlockColors());
    this.dispatcher = new SectionRenderDispatcher(Util.backgroundExecutor(), minecraft.gameRenderer.renderBuffers(), compiler, section -> {
    });
    this.bufferPool = SectionBufferBuilderPool.allocate(Runtime.getRuntime().availableProcessors());
    ((SectionRenderDispatcherAccessor) this.dispatcher).vsfs$setBufferPool(this.bufferPool);
  }

  public static void onSodiumCreated(RenderSectionManager manager, ClientLevel level) {
    close();
    sodium = manager;
    sodiumLevel = level;
  }

  public static void onSodiumDestroyed(RenderSectionManager manager) {
    if (sodium != manager) return;
    close();
    sodium = null;
    sodiumLevel = null;
  }

  public static void onRebuild(SectionPos pos, boolean blocking) {
    VanillaTerrain terrain = instance;
    if (terrain != null) terrain.compile(pos.asLong(), blocking);
  }

  public static void onSectionRemoved(int x, int y, int z) {
    VanillaTerrain terrain = instance;
    if (terrain == null) return;
    SectionRenderDispatcher.RenderSection section = terrain.sections.remove(SectionPos.asLong(x, y, z));
    if (section != null) section.reset();
  }

  public static @Nullable ChunkSectionsToRender prepare(Matrix4fc modelView, Vec3 camera, boolean improvedTransparency) {
    if (!TerrainShaders.wantsVanillaTerrain() || sodium == null || sodiumLevel == null) {
      close();
      return null;
    }
    if (instance == null) instance = new VanillaTerrain(sodiumLevel);
    return instance.build(sodium, modelView, camera, improvedTransparency);
  }

  public static void close() {
    VanillaTerrain terrain = instance;
    if (terrain == null) return;
    instance = null;
    terrain.sections.values().forEach(SectionRenderDispatcher.RenderSection::reset);
    terrain.sections.clear();
    terrain.dispatcher.dispose();
    terrain.bufferPool.close();
  }

  private void compile(long node, boolean blocking) {
    SectionRenderDispatcher.RenderSection section = this.sections.computeIfAbsent(node, e -> this.dispatcher.new RenderSection(0, e));
    if (this.regionCache == null) this.regionCache = new RenderRegionCache();
    if (blocking) {
      section.compileSync(this.regionCache.createRegion(this.level, node));
    } else {
      section.compileAsync(this.regionCache.createRegion(this.level, node));
    }
  }

  private ChunkSectionsToRender build(RenderSectionManager manager, Matrix4fc modelView, Vec3 camera, boolean improvedTransparency) {
    this.regionCache = null;
    this.dispatcher.setCameraPosition(camera);
    this.collectVisible(manager, camera);
    this.scheduleResorts(camera, improvedTransparency);
    this.regionCache = null;
    this.dispatcher.lock();
    try {
      this.dispatcher.uploadTerrainBuffersToGpu();
    } finally {
      this.dispatcher.unlock();
    }
    return this.createDraws(modelView, !improvedTransparency);
  }

  private void collectVisible(RenderSectionManager manager, Vec3 camera) {
    this.visible.clear();
    this.nearby.clear();
    Iterator<ChunkRenderList> lists = manager.getRenderLists().iterator(false);
    while (lists.hasNext()) {
      ChunkRenderList list = lists.next();
      ByteIterator iterator = list.sectionsWithGeometryIterator(false);
      if (iterator == null) continue;
      RenderRegion region = list.getRegion();
      while (iterator.hasNext()) {
        int index = iterator.nextByteAsInt();
        long node = SectionPos.asLong(region.getChunkX() + LocalSectionIndex.unpackX(index), region.getChunkY() + LocalSectionIndex.unpackY(index), region.getChunkZ() + LocalSectionIndex.unpackZ(index));
        SectionRenderDispatcher.RenderSection section = this.sections.get(node);
        if (section == null) {
          this.compile(node, false);
          section = this.sections.get(node);
        }
        this.visible.add(section);
        if (section.getBoundingBox().distanceToSqr(camera) < NEARBY_DISTANCE_SQR) this.nearby.add(section);
      }
    }
    this.visible.sort(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(camera)));
  }

  private void scheduleResorts(Vec3 camera, boolean improvedTransparency) {
    if (this.visible.isEmpty() || improvedTransparency) return;
    BlockPos cameraBlockPos = BlockPos.containing(camera);
    boolean blockPosChanged = !cameraBlockPos.equals(this.lastSortBlockPos);
    TranslucencyPointOfView pointOfView = new TranslucencyPointOfView();
    for (SectionRenderDispatcher.RenderSection section : this.nearby) this.scheduleResort(section, pointOfView, camera, blockPosChanged, true);
    this.resortIndex %= this.visible.size();
    int resortsLeft = Math.max(this.visible.size() / 8, 15);
    while (resortsLeft-- > 0) {
      this.scheduleResort(this.visible.get(this.resortIndex++ % this.visible.size()), pointOfView, camera, blockPosChanged, false);
    }
    this.lastSortBlockPos = cameraBlockPos;
  }

  private void scheduleResort(SectionRenderDispatcher.RenderSection section, TranslucencyPointOfView pointOfView, Vec3 camera, boolean blockPosChanged, boolean isNearby) {
    pointOfView.set(camera, section.getSectionNode());
    boolean pointOfViewChanged = section.getSectionMesh().isDifferentPointOfView(pointOfView);
    boolean blockPosResort = blockPosChanged && (pointOfView.isAxisAligned() || isNearby);
    if ((blockPosResort || pointOfViewChanged) && !section.transparencyResortingScheduled() && section.hasTranslucentGeometry()) section.resortTransparency();
  }

  private record DrawGroup(GpuBufferSlice vertexBuffer, @Nullable GpuBufferSlice indexBuffer, @Nullable IndexType indexType, List<DynamicGpuData.IndexedDraw> draws) {
  }

  private ChunkSectionsToRender createDraws(Matrix4fc modelView, boolean respectTranslucentOrder) {
    EnumMap<ChunkSectionLayer, List<DrawGroup>> groups = new EnumMap<>(ChunkSectionLayer.class);
    for (ChunkSectionLayer layer : ChunkSectionLayer.values()) groups.put(layer, new ArrayList<>());
    List<DynamicGpuData.ChunkSectionInfo> infos = new ArrayList<>();
    int largestIndexCount = this.extractDrawGroups(respectTranslucentOrder, infos, groups);
    GpuTextureView atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
    GpuBufferSlice terrainTransform = RenderSystem.getDynamicUniforms().writeTerrainTransform(modelView, atlas.getWidth(0), atlas.getHeight(0));
    RenderSystem.AutoStorageIndexBuffer autoIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
    if (largestIndexCount != 0) autoIndices.requestIndexCount(largestIndexCount);
    if (RenderSystem.isMultidrawIndirectAvailable() && Minecraft.getInstance().multiDrawIndirect) {
      return this.createIndirect(groups, infos, terrainTransform, largestIndexCount, respectTranslucentOrder);
    }
    return this.createSeparate(groups, infos, terrainTransform, largestIndexCount, respectTranslucentOrder);
  }

  private static <T> List<T> ordered(List<T> list, ChunkSectionLayer layer, boolean respectTranslucentOrder) {
    return layer.translucent() && respectTranslucentOrder ? list.reversed() : list;
  }

  private ChunkSectionsToRender createIndirect(EnumMap<ChunkSectionLayer, List<DrawGroup>> groups, List<DynamicGpuData.ChunkSectionInfo> infos, GpuBufferSlice terrainTransform, int largestIndexCount, boolean respectTranslucentOrder) {
    List<List<DynamicGpuData.IndexedDraw>> batched = new ArrayList<>();
    for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
      for (DrawGroup group : ordered(groups.get(layer), layer, respectTranslucentOrder)) batched.add(ordered(group.draws(), layer, respectTranslucentOrder));
    }
    GpuBufferSlice[] commands = RenderSystem.getDynamicUniforms().writeChunkSectionCommands(batched);
    EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> draws = new EnumMap<>(ChunkSectionLayer.class);
    int index = 0;
    for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
      List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect> layerDraws = new ArrayList<>();
      for (DrawGroup group : ordered(groups.get(layer), layer, respectTranslucentOrder)) {
        layerDraws.add(new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(group.vertexBuffer(), group.indexBuffer(), group.indexType(), commands[index++], group.draws().size()));
      }
      draws.put(layer, layerDraws);
    }
    return new ChunkSectionsToRender.DrawIndirect(terrainTransform, draws, largestIndexCount, RenderSystem.getDynamicUniforms().writeChunkSectionsInstanced(infos));
  }

  private ChunkSectionsToRender createSeparate(EnumMap<ChunkSectionLayer, List<DrawGroup>> groups, List<DynamicGpuData.ChunkSectionInfo> infos, GpuBufferSlice terrainTransform, int largestIndexCount, boolean respectTranslucentOrder) {
    EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.DrawSeparateDrawGroup>> draws = new EnumMap<>(ChunkSectionLayer.class);
    for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
      List<ChunkSectionsToRender.DrawSeparateDrawGroup> layerDraws = new ArrayList<>();
      for (DrawGroup group : ordered(groups.get(layer), layer, respectTranslucentOrder)) {
        List<RenderPass.Draw<GpuBufferSlice[]>> passDraws = new ArrayList<>(group.draws().size());
        for (DynamicGpuData.IndexedDraw draw : ordered(group.draws(), layer, respectTranslucentOrder)) {
          int info = draw.baseInstance();
          passDraws.add(new RenderPass.Draw<>(draw.firstIndex(), draw.indexCount(), draw.baseVertex(), (ubos, uploader) -> uploader.setUniform("ChunkSection", ubos[info])));
        }
        layerDraws.add(new ChunkSectionsToRender.DrawSeparateDrawGroup(group.vertexBuffer(), group.indexBuffer(), group.indexType(), passDraws));
      }
      draws.put(layer, layerDraws);
    }
    return new ChunkSectionsToRender.DrawSeparate(terrainTransform, draws, largestIndexCount, RenderSystem.getDynamicUniforms().writeChunkSections(infos.toArray(new DynamicGpuData.ChunkSectionInfo[0])));
  }

  private int extractDrawGroups(boolean respectTranslucentOrder, List<DynamicGpuData.ChunkSectionInfo> infos, EnumMap<ChunkSectionLayer, List<DrawGroup>> groups) {
    int largestIndexCount = 0;
    Int2ObjectOpenHashMap<DrawGroup> groupCache = new Int2ObjectOpenHashMap<>();
    long fadeDuration = Util.toMillis(Minecraft.getInstance().options.chunkSectionFadeInTime().get());
    long now = Util.getMillis();
    int lastTranslucentHash = 0;
    int texelSize = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
    this.dispatcher.lock();
    try {
      for (SectionRenderDispatcher.RenderSection section : this.visible) {
        SectionMesh mesh = section.getSectionMesh();
        BlockPos origin = section.getRenderOrigin();
        for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
          SectionMesh.SectionDraw draw = mesh.getSectionDraw(layer);
          SectionRenderDispatcher.RenderSectionBufferSlice slice = this.dispatcher.getRenderSectionSlice(mesh, layer);
          if (slice == null || draw == null || draw.hasCustomIndexBuffer() && slice.indexBuffer() == null) continue;
          int hash = 31 * 173 + slice.vertexBuffer().hashCode();
          int firstIndex = 0;
          GpuBuffer indexBuffer = null;
          IndexType indexType = null;
          if (!draw.hasCustomIndexBuffer()) {
            largestIndexCount = Math.max(largestIndexCount, draw.indexCount());
          } else {
            indexBuffer = slice.indexBuffer();
            indexType = draw.indexType();
            hash = 31 * (31 * hash + indexBuffer.hashCode()) + indexType.hashCode();
            firstIndex = (int) (slice.indexBufferOffset() / indexType.bytes);
          }
          long faceCount = Long.divideUnsigned(draw.indexCount(), 6L);
          long bakedStart = slice.vertexBufferOffset() + faceCount * layer.vertexBufferFaceSize();
          int infoIndex = infos.size();
          infos.add(new DynamicGpuData.ChunkSectionInfo(origin.getX(), origin.getY(), origin.getZ(), section.getVisibility(now, fadeDuration), (int) Long.divideUnsigned(slice.vertexBufferOffset(), texelSize), (int) Long.divideUnsigned(bakedStart, texelSize)));
          DrawGroup group = null;
          if (layer.translucent() && respectTranslucentOrder) {
            if (hash == lastTranslucentHash) group = groups.get(layer).getLast();
            lastTranslucentHash = hash;
          } else {
            group = groupCache.get(hash);
          }
          if (group == null) {
            group = new DrawGroup(slice.vertexBuffer().slice(), indexBuffer != null ? indexBuffer.slice() : null, indexType, new ArrayList<>());
            groupCache.put(hash, group);
            groups.get(layer).add(group);
          }
          group.draws().add(new DynamicGpuData.IndexedDraw(draw.indexCount(), 1, firstIndex, 0, infoIndex));
        }
      }
    } finally {
      this.dispatcher.unlock();
    }
    return largestIndexCount;
  }
}
