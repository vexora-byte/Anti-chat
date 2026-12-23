package com.vexora.ac;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;

public final class ConnectionListener implements Listener {

    private final VexoraAC plugin;

    public ConnectionListener(VexoraAC plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (plugin.bans().isBanned(e.getUniqueId())) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.bans().screen(e.getUniqueId()));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        d.exempt(System.currentTimeMillis(), 3000L);
        d.resetMovement(e.getPlayer().getLocation().getY());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.removeData(e.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        d.exempt(System.currentTimeMillis(), 2500L);
        d.lastMoveTime = 0L;
        d.resetMovement(e.getTo().getY());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        d.exempt(System.currentTimeMillis(), 3000L);
        d.lastMoveTime = 0L;
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        d.exempt(System.currentTimeMillis(), 3000L);
        d.lastMoveTime = 0L;
    }

    @EventHandler
    public void onVelocity(PlayerVelocityEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        long now = System.currentTimeMillis();
        d.exempt(now, 1500L);
        d.airExempt(now, 3000L);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) {
            return;
        }
        long now = System.currentTimeMillis();
        PlayerData d = plugin.data(p);
        switch (e.getCause()) {
            case FALL -> {
            }
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> {
                d.exempt(now, 1500L);
                d.airExempt(now, 3500L);
            }
            default -> d.exempt(now, 1200L);
        }
    }

    @EventHandler
    public void onGameMode(PlayerGameModeChangeEvent e) {
        plugin.data(e.getPlayer()).exempt(System.currentTimeMillis(), 3000L);
    }

    @EventHandler
    public void onToggleFlight(PlayerToggleFlightEvent e) {
        plugin.data(e.getPlayer()).exempt(System.currentTimeMillis(), 3000L);
    }

    @EventHandler
    public void onRiptide(PlayerRiptideEvent e) {
        PlayerData d = plugin.data(e.getPlayer());
        long now = System.currentTimeMillis();
        d.exempt(now, 4000L);
        d.airExempt(now, 4000L);
    }

    @EventHandler
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.getEntity() instanceof Player p && !e.isGliding()) {
            PlayerData d = plugin.data(p);
            long now = System.currentTimeMillis();
            d.exempt(now, 2500L);
            d.airExempt(now, 3000L);
        }
    }

    @EventHandler
    public void onVehicleExit(VehicleExitEvent e) {
        if (e.getExited() instanceof Player p) {
            PlayerData d = plugin.data(p);
            long now = System.currentTimeMillis();
            d.exempt(now, 2500L);
            d.airExempt(now, 3000L);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent e) {
        long now = System.currentTimeMillis();
        for (Player p : e.getLocation().getNearbyPlayers(12.0)) {
            PlayerData d = plugin.data(p);
            d.exempt(now, 1500L);
            d.airExempt(now, 3500L);
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        EntityType t = e.getEntity().getType();
        if (t == EntityType.WIND_CHARGE || t == EntityType.BREEZE_WIND_CHARGE) {
            long now = System.currentTimeMillis();
            for (Player p : e.getEntity().getLocation().getNearbyPlayers(8.0)) {
                PlayerData d = plugin.data(p);
                d.exempt(now, 1500L);
                d.airExempt(now, 4000L);
            }
        }
    }
}
