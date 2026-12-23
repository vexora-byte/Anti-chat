package com.vexora.ac;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Locale;

public final class MovementListener implements Listener {

    private final VexoraAC plugin;

    public MovementListener(VexoraAC plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null || from.getWorld() != to.getWorld()) {
            return;
        }
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) {
            return;
        }

        Player p = e.getPlayer();
        PlayerData d = plugin.data(p);
        FileConfiguration cfg = plugin.getConfig();
        long now = System.currentTimeMillis();
        boolean setback = cfg.getBoolean("settings.setback", true);

        // Timer icin zaman bakiyesi
        long delta = d.lastMoveTime == 0L ? 50L : now - d.lastMoveTime;
        d.lastMoveTime = now;
        d.timerBalance = Math.min(d.timerBalance + (delta - 50.0),
                cfg.getDouble("checks.timer.max-credit-ms", 3000.0));

        if (plugin.isExempt(p, d, now)) {
            d.resetMovement(to.getY());
            return;
        }

        // --- TIMER ---
        if (d.timerBalance < -cfg.getDouble("checks.timer.threshold-ms", 400.0)) {
            plugin.violations().flag(p, "timer", 2.0,
                    String.format(Locale.ROOT, "bakiye=%.0fms", d.timerBalance));
            d.timerBalance = 0.0;
            if (setback) {
                e.setCancelled(true);
                return;
            }
        }

        double dy = to.getY() - from.getY();
        double horiz = Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
        boolean ground = Util.onGround(to);
        boolean prevGround = d.wasGround;
        d.wasGround = ground;
        boolean clientGround = p.isOnGround();
        boolean airExempt = now < d.airExemptUntil;
        boolean lift = Util.hasLift(p);

        if (ground) {
            if (!prevGround && Util.nearSpecial(to)) {
                // slime, bal blogu, yatak gibi ziplatan bloklara inis
                d.airExempt(now, 4000L);
            }
            d.airTicks = 0;
            d.groundY = to.getY();
            if (now - d.lastFlag > 2000L) {
                d.lastSafe = to.clone();
            }
            d.nofallMismatch = 0;
        } else {
            d.airTicks++;
        }

        boolean cancel = false;
        Location setbackTo = null;

        // --- JESUS (suda yurume) ---
        if (!ground) {
            World w = to.getWorld();
            Block under = w.getBlockAt(to.getBlockX(), (int) Math.floor(to.getY() - 0.3), to.getBlockZ());
            Block feet = w.getBlockAt(to.getBlockX(), to.getBlockY(), to.getBlockZ());
            if (under.getType() == Material.WATER && feet.getType().isAir()
                    && horiz > 0.08 && Math.abs(dy) < 0.012) {
                if (++d.jesusTicks >= 8) {
                    d.jesusTicks = 0;
                    plugin.violations().flag(p, "jesus", 2.0, "suyun ustunde yuruyor");
                    cancel = true;
                }
            } else {
                d.jesusTicks = 0;
            }
        } else {
            d.jesusTicks = 0;
        }

        // --- FLY (havada asili kalma / cok yuksek ziplama) ---
        if (!ground && !airExempt && !lift) {
            int hoverTicks = cfg.getInt("checks.fly.hover-ticks", 12);
            if (d.airTicks > hoverTicks && dy > -0.04) {
                if (!lazyExempt(p, d, to, now)) {
                    plugin.violations().flag(p, "fly", 1.0,
                            String.format(Locale.ROOT, "havada asili dy=%.3f", dy));
                    cancel = true;
                    setbackTo = d.lastSafe;
                }
            } else if (!Double.isNaN(d.groundY)
                    && to.getY() - d.groundY > cfg.getDouble("checks.fly.max-jump-height", 1.45)) {
                if (!lazyExempt(p, d, to, now)) {
                    plugin.violations().flag(p, "fly", 2.0,
                            String.format(Locale.ROOT, "yukseklik=%.2f", to.getY() - d.groundY));
                    cancel = true;
                    setbackTo = d.lastSafe;
                }
            }
        }

        // --- STEP (tek adimda yukari cikma) ---
        if (prevGround && !airExempt && !lift
                && dy > cfg.getDouble("checks.step.max-step", 0.8)) {
            if (!lazyExempt(p, d, to, now)) {
                plugin.violations().flag(p, "step", 2.0, String.format(Locale.ROOT, "dy=%.2f", dy));
                cancel = true;
            }
        }

        // --- NOFALL (istemci yerde diyor, sunucu havada goruyor) ---
        if (!ground && !airExempt && clientGround && dy < -0.25) {
            if (++d.nofallMismatch >= 3 && !lazyExempt(p, d, to, now)) {
                plugin.violations().flag(p, "nofall", 1.0, "sahte onGround");
                cancel = true;
                d.nofallMismatch = 0;
            }
        } else if (ground || !clientGround) {
            d.nofallMismatch = 0;
        }

        // --- SPEED (yatay hiz) ---
        if (!airExempt) {
            double limit = speedLimit(p, cfg);
            if (horiz > limit) {
                double buf = d.addBuffer("speed", 1.0);
                if (buf >= cfg.getDouble("checks.speed.buffer", 3.0)) {
                    if (!lazyExempt(p, d, to, now)) {
                        double over = Math.min(3.0, (horiz / limit - 1.0) * 4.0);
                        plugin.violations().flag(p, "speed", 1.0 + over,
                                String.format(Locale.ROOT, "hiz=%.2f limit=%.2f", horiz, limit));
                        cancel = true;
                    }
                    d.resetBuffer("speed");
                }
            } else {
                d.addBuffer("speed", -0.25);
            }
        }

        if (cancel && setback) {
            if (setbackTo != null && setbackTo.getWorld() == to.getWorld()) {
                e.setTo(setbackTo.clone());
            } else {
                e.setCancelled(true);
            }
        }
    }

    private double speedLimit(Player p, FileConfiguration cfg) {
        double limit = cfg.getDouble("checks.speed.max-horizontal", 0.55);
        limit *= Math.max(0.5, p.getWalkSpeed() / 0.2);
        PotionEffect speed = p.getPotionEffect(PotionEffectType.SPEED);
        if (speed != null) {
            limit *= 1.0 + 0.2 * (speed.getAmplifier() + 1);
        }
        return limit;
    }

    /** Su, merdiven, buz, slime, tekne gibi durumlarda yanlis alarmi onler. */
    private boolean lazyExempt(Player p, PlayerData d, Location loc, long now) {
        if (Util.nearSpecial(loc) || Util.hasSupportEntity(p)) {
            d.airExempt(now, 1500L);
            d.airTicks = 0;
            return true;
        }
        return false;
    }
}
