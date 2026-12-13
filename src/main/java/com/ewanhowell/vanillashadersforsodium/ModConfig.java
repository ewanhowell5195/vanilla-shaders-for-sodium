package com.ewanhowell.vanillashadersforsodium;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class ModConfig {
  private static volatile TerrainMode mode;

  private ModConfig() {
  }

  public static TerrainMode mode() {
    TerrainMode value = mode;
    if (value == null) value = mode = load();
    return value;
  }

  public static void setMode(TerrainMode value) {
    if (mode() == value) return;
    mode = value;
    TerrainShaders.markDirty();
  }

  public static void save() {
    Properties properties = new Properties();
    properties.setProperty("mode", mode().name().toLowerCase(Locale.ROOT));
    Path file = file();
    try {
      Files.createDirectories(file.getParent());
      try (Writer writer = Files.newBufferedWriter(file)) {
        properties.store(writer, null);
      }
    } catch (IOException e) {
      TerrainShaders.LOGGER.error("Could not save {}", file, e);
    }
  }

  private static TerrainMode load() {
    Path file = file();
    if (!Files.exists(file)) return TerrainMode.FAST;
    Properties properties = new Properties();
    try (Reader reader = Files.newBufferedReader(file)) {
      properties.load(reader);
      return TerrainMode.valueOf(properties.getProperty("mode", "fast").toUpperCase(Locale.ROOT));
    } catch (IOException | IllegalArgumentException e) {
      TerrainShaders.LOGGER.error("Could not read {}, using the default settings", file, e);
      return TerrainMode.FAST;
    }
  }

  private static Path file() {
    return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("vanilla_shaders_for_sodium.properties");
  }
}
