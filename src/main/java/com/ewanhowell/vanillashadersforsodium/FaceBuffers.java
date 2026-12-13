package com.ewanhowell.vanillashadersforsodium;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

public final class FaceBuffers {
  private static final int PASSES = DefaultTerrainRenderPasses.ALL.length;
  private static final int SECTIONS = 256;
  private static final int MIN_CAPACITY = 16384;
  private static final Reference2ObjectOpenHashMap<RenderRegion, RegionFaces> REGIONS = new Reference2ObjectOpenHashMap<>();
  private static @Nullable GpuBuffer empty;
  private static @Nullable ByteBuffer scratch;

  private FaceBuffers() {
  }

  public static void set(RenderRegion region, int sectionIndex, TerrainRenderPass pass, @Nullable SectionFaces faces) {
    RegionFaces regionFaces = REGIONS.get(region);
    if (regionFaces == null) {
      if (faces == null) return;
      regionFaces = new RegionFaces();
      REGIONS.put(region, regionFaces);
    }
    regionFaces.passes[DefaultTerrainRenderPasses.getPassIndex(pass)].set(sectionIndex, faces);
  }

  public static void remove(RenderRegion region, int sectionIndex) {
    RegionFaces regionFaces = REGIONS.get(region);
    if (regionFaces == null) return;
    for (PassFaces pass : regionFaces.passes) pass.set(sectionIndex, null);
  }

  public static void removeRegion(RenderRegion region) {
    RegionFaces regionFaces = REGIONS.remove(region);
    if (regionFaces != null) regionFaces.close();
  }

  public static void clear() {
    REGIONS.values().forEach(RegionFaces::close);
    REGIONS.clear();
    if (empty != null) {
      empty.close();
      empty = null;
    }
    if (scratch != null) {
      MemoryUtil.memFree(scratch);
      scratch = null;
    }
  }

  public static void prepare(ChunkRenderListIterable renderLists) {
    if (!FaceCapture.enabled()) {
      if (!REGIONS.isEmpty() || scratch != null) clear();
      return;
    }
    CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
    for (int passIndex = 0; passIndex < PASSES; passIndex++) {
      TerrainRenderPass pass = DefaultTerrainRenderPasses.ALL[passIndex];
      Iterator<ChunkRenderList> iterator = renderLists.iterator(false);
      while (iterator.hasNext()) {
        RenderRegion region = iterator.next().getRegion();
        RegionFaces regionFaces = REGIONS.get(region);
        SectionRenderDataStorage storage = region.getStorage(pass);
        if (regionFaces == null || storage == null) continue;
        regionFaces.passes[passIndex].update(storage, encoder);
      }
    }
  }

  public static void bind(RenderPass renderPass, RenderRegion region, TerrainRenderPass pass) {
    RegionFaces regionFaces = REGIONS.get(region);
    GpuBuffer buffer = regionFaces == null ? null : regionFaces.passes[DefaultTerrainRenderPasses.getPassIndex(pass)].buffer;
    renderPass.setUniform("TerrainVertexBuffer", buffer != null ? buffer : emptyBuffer());
  }

  private static GpuBuffer emptyBuffer() {
    if (empty == null) {
      ByteBuffer data = MemoryUtil.memCalloc(SECTIONS * 16);
      try {
        empty = RenderSystem.getDevice().createBuffer(() -> "Vanilla Shaders for Sodium empty faces", GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER | GpuBuffer.USAGE_COPY_DST, data);
      } finally {
        MemoryUtil.memFree(data);
      }
    }
    return empty;
  }

  private static ByteBuffer scratch(int bytes) {
    if (scratch == null || scratch.capacity() < bytes) {
      if (scratch != null) MemoryUtil.memFree(scratch);
      scratch = MemoryUtil.memAlloc(Math.max(bytes, 65536)).order(ByteOrder.LITTLE_ENDIAN);
    }
    return scratch.clear().limit(bytes);
  }

  private static final class RegionFaces {
    private final PassFaces[] passes = new PassFaces[PASSES];

    private RegionFaces() {
      for (int i = 0; i < PASSES; i++) this.passes[i] = new PassFaces();
    }

    private void close() {
      for (PassFaces pass : this.passes) pass.close();
    }
  }

  private static final class PassFaces {
    private final SectionFaces[] faces = new SectionFaces[SECTIONS];
    private final int[] offsets = new int[SECTIONS];
    private final long[] bases = new long[SECTIONS];
    private final boolean[] pending = new boolean[SECTIONS];
    private final TreeMap<Integer, Integer> free = new TreeMap<>();
    private @Nullable GpuBuffer buffer;
    private int capacity;
    private int used;
    private boolean anyPending;
    private boolean headerDirty;

    private PassFaces() {
      Arrays.fill(this.bases, -1L);
    }

    private void set(int section, @Nullable SectionFaces faces) {
      SectionFaces old = this.faces[section];
      if (old == faces) return;
      if (old != null && !this.pending[section]) this.release(this.offsets[section], old.texels());
      this.faces[section] = faces;
      this.pending[section] = faces != null;
      this.anyPending |= faces != null;
      this.headerDirty = true;
    }

    private void update(SectionRenderDataStorage storage, CommandEncoder encoder) {
      for (int i = 0; i < SECTIONS; i++) {
        long base = this.faces[i] == null ? -1L : SectionRenderDataUnsafe.getBaseVertex(storage.getDataPointer(i));
        if (this.bases[i] != base) {
          this.bases[i] = base;
          this.headerDirty = true;
        }
      }
      if (this.anyPending) {
        this.anyPending = false;
        if (this.buffer == null || !this.placePending(encoder)) this.repack();
        else if (this.used * 4 < this.capacity - SECTIONS && this.capacity > SECTIONS + MIN_CAPACITY) this.repack();
      }
      if (this.headerDirty && this.buffer != null) {
        this.headerDirty = false;
        ByteBuffer data = scratch(SECTIONS * 16);
        this.writeHeader(data);
        encoder.writeToBuffer(this.buffer.slice(0, SECTIONS * 16L), data);
      }
    }

    private boolean placePending(CommandEncoder encoder) {
      for (int i = 0; i < SECTIONS; i++) {
        if (!this.pending[i]) continue;
        int offset = this.allocate(this.faces[i].texels());
        if (offset < 0) return false;
        this.offsets[i] = offset;
        this.pending[i] = false;
        byte[] bytes = this.faces[i].data();
        ByteBuffer data = scratch(bytes.length);
        data.put(0, bytes);
        encoder.writeToBuffer(this.buffer.slice(offset * 16L, bytes.length), data);
      }
      return true;
    }

    private void repack() {
      int total = 0;
      for (SectionFaces section : this.faces) if (section != null) total += section.texels();
      int capacity = SECTIONS + Math.max(MIN_CAPACITY, total + total / 2);
      ByteBuffer data = MemoryUtil.memCalloc(capacity * 16).order(ByteOrder.LITTLE_ENDIAN);
      try {
        int cursor = SECTIONS;
        for (int i = 0; i < SECTIONS; i++) {
          SectionFaces section = this.faces[i];
          this.pending[i] = false;
          if (section == null) continue;
          this.offsets[i] = cursor;
          data.put(cursor * 16, section.data());
          cursor += section.texels();
        }
        this.writeHeader(data);
        this.free.clear();
        if (cursor < capacity) this.free.put(cursor, capacity - cursor);
        this.used = total;
        this.capacity = capacity;
        this.headerDirty = false;
        if (this.buffer != null) this.buffer.close();
        this.buffer = RenderSystem.getDevice().createBuffer(() -> "Vanilla Shaders for Sodium faces", GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER | GpuBuffer.USAGE_COPY_DST, data);
      } finally {
        MemoryUtil.memFree(data);
      }
    }

    private void writeHeader(ByteBuffer data) {
      for (int i = 0; i < SECTIONS; i++) {
        SectionFaces section = this.faces[i];
        int at = i * 16;
        if (section == null || this.pending[i]) {
          data.putInt(at, 0).putInt(at + 4, 0).putInt(at + 8, 0).putInt(at + 12, 0);
          continue;
        }
        int offset = this.offsets[i];
        data.putInt(at, (int) this.bases[i]);
        data.putInt(at + 4, offset);
        data.putInt(at + 8, offset + section.faceTexels());
        data.putInt(at + 12, offset + section.faceTexels() + section.bakedTexels());
      }
    }

    private int allocate(int size) {
      for (Map.Entry<Integer, Integer> entry : this.free.entrySet()) {
        int start = entry.getKey();
        int length = entry.getValue();
        if (length < size) continue;
        this.free.remove(start);
        if (length > size) this.free.put(start + size, length - size);
        this.used += size;
        return start;
      }
      return -1;
    }

    private void release(int start, int size) {
      this.used -= size;
      Map.Entry<Integer, Integer> before = this.free.floorEntry(start);
      if (before != null && before.getKey() + before.getValue() == start) {
        start = before.getKey();
        size += before.getValue();
        this.free.remove(start);
      }
      Integer after = this.free.get(start + size);
      if (after != null) {
        this.free.remove(start + size);
        size += after;
      }
      this.free.put(start, size);
    }

    private void close() {
      if (this.buffer != null) this.buffer.close();
      this.buffer = null;
    }
  }
}
