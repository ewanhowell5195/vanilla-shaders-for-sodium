package com.ewanhowell.vanillashadersforsodium;

import java.util.Arrays;

public final class QuadRecords {
  public static final int STRIDE = 32;

  private int[] data = new int[0];
  private int count;

  public void clear() {
    this.count = 0;
  }

  public int count() {
    return this.count;
  }

  public int[] data() {
    return this.data;
  }

  public int add() {
    int offset = this.count * STRIDE;
    if (offset + STRIDE > this.data.length) this.data = Arrays.copyOf(this.data, Math.max(this.data.length * 2, STRIDE * 64));
    this.count++;
    return offset;
  }
}
