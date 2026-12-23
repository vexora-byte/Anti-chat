package com.vexora.ac;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.util.RayTraceResult;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public final class WorldListener implements Listener {

    private static final Set<Material> BASE = EnumSet.of(
            Material.STONE, Material.DEEPSLATE, Material.NETHERRACK, Material.GRANITE,
            Material.DIORITE, Material.ANDESITE, Material.TUFF);
    private static final Set<Material> RARE = EnumSet.of(
            Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE, Material.ANCIENT_DEBRIS);

    private final VexoraAC plugin;

    public WorldListener(VexoraAC plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(BlockDamageEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        d.digLoc = e.getBlock().getLocation();
        d.digStart = System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data(p);
        long now = System.currentTimeMillis();
        if (plugin.isBypass(p, d, now)) {
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        boolean setback = cfg.getBoolean("settings.setback", true);
        Block b = e.getBlock();

        // --- NUKER ---
        d.breakTimes.addLast(now);
        while (!d.breakTimes.isEmpty() && now - d.breakTimes.peekFirst() > 1000L) {
            d.breakTimes.pollFirst();
        }
        int burst = 0;
        for (long t : d.breakTimes) {
            if (now - t <= 60L) {
                burst++;
            }
        }
        if (d.breakTimes.size() > cfg.getInt("checks.nuker.max-per-second", 18)
                || burst >= cfg.getInt("checks.nuker.max-burst", 4)) {
            plugin.violations().flag(p, "nuker", 2.0,
                    "saniyede=" + d.breakTimes.size() + " ani=" + burst);
            if (setback) {
                e.setCancelled(true);
            }
            return;
        }

        // --- FASTBREAK ---
        float speed = b.getBreakSpeed(p);
        if (speed > 0.0f && speed < 1.0f) {
            double expectedMs = Math.ceil(1.0 / speed) * 50.0;
            if (d.digLoc != null && d.digLoc.equals(b.getLocation())) {
                long elapsed = now - d.digStart;
                if (elapsed < expectedMs * cfg.getDouble("checks.fastbreak.min-ratio", 0.5)) {
                    if (d.addBuffer("fastbreak", 1.0) >= 2.0) {
                        d.resetBuffer("fastbreak");
                        plugin.violations().flag(p, "fastbreak", 2.0,
                                String.format(Locale.ROOT, "sure=%dms beklenen=%.0fms", elapsed, expectedMs));
                        if (setback) {
                            e.setCancelled(true);
                            return;
                        }
                    }
                } else {
                    d.addBuffer("fastbreak", -0.5);
                }
            } else if (d.addBuffer("nodig", 1.0) >= 3.0) {
                d.resetBuffer("nodig");
                plugin.violations().flag(p, "fastbreak", 2.0, "kazma baslamadan kirma");
                if (setback) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        // --- X-RAY (oran takibi) ---
        if (now - d.xrayWindowStart > 3_600_000L) {
            d.xrayWindowStart = now;
            d.baseMined = 0;
            d.rareMined = 0;
        }
        Material m = b.getType();
        if (BASE.contains(m)) {
            d.baseMined++;
        } else if (RARE.contains(m)) {
            d.rareMined++;
            if (d.baseMined >= cfg.getInt("checks.xray.min-stone", 120)
                    && d.rareMined >= cfg.getInt("checks.xray.min-rare", 6)) {
                double ratio = d.rareMined / (double) (d.baseMined + d.rareMined);
                if (ratio > cfg.getDouble("checks.xray.max-ratio", 0.10)) {
                    plugin.violations().flag(p, "xray", 2.0,
                            String.format(Locale.ROOT, "nadir=%d tas=%d oran=%.2f", d.rareMined, d.baseMined, ratio));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        PlayerData d = plugin.data(p);
        long now = System.currentTimeMillis();
        if (plugin.isBypass(p, d, now)) {
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        boolean setback = cfg.getBoolean("settings.setback", true);

        // --- FASTPLACE ---
        d.placeTimes.addLast(now);
        while (!d.placeTimes.isEmpty() && now - d.placeTimes.peekFirst() > 1000L) {
            d.placeTimes.pollFirst();
        }
        if (d.placeTimes.size() > cfg.getInt("checks.fastplace.max-per-second", 16)) {
            plugin.violations().flag(p, "fastplace", 1.5, "saniyede=" + d.placeTimes.size());
            if (setback) {
                e.setCancelled(true);
            }
            return;
        }

        // --- SCAFFOLD: baktigi yere degil baska yere blok koyma ---
        Block against = e.getBlockAgainst();
        if (against.isLiquid()) {
            return;
        }
        RayTraceResult r = p.rayTraceBlocks(6.0);
        if (r == null || r.getHitBlock() == null || !r.getHitBlock().equals(against)) {
            if (d.addBuffer("scaffold", 1.0) >= cfg.getDouble("checks.scaffold.buffer", 6.0)) {
                d.resetBuffer("scaffold");
                plugin.violations().flag(p, "scaffold", 1.5, "bakmadan blok koyuyor");
                if (setback) {
                    e.setCancelled(true);
                }
            }
        } else {
            d.addBuffer("scaffold", -1.0);
        }
    }
}
