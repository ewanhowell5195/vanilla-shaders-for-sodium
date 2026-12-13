package com.ewanhowell.vanillashadersforsodium;

public record SectionFaces(byte[] data, int faceCount, int bakedCount) {
  public int faceTexels() {
    return this.faceCount * 2;
  }

  public int bakedTexels() {
    return this.bakedCount * 8;
  }

  public int texels() {
    return this.data.length / 16;
  }
}
