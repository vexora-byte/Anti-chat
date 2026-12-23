package com.vexora.ac;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.Locale;

public final class CombatListener implements Listener {

    private final VexoraAC plugin;

    public CombatListener(VexoraAC plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) {
            return;
        }
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        PlayerData d = plugin.data(p);
        long now = System.currentTimeMillis();
        if (p.getInventory().getItemInMainHand().getType() == Material.MACE) {
            d.airExempt(now, 4000L);
        }
        if (plugin.isBypass(p, d, now)) {
            return;
        }

        FileConfiguration cfg = plugin.getConfig();
        boolean setback = cfg.getBoolean("settings.setback", true);
        Entity target = e.getEntity();
        Location eye = p.getEyeLocation();
        BoundingBox box = target.getBoundingBox();

        // --- REACH ---
        double dist = distanceToBox(eye.toVector(), box);
        double ping = Math.min(Math.max(p.getPing(), 0), 300);
        double limit = cfg.getDouble("checks.reach.max-distance", 3.0)
                + cfg.getDouble("checks.reach.tolerance", 1.0)
                + ping / 1000.0 * 3.0;
        if (dist > limit) {
            plugin.violations().flag(p, "reach", 1.0 + Math.min(3.0, dist - limit),
                    String.format(Locale.ROOT, "mesafe=%.2f limit=%.2f", dist, limit));
            if (setback) {
                e.setCancelled(true);
            }
            return;
        }

        // --- KILLAURA: bakmadan vurma ---
        Vector toTarget = box.getCenter().subtract(eye.toVector());
        if (toTarget.length() >= cfg.getDouble("checks.killaura.min-distance", 2.0)) {
            double angle = Math.toDegrees(eye.getDirection().angle(toTarget));
            if (angle > cfg.getDouble("checks.killaura.max-angle", 55.0)) {
                if (d.addBuffer("ka-angle", 1.0) >= 4.0) {
                    d.resetBuffer("ka-angle");
                    plugin.violations().flag(p, "killaura", 2.0,
                            String.format(Locale.ROOT, "aci=%.0f", angle));
                    if (setback) {
                        e.setCancelled(true);
                        return;
                    }
                }
            } else {
                d.addBuffer("ka-angle", -0.5);
            }
        }

        // --- KILLAURA: kisa surede cok oyuncuya vurma ---
        if (target instanceof Player victim) {
            long window = cfg.getLong("checks.killaura.multi-window-ms", 300L);
            d.recentTargets.put(victim.getUniqueId(), now);
            d.recentTargets.values().removeIf(t -> now - t > window);
            if (d.recentTargets.size() >= cfg.getInt("checks.killaura.multi-targets", 3)) {
                plugin.violations().flag(p, "killaura", 3.0,
                        "coklu hedef (" + d.recentTargets.size() + ")");
                d.recentTargets.clear();
                if (setback) {
                    e.setCancelled(true);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        Player p = e.getPlayer();
        PlayerData d = plugin.data(p);
        long now = System.currentTimeMillis();
        if (plugin.isBypass(p, d, now)) {
            return;
        }
        d.clicks.addLast(now);
        while (!d.clicks.isEmpty() && now - d.clicks.peekFirst() > 1000L) {
            d.clicks.pollFirst();
        }
        int max = plugin.getConfig().getInt("checks.autoclicker.max-cps", 22);
        if (d.clicks.size() > max) {
            plugin.violations().flag(p, "autoclicker", 1.0, "cps=" + d.clicks.size());
        }
    }

    private static double distanceToBox(Vector p, BoundingBox b) {
        double cx = Math.max(b.getMinX(), Math.min(p.getX(), b.getMaxX()));
        double cy = Math.max(b.getMinY(), Math.min(p.getY(), b.getMaxY()));
        double cz = Math.max(b.getMinZ(), Math.min(p.getZ(), b.getMaxZ()));
        double dx = p.getX() - cx;
        double dy = p.getY() - cy;
        double dz = p.getZ() - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
