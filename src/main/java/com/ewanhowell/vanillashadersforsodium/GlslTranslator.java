package com.ewanhowell.vanillashadersforsodium;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GlslTranslator {
  private static final Pattern VERSION = Pattern.compile("(?m)^\\s*#\\s*version\\b.*$");
  private static final Pattern HEADER_LINE = Pattern.compile("(?m)\\G\\r?\\n[ \\t]*(?:#\\s*extension\\b[^\\n]*|//[^\\n]*)?(?=\\r?\\n)");
  private static final Pattern CHUNK_INPUT = Pattern.compile("(?m)^[ \\t]*(?:layout\\s*\\([^)]*\\)\\s*)?in\\s+\\w+\\s+(?:ChunkPosition|ChunkVisibility|BufferStartOffsets)\\s*;[ \\t]*\\r?\\n?");
  private static final Pattern VERTEX_BUFFER = Pattern.compile("(?m)^[ \\t]*(?:layout\\s*\\([^)]*\\)\\s*)?uniform\\s+usamplerBuffer\\s+TerrainVertexBuffer\\s*;[ \\t]*\\r?\\n?");
  private static final Pattern DECODE = Pattern.compile("\\bVertexData\\s+decodeVertex\\s*\\(");
  private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void\\s*)?\\)");
  private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");
  private static final Pattern DECODE_CALL = Pattern.compile("\\bdecodeVertex\\s*\\(\\s*TerrainVertexBuffer\\s*,\\s*BufferStartOffsets\\s*,\\s*gl_VertexIndex\\s*\\)");
  private static final Pattern BUFFER_USE = Pattern.compile("\\b(?:TerrainVertexBuffer|BufferStartOffsets|gl_VertexIndex|gl_VertexID)\\b");
  private static final Pattern VERTEX_INDEX = Pattern.compile("\\bgl_Vertex(?:Index|ID)\\b");

  private static final String SHARED_PRELUDE = """
    #define MULTIDRAW_TERRAIN
    #define Sampler0 u_BlockTex
    #define Sampler2 u_LightTex
    """;

  private static final String ATTRIBUTE_DEFINES = """
    #define PER_FACE_INCREMENT 1
    #define PER_BAKED_FACE_INCREMENT 1
    #define PER_BAKED_FACE_VERTEX_INCREMENT 1
    #define TerrainVertexBuffer 0
    """;

  private static final String BUFFER_DEFINES = """
    #define PER_FACE_INCREMENT 2
    #define PER_BAKED_FACE_INCREMENT 8
    #define PER_BAKED_FACE_VERTEX_INCREMENT 2
    int vsfs_vertexIndex;
    """;

  private static final String VERTEX_PRELUDE = """
    #include <sodium:globals.glsl>
    #include <sodium:chunk_vertex.glsl>
    uniform isamplerBuffer u_SectionTimeInfo;
    #ifdef VULKAN
    layout(push_constant) uniform PC {
        vec3 u_RegionOffset;
        int u_CurrentTime;
        uint u_RegionID;
    };
    #else
    uniform vec3 u_RegionOffset;
    uniform int u_CurrentTime;
    uniform uint u_RegionID;
    #endif
    ivec3 ChunkPosition;
    float ChunkVisibility;
    ivec2 BufferStartOffsets;
    vec4 vsfs_color;
    vec2 vsfs_uv0;
    vec2 vsfs_uv2;
    """;

  private static final String DECODE_REPLACEMENT = """
    VertexData decodeVertex(%s vertexBuffer, ivec2 vertexBufferOffsets, int vertexID) {
        return VertexData(_vert_position, vsfs_color, vsfs_uv0, vsfs_uv2);
    }

    VertexData vsfs_vanillaDecodeVertex(""";

  private static final String VERTEX_MAIN = """

    void main() {
        _vert_init();
        uvec3 relative = uvec3(_draw_id) >> uvec3(5u, 0u, 2u) & uvec3(7u, 3u, 7u);
        ivec3 sodiumCamera = CameraBlockPos + ivec3(round(-CameraOffset - u_CameraOffset));
        ChunkPosition = sodiumCamera + ivec3(round(u_RegionOffset)) + ivec3(relative) * 16;
        int chunkFade = texelFetch(u_SectionTimeInfo, int(u_RegionID * 256u + _draw_id)).r;
        ChunkVisibility = chunkFade < 0 ? 1.0 : clamp(float(u_CurrentTime - chunkFade) * u_FadePeriodInv, 0.0, 1.0);
        BUFFER_START_OFFSETS
        vsfs_color = vec4(_vert_color.rgb, 1.0);
        vsfs_uv0 = _vert_tex_diffuse_coord_bias * u_TexCoordShrink + _vert_tex_diffuse_coord;
        vsfs_uv2 = (vec2(a_LightAndData.xy) - 8.0) / 255.0;
        vsfs_packMain();
    }
    """;

  private static final String ATTRIBUTE_OFFSETS = "BufferStartOffsets = ivec2(0);";

  private static final String BUFFER_OFFSETS = """
    uvec4 vsfs_info = texelFetch(TerrainVertexBuffer, int(_draw_id));
        int vsfs_local = gl_VertexIndex - int(vsfs_info.x);
        uvec4 vsfs_remap = texelFetch(TerrainVertexBuffer, int(vsfs_info.w) + (vsfs_local >> 4));
        vsfs_vertexIndex = int(vsfs_remap[(vsfs_local >> 2) & 3]) * 4 + (vsfs_local & 3);
        BufferStartOffsets = ivec2(vsfs_info.yz);""";

  private GlslTranslator() {
  }

  public static boolean readsVertexBuffer(String source) {
    String s = COMMENT.matcher(source).replaceAll("");
    s = DECODE_CALL.matcher(s).replaceAll("");
    s = CHUNK_INPUT.matcher(s).replaceAll("");
    s = VERTEX_BUFFER.matcher(s).replaceAll("");
    return BUFFER_USE.matcher(s).find();
  }

  public static String vertex(String source, boolean buffer) {
    String s = CHUNK_INPUT.matcher(source).replaceAll("");
    if (buffer) {
      s = VERTEX_INDEX.matcher(s).replaceAll("vsfs_vertexIndex");
    } else {
      s = VERTEX_BUFFER.matcher(s).replaceAll("");
    }
    s = replaceOnce(s, DECODE, DECODE_REPLACEMENT.formatted(buffer ? "usamplerBuffer" : "int"), "decodeVertex function");
    s = replaceOnce(s, MAIN, "void vsfs_packMain()", "main function");
    String prelude = SHARED_PRELUDE + (buffer ? BUFFER_DEFINES : ATTRIBUTE_DEFINES) + VERTEX_PRELUDE;
    return insertPrelude(s, prelude) + VERTEX_MAIN.replace("BUFFER_START_OFFSETS", buffer ? BUFFER_OFFSETS : ATTRIBUTE_OFFSETS);
  }

  public static String fragment(String source) {
    return insertPrelude(source, SHARED_PRELUDE);
  }

  private static String replaceOnce(String source, Pattern pattern, String replacement, String what) {
    Matcher matcher = pattern.matcher(source);
    if (!matcher.find()) throw new IllegalArgumentException("terrain shader has no " + what);
    return source.substring(0, matcher.start()) + replacement + source.substring(matcher.end());
  }

  private static String insertPrelude(String source, String prelude) {
    Matcher version = VERSION.matcher(source);
    if (!version.find()) throw new IllegalArgumentException("terrain shader has no #version line");
    int end = version.end();
    Matcher header = HEADER_LINE.matcher(source);
    header.region(end, source.length());
    while (header.find()) end = header.end();
    return source.substring(0, end) + "\n" + prelude + source.substring(end);
  }
}
