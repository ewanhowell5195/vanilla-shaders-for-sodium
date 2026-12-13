package com.ewanhowell.vanillashadersforsodium;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class FaceCapture {
  private static final ThreadLocal<FaceCapture> CURRENT = ThreadLocal.withInitial(FaceCapture::new);
  private static final int BAKED_INTS = 32;
  private static final int SEQUENCE = 31;
  private static final int MODEL_SEQUENCE = 1 << 20;
  private static volatile boolean warned;

  private final List<ChunkMeshBufferBuilder> sliced = new ArrayList<>();
  private int blockKey;
  private int packedPosition;
  private int sequence;
  private float originX;
  private float originY;
  private float originZ;

  private FaceCapture() {
  }

  public static boolean enabled() {
    return TerrainShaders.usesFaceBuffer();
  }

  public static void setBlock(int x, int y, int z, @Nullable Vec3 offset, boolean fluid) {
    FaceCapture capture = CURRENT.get();
    capture.sequence = fluid ? 0 : MODEL_SEQUENCE;
    int lx = x & 15;
    int ly = y & 15;
    int lz = z & 15;
    capture.blockKey = lz << 8 | ly << 4 | lx;
    int px = packChannel(lx + (offset == null ? 0 : (float) offset.x));
    int py = packChannel(ly + (offset == null ? 0 : (float) offset.y));
    int pz = packChannel(lz + (offset == null ? 0 : (float) offset.z));
    capture.packedPosition = pz << 16 | py << 8 | px;
    capture.originX = unpackChannel(px);
    capture.originY = unpackChannel(py);
    capture.originZ = unpackChannel(pz);
  }

  public static void record(QuadRecords records, ChunkVertexEncoder.Vertex[] vertices) {
    FaceCapture capture = CURRENT.get();
    int offset = records.add();
    int[] data = records.data();
    data[offset] = capture.blockKey;
    data[offset + 1] = capture.packedPosition;
    data[offset + 2] = vertices[0].color;
    data[offset + SEQUENCE] = capture.sequence++;
    for (int i = 0; i < 4; i++) {
      ChunkVertexEncoder.Vertex vertex = vertices[i];
      int base = offset + 3 + i * 7;
      data[base] = Float.floatToRawIntBits(vertex.x - capture.originX);
      data[base + 1] = Float.floatToRawIntBits(vertex.y - capture.originY);
      data[base + 2] = Float.floatToRawIntBits(vertex.z - capture.originZ);
      data[base + 3] = Float.floatToRawIntBits(vertex.u);
      data[base + 4] = Float.floatToRawIntBits(vertex.v);
      data[base + 5] = Math.clamp(Math.round(vertex.ao * 255.0F), 0, 255);
      data[base + 6] = vertex.light;
    }
  }

  public static void beginMesh() {
    CURRENT.get().sliced.clear();
  }

  public static void sliced(ChunkMeshBufferBuilder builder) {
    CURRENT.get().sliced.add(builder);
  }

  public static @Nullable SectionFaces endMesh() {
    List<ChunkMeshBufferBuilder> builders = CURRENT.get().sliced;
    int total = 0;
    for (ChunkMeshBufferBuilder builder : builders) {
      QuadRecords records = ((QuadRecordsHolder) builder).vsfs$records();
      if (records.count() * 4 != builder.count()) {
        if (!warned) {
          warned = true;
          TerrainShaders.LOGGER.warn("Skipping the terrain buffer for a section, captured {} quads for {} vertices", records.count(), builder.count());
        }
        return null;
      }
      total += records.count();
    }
    if (total == 0) return null;

    int[][] sources = new int[total][];
    int[] offsets = new int[total];
    int[] keyCounts = new int[4097];
    int s = 0;
    for (ChunkMeshBufferBuilder builder : builders) {
      QuadRecords records = ((QuadRecordsHolder) builder).vsfs$records();
      int[] data = records.data();
      for (int q = 0; q < records.count(); q++) {
        sources[s] = data;
        offsets[s] = q * QuadRecords.STRIDE;
        keyCounts[data[offsets[s]] + 1]++;
        s++;
      }
    }
    for (int i = 1; i < keyCounts.length; i++) keyCounts[i] += keyCounts[i - 1];
    int[] starts = keyCounts.clone();
    int[] order = new int[total];
    for (int i = 0; i < total; i++) order[keyCounts[sources[i][offsets[i]]]++] = i;
    for (int key = 0; key < 4096; key++) {
      for (int i = starts[key] + 1; i < keyCounts[key]; i++) {
        int quad = order[i];
        int sequence = sources[quad][offsets[quad] + SEQUENCE];
        int j = i - 1;
        while (j >= starts[key] && sources[order[j]][offsets[order[j]] + SEQUENCE] > sequence) {
          order[j + 1] = order[j];
          j--;
        }
        order[j + 1] = quad;
      }
    }
    int[] vanillaIndex = new int[total];
    for (int i = 0; i < total; i++) vanillaIndex[order[i]] = i;

    Long2IntOpenHashMap bakedLookup = new Long2IntOpenHashMap();
    bakedLookup.defaultReturnValue(-1);
    int[] baked = new int[BAKED_INTS * 16];
    int bakedCount = 0;
    int remapBytes = (total * 4 + 15) & ~15;
    ByteBuffer faces = ByteBuffer.allocate(total * 32).order(ByteOrder.LITTLE_ENDIAN);

    for (int v = 0; v < total; v++) {
      int[] data = sources[order[v]];
      int offset = offsets[order[v]];
      long hash = 1469598103934665603L;
      for (int i = 0; i < 4; i++) {
        int base = offset + 3 + i * 7;
        for (int j = 0; j < 5; j++) hash = (hash ^ data[base + j]) * 1099511628211L;
      }
      int index = bakedLookup.get(hash);
      if (index < 0 || !sameBaked(baked, index, data, offset)) {
        if ((bakedCount + 1) * BAKED_INTS > baked.length) baked = Arrays.copyOf(baked, baked.length * 2);
        int base = bakedCount * BAKED_INTS;
        for (int i = 0; i < 4; i++) {
          int src = offset + 3 + i * 7;
          int dst = base + i * 8;
          baked[dst] = data[src];
          baked[dst + 1] = data[src + 1];
          baked[dst + 2] = data[src + 2];
          baked[dst + 3] = data[src + 3];
          baked[dst + 4] = data[src + 4];
        }
        if (index < 0) bakedLookup.put(hash, bakedCount);
        index = bakedCount++;
      }

      int color = data[offset + 2];
      int brightness = 0;
      int light01 = 0;
      int light23 = 0;
      for (int i = 0; i < 4; i++) {
        int base = offset + 3 + i * 7;
        brightness |= data[base + 5] << (8 * i);
        int light = data[base + 6];
        int rg = (light & 0xFF) | (light >>> 8 & 0xFF00);
        if (i < 2) light01 |= rg << (16 * i);
        else light23 |= rg << (16 * (i - 2));
      }
      faces.putInt(data[offset + 1]);
      faces.putInt((color & 0xFF) << 8 | (color >>> 8 & 0xFF) << 16 | (color >>> 16 & 0xFF) << 24);
      faces.putInt(brightness);
      faces.putInt(light01);
      faces.putInt(light23);
      faces.putInt(index);
      faces.putInt(0);
      faces.putInt(0);
    }

    ByteBuffer out = ByteBuffer.allocate(total * 32 + bakedCount * 128 + remapBytes).order(ByteOrder.LITTLE_ENDIAN);
    out.put(faces.array());
    for (int i = 0; i < bakedCount * BAKED_INTS; i++) out.putInt(baked[i]);
    for (int i = 0; i < total; i++) out.putInt(vanillaIndex[i]);
    return new SectionFaces(out.array(), total, bakedCount);
  }

  private static boolean sameBaked(int[] baked, int index, int[] data, int offset) {
    int base = index * BAKED_INTS;
    for (int i = 0; i < 4; i++) {
      int src = offset + 3 + i * 7;
      int dst = base + i * 8;
      for (int j = 0; j < 5; j++) if (baked[dst + j] != data[src + j]) return false;
    }
    return true;
  }

  private static int packChannel(float value) {
    return Math.round(value * 15.0F) + 7 & 0xFF;
  }

  private static float unpackChannel(int value) {
    return ((value & 0xFF) - 7) / 15.0F;
  }
}
