package com.ewanhowell.vanillashadersforsodium;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPointForge;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

@ConfigEntryPointForge("vanilla_shaders_for_sodium")
public class SodiumOptions implements ConfigEntryPoint {
  @Override
  public void registerConfigLate(ConfigBuilder builder) {
    builder.registerOwnModOptions()
      .setName("Vanilla Shaders for Sodium")
      .addPage(builder.createOptionPage()
        .setName(Component.translatable("vanilla_shaders_for_sodium.options.page"))
        .addOptionGroup(builder.createOptionGroup()
          .addOption(builder.createEnumOption(Identifier.fromNamespaceAndPath("vanilla_shaders_for_sodium", "terrain_mode"), TerrainMode.class)
            .setName(Component.translatable("vanilla_shaders_for_sodium.options.terrain_mode"))
            .setTooltip(mode -> Component.translatable("vanilla_shaders_for_sodium.options.terrain_mode." + mode.name().toLowerCase(Locale.ROOT) + ".tooltip"))
            .setElementNameProvider(mode -> Component.translatable("vanilla_shaders_for_sodium.options.terrain_mode." + mode.name().toLowerCase(Locale.ROOT)))
            .setImpact(OptionImpact.VARIES)
            .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
            .setDefaultValue(TerrainMode.FAST)
            .setStorageHandler(ModConfig::save)
            .setBinding(ModConfig::setMode, ModConfig::mode))));
  }
}
