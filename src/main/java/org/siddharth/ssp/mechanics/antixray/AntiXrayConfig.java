package org.siddharth.ssp.mechanics.antixray;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class AntiXrayConfig {
    private static final String PAPER_FRAGMENT = """
            # Managed by Siddy's Server Protect.
            anticheat:
              anti-xray:
                enabled: true
                engine-mode: 2
                max-block-height: 320
                update-radius: 2
                lava-obscures: false
                use-permission: false
                hidden-blocks:
                  - coal_ore
                  - deepslate_coal_ore
                  - copper_ore
                  - deepslate_copper_ore
                  - iron_ore
                  - deepslate_iron_ore
                  - gold_ore
                  - deepslate_gold_ore
                  - redstone_ore
                  - deepslate_redstone_ore
                  - lapis_ore
                  - deepslate_lapis_ore
                  - diamond_ore
                  - deepslate_diamond_ore
                  - emerald_ore
                  - deepslate_emerald_ore
                  - nether_gold_ore
                  - nether_quartz_ore
                  - ancient_debris
                replacement-blocks:
                  - stone
                  - deepslate
                  - netherrack
                  - end_stone
            """;

    private static final List<String> PAPER_ANTI_XRAY_SECTION = List.of(
            "  anti-xray:",
            "    enabled: true",
            "    engine-mode: 2",
            "    max-block-height: 320",
            "    update-radius: 2",
            "    lava-obscures: false",
            "    use-permission: false",
            "    hidden-blocks:",
            "      - coal_ore",
            "      - deepslate_coal_ore",
            "      - copper_ore",
            "      - deepslate_copper_ore",
            "      - iron_ore",
            "      - deepslate_iron_ore",
            "      - gold_ore",
            "      - deepslate_gold_ore",
            "      - redstone_ore",
            "      - deepslate_redstone_ore",
            "      - lapis_ore",
            "      - deepslate_lapis_ore",
            "      - diamond_ore",
            "      - deepslate_diamond_ore",
            "      - emerald_ore",
            "      - deepslate_emerald_ore",
            "      - nether_gold_ore",
            "      - nether_quartz_ore",
            "      - ancient_debris",
            "    replacement-blocks:",
            "      - stone",
            "      - deepslate",
            "      - netherrack",
            "      - end_stone"
    );

    private final JavaPlugin plugin;
    private final File file;
    private final File paperFragment;
    private final File paperInstallMarker;
    private YamlConfiguration config;

    public AntiXrayConfig(JavaPlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null.");
        this.plugin = plugin;

        File folder = new File(plugin.getDataFolder(), "antixray");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Could not create AntiXray data folder.");
        }

        this.file = new File(folder, "config.yml");
        this.paperFragment = new File(folder, "paper-anti-xray.yml");
        this.paperInstallMarker = new File(folder, "paper-config-installed");
    }

    public void load() {
        if (!file.exists()) saveDefaults();

        config = YamlConfiguration.loadConfiguration(file);
        config.addDefault("enabled", true);
        config.addDefault("detection.enabled", true);
        config.addDefault("detection.evaluation-window-seconds", 300);
        config.addDefault("detection.vein-suppression-seconds", 30);
        config.addDefault("detection.vein-radius-blocks", 8);
        config.addDefault("detection.minimum-vein-groups", 3);
        config.addDefault("detection.alert-cooldown-seconds", 300);
        config.addDefault("alerts.permission", "ssp.antixray.alerts");
        config.addDefault("tracked-ores", List.of(
                "DIAMOND_ORE", "DEEPSLATE_DIAMOND_ORE",
                "EMERALD_ORE", "DEEPSLATE_EMERALD_ORE",
                "GOLD_ORE", "DEEPSLATE_GOLD_ORE",
                "IRON_ORE", "DEEPSLATE_IRON_ORE",
                "COPPER_ORE", "DEEPSLATE_COPPER_ORE",
                "REDSTONE_ORE", "DEEPSLATE_REDSTONE_ORE",
                "LAPIS_ORE", "DEEPSLATE_LAPIS_ORE",
                "COAL_ORE", "DEEPSLATE_COAL_ORE",
                "NETHER_GOLD_ORE", "NETHER_QUARTZ_ORE", "ANCIENT_DEBRIS"
        ));
        config.options().copyDefaults(true);
        save();
        writePaperFragment();

        if (isEnabled()) {
            installPaperDefaults();
        } else {
            plugin.getLogger().info(
                    "SSP AntiXray is disabled in its configuration; Paper AntiXray installation was skipped."
            );
        }
    }

    private void saveDefaults() {
        try {
            if (!file.createNewFile()) return;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not create AntiXray config.", exception);
        }
    }

    private void writePaperFragment() {
        try {
            Files.writeString(paperFragment.toPath(), PAPER_FRAGMENT, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not write SSP Paper AntiXray reference file: "
                    + exception.getMessage());
        }
    }

    private void installPaperDefaults() {
        if (paperInstallMarker.exists()) {
            plugin.getLogger().info("Paper AntiXray was previously installed; administrator changes are preserved.");
            return;
        }

        File paperConfig = new File(plugin.getServer().getWorldContainer(),
                "config/paper-world-defaults.yml");

        if (!paperConfig.isFile()) {
            plugin.getLogger().severe("Paper world defaults not found: " + paperConfig.getAbsolutePath()
                    + ". SSP did not create or overwrite the file; native AntiXray may remain disabled.");
            return;
        }

        try {
            String original = Files.readString(paperConfig.toPath(), StandardCharsets.UTF_8);
            String updated = mergeAntiXraySection(original);

            if (!updated.equals(original)) {
                File backup = new File(paperConfig.getParentFile(),
                        paperConfig.getName() + ".ssp-backup");
                if (!backup.exists()) {
                    Files.copy(paperConfig.toPath(), backup.toPath());
                    plugin.getLogger().info("Paper config backup created: " + backup.getAbsolutePath());
                }

                File temporary = new File(paperConfig.getParentFile(),
                        paperConfig.getName() + ".ssp-tmp");
                Files.writeString(temporary.toPath(), updated, StandardCharsets.UTF_8);
                try {
                    Files.move(temporary.toPath(), paperConfig.toPath(),
                            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicMoveFailure) {
                    Files.move(temporary.toPath(), paperConfig.toPath(),
                            StandardCopyOption.REPLACE_EXISTING);
                }

                plugin.getLogger().warning("Paper AntiXray defaults installed into "
                        + paperConfig.getAbsolutePath()
                        + ". Fully STOP and START the server to activate native ore obfuscation.");
            } else {
                plugin.getLogger().info("Paper AntiXray already matches SSP defaults.");
            }

            Files.writeString(paperInstallMarker.toPath(),
                    "Installed by SSP. Remove this file only if you want SSP to run the installer again.",
                    StandardCharsets.UTF_8);
        } catch (IOException | IllegalArgumentException exception) {
            plugin.getLogger().severe("Could not install Paper AntiXray defaults: "
                    + exception.getMessage());
        }
    }

    private String mergeAntiXraySection(String original) {
        String newline = original.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(List.of(original.split("\\R", -1)));

        int anticheatStart = -1;
        int anticheatEnd = lines.size();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!isYamlContent(line)) continue;
            if (indentation(line) == 0 && yamlKey(line).equals("anticheat")) {
                anticheatStart = i;
                for (int j = i + 1; j < lines.size(); j++) {
                    String next = lines.get(j);
                    if (isYamlContent(next) && indentation(next) == 0) {
                        anticheatEnd = j;
                        break;
                    }
                }
                break;
            }
        }

        if (anticheatStart < 0) {
            if (!lines.isEmpty() && !lines.get(lines.size() - 1).isBlank()) lines.add("");
            lines.add("anticheat:");
            lines.addAll(PAPER_ANTI_XRAY_SECTION);
            return String.join(newline, lines);
        }

        int antiXrayStart = -1;
        int antiXrayEnd = anticheatEnd;

        for (int i = anticheatStart + 1; i < anticheatEnd; i++) {
            String line = lines.get(i);
            if (!isYamlContent(line)) continue;

            if (indentation(line) == 2 && yamlKey(line).equals("anti-xray")) {
                antiXrayStart = i;
                for (int j = i + 1; j < anticheatEnd; j++) {
                    String next = lines.get(j);
                    if (isYamlContent(next) && indentation(next) <= 2) {
                        antiXrayEnd = j;
                        break;
                    }
                }
                break;
            }
        }

        if (antiXrayStart >= 0) {
            lines.subList(antiXrayStart, antiXrayEnd).clear();
            lines.addAll(antiXrayStart, PAPER_ANTI_XRAY_SECTION);
        } else {
            lines.addAll(anticheatEnd, PAPER_ANTI_XRAY_SECTION);
        }

        return String.join(newline, lines);
    }

    private boolean isYamlContent(String line) {
        String trimmed = line.trim();
        return !trimmed.isEmpty() && !trimmed.startsWith("#");
    }

    private int indentation(String line) {
        int count = 0;
        while (count < line.length() && line.charAt(count) == ' ') count++;
        return count;
    }

    private String yamlKey(String line) {
        String trimmed = line.trim();
        int colon = trimmed.indexOf(':');
        return colon < 0 ? "" : trimmed.substring(0, colon).trim();
    }

    public File paperFragmentFile() {
        return paperFragment;
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save AntiXray config: " + exception.getMessage());
        }
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public boolean isDetectionEnabled() {
        return isEnabled() && config.getBoolean("detection.enabled", true);
    }

    public long evaluationWindowMillis() {
        return Math.max(1, config.getLong("detection.evaluation-window-seconds", 300)) * 1000L;
    }

    public long veinSuppressionMillis() {
        return Math.max(0, config.getLong("detection.vein-suppression-seconds", 30)) * 1000L;
    }

    public double veinRadiusSquared() {
        double radius = Math.max(0, config.getDouble("detection.vein-radius-blocks", 8));
        return radius * radius;
    }

    public int minimumVeinGroups() {
        return Math.max(2, config.getInt("detection.minimum-vein-groups", 3));
    }

    public long alertCooldownMillis() {
        return Math.max(1, config.getLong("detection.alert-cooldown-seconds", 300)) * 1000L;
    }

    public String alertPermission() {
        return config.getString("alerts.permission", "ssp.antixray.alerts");
    }

    public Set<Material> trackedOres() {
        Set<Material> ores = EnumSet.noneOf(Material.class);
        for (String name : config.getStringList("tracked-ores")) {
            Material material = Material.matchMaterial(name);
            if (material == null || !material.isBlock()) {
                plugin.getLogger().warning("Ignoring invalid AntiXray tracked ore: " + name);
            } else {
                ores.add(material);
            }
        }
        return ores;
    }
}
