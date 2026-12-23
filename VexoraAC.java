package com.vexora.ac;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VexoraAC extends JavaPlugin {

    private final Map<UUID, PlayerData> dataMap = new ConcurrentHashMap<>();
    private BanManager banManager;
    private ViolationManager violations;
    private volatile double tps = 20.0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        banManager = new BanManager(this);
        violations = new ViolationManager(this);

        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MovementListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CombatListener(this), this);
        Bukkit.getPluginManager().registerEvents(new WorldListener(this), this);

        PluginCommand cmd = getCommand("vac");
        if (cmd != null) {
            ACCommand ac = new ACCommand(this);
            cmd.setExecutor(ac);
            cmd.setTabCompleter(ac);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            data(p);
        }

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            double[] t = Bukkit.getTPS();
            if (t.length > 0) {
                tps = Math.min(20.0, t[0]);
            }
        }, 40L, 40L);

        long sec = Math.max(5L, getConfig().getLong("settings.vl-decay-seconds", 30L));
        double amount = getConfig().getDouble("settings.vl-decay-amount", 1.0);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (PlayerData d : dataMap.values()) {
                d.vl.replaceAll((k, v) -> Math.max(0.0, v - amount));
                d.vl.values().removeIf(v -> v <= 0.0);
                d.flagWindows.keySet().removeIf(k -> !d.vl.containsKey(k));
            }
        }, sec * 20L, sec * 20L);

        getLogger().info("VexoraAC aktif. Hile koruma sistemi calisiyor.");
    }

    public PlayerData data(Player p) {
        return dataMap.computeIfAbsent(p.getUniqueId(), id -> new PlayerData(id, p.getName()));
    }

    public void removeData(UUID id) {
        dataMap.remove(id);
    }

    public BanManager bans() {
        return banManager;
    }

    public ViolationManager violations() {
        return violations;
    }

    public void reloadAll() {
        reloadConfig();
        banManager.load();
    }

    /** Yetkili veya yaratici/izleyici modundaki oyuncular kontrol edilmez. */
    public boolean isBypass(Player p, PlayerData d, long now) {
        if (now - d.permChecked > 5000L) {
            d.bypass = p.hasPermission("vexorac.bypass");
            d.permChecked = now;
        }
        if (d.bypass) {
            return true;
        }
        GameMode gm = p.getGameMode();
        return gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR;
    }

    /** Hareket kontrolleri icin genel muafiyetler. */
    public boolean isExempt(Player p, PlayerData d, long now) {
        if (isBypass(p, d, now)) {
            return true;
        }
        if (now < d.exemptUntil) {
            return true;
        }
        if (p.getAllowFlight() || p.isFlying() || p.isInsideVehicle() || p.isGliding()
                || p.isRiptiding() || p.isSleeping() || p.isDead()) {
            return true;
        }
        if (tps < getConfig().getDouble("settings.min-tps", 17.0)) {
            return true;
        }
        return p.getPing() > getConfig().getInt("settings.max-ping", 500);
    }
}
