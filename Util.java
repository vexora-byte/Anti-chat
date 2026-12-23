package com.vexora.ac;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.potion.PotionEffectType;

import java.util.EnumSet;
import java.util.Set;

final class Util {

    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private static final double[] OFFSETS = {-0.32, 0.0, 0.32};

    private static final Set<Material> SPECIAL = EnumSet.of(
            Material.COBWEB, Material.SCAFFOLDING, Material.SWEET_BERRY_BUSH,
            Material.POWDER_SNOW, Material.HONEY_BLOCK, Material.SLIME_BLOCK,
            Material.BUBBLE_COLUMN, Material.MOVING_PISTON, Material.PISTON_HEAD,
            Material.PISTON, Material.STICKY_PISTON, Material.BIG_DRIPLEAF,
            Material.SEAGRASS, Material.TALL_SEAGRASS, Material.KELP,
            Material.KELP_PLANT, Material.SEA_PICKLE, Material.TURTLE_EGG
    );

    private Util() {
    }

    static Component c(String s) {
        return LEGACY.deserialize(s);
    }

    static String strip(String s) {
        return s.replaceAll("(?i)&#[0-9a-f]{6}|&[0-9a-fk-orx]", "");
    }

    /** Sunucu tarafinda hesaplanan zemin kontrolu (istemcinin onGround bilgisine guvenmez). */
    static boolean onGround(Location l) {
        World w = l.getWorld();
        if (w == null) {
            return false;
        }
        int by = (int) Math.floor(l.getY() - 0.02);
        for (double ox : OFFSETS) {
            for (double oz : OFFSETS) {
                int bx = (int) Math.floor(l.getX() + ox);
                int bz = (int) Math.floor(l.getZ() + oz);
                Block b = w.getBlockAt(bx, by, bz);
                if (!b.isPassable()) {
                    return true;
                }
                Block below = w.getBlockAt(bx, by - 1, bz);
                Material t = below.getType();
                if (Tag.FENCES.isTagged(t) || Tag.WALLS.isTagged(t) || Tag.FENCE_GATES.isTagged(t)) {
                    double diff = l.getY() - (below.getY() + 1.5);
                    if (diff >= -0.1 && diff <= 0.05) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static boolean isSpecial(Block b) {
        Material m = b.getType();
        if (m.isAir()) {
            return false;
        }
        if (b.isLiquid() || SPECIAL.contains(m)) {
            return true;
        }
        if (Tag.CLIMBABLE.isTagged(m) || Tag.ICE.isTagged(m) || Tag.BEDS.isTagged(m)) {
            return true;
        }
        return b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged();
    }

    /** Oyuncunun cevresinde hareketi etkileyen ozel bloklar var mi (su, merdiven, buz, slime ...). */
    static boolean nearSpecial(Location l) {
        World w = l.getWorld();
        if (w == null) {
            return false;
        }
        int bx = l.getBlockX();
        int by = l.getBlockY();
        int bz = l.getBlockZ();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (isSpecial(w.getBlockAt(bx + x, by + y, bz + z))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static boolean hasSupportEntity(Player p) {
        for (Entity en : p.getNearbyEntities(1.3, 2.0, 1.3)) {
            if (en instanceof Boat || en instanceof Minecart || en instanceof Shulker) {
                return true;
            }
        }
        return false;
    }

    static boolean hasLift(Player p) {
        return p.hasPotionEffect(PotionEffectType.JUMP_BOOST)
                || p.hasPotionEffect(PotionEffectType.LEVITATION)
                || p.hasPotionEffect(PotionEffectType.SLOW_FALLING);
    }
}
