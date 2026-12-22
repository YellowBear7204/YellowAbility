package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;

import java.util.HashMap;
import java.util.Map;

/** 포세이돈 해일의 물: 빈 자리(공기·풀 등)에만 놓고, 흐르지 않으며, 치우면 원래 블록으로 되돌림 */
public final class TideWater implements Listener {
    private static final Map<Block, BlockData> WATER = new HashMap<>();

    /** 놓을 수 있으면 물을 놓고 true */
    public static boolean put(Block b) {
        if (WATER.containsKey(b)) return true;
        Material m = b.getType();
        if (!(m.isAir() || (b.isPassable() && !b.isLiquid() && m != Material.FIRE && !m.name().endsWith("_PORTAL")))) return false;
        if (!b.getWorld().getWorldBorder().isInside(b.getLocation())) return false;
        var ar = YellowAbility.get().arena();
        if (ar.center() != null && ar.center().getWorld() == b.getWorld() && !ar.inZone(b.getX() + 0.5, b.getZ() + 0.5)) return false; // 빨간 유리 너머
        YellowAbility.get().restore().record(b);
        WATER.put(b, b.getBlockData());
        b.setType(Material.WATER, false);
        return true;
    }

    /** 물을 치우고 원래 블록으로 */
    public static void take(Block b) {
        BlockData was = WATER.remove(b);
        if (was != null && b.getType() == Material.WATER) b.setBlockData(was, false);
    }

    public static void clearAll() { for (Block b : new java.util.ArrayList<>(WATER.keySet())) take(b); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { if (WATER.containsKey(e.getBlock())) e.setCancelled(true); }
}
