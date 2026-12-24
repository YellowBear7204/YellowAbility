package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockIgniteEvent;

import java.util.HashSet;
import java.util.Set;

/** 운석이 남기는 불: 번지지 않고 블록을 태우지 않으며, 저절로 꺼지지 않음 (게임이 끝나면 지움) */
public final class MeteorFire implements Listener {
    private static final Set<Block> FIRES = new HashSet<>();

    /** 운석 폭발: 블록은 부수되(맵은 경기 끝에 되돌림) 아이템은 안 떨어뜨리고, 폭발이 직접 주는 피해는 없앰 (피해는 능력이 따로 줌) */
    private static boolean blasting;
    public static void blast(Location at, float power) {
        blasting = true;
        try { at.getWorld().createExplosion(at, power, false, true); } finally { blasting = false; }
    }

    /** 그릇 모양 구덩이: 가로 반지름 radius, 가운데 깊이 depth (가장자리로 갈수록 얕게). 아이템 없음, 경기 끝에 되돌림, 자기장 밖·단단한 블록(기반암 등)은 안 부숨 */
    public static int crater(Location at, int radius, int depth) { return crater(at, radius, depth, 0, null); }

    /** 1.2.1: minDepth = 가장자리(반지름 끝)도 최소 이만큼 팜, before 가 있으면 블록을 지우기 전에 부름 (자폭: 아이템으로 떨어뜨림) */
    public static int crater(Location at, int radius, int depth, int minDepth, java.util.function.Consumer<Block> before) {
        var rm = kr.yellowbear.yellowability.YellowAbility.get().restore();
        var wb = at.getWorld().getWorldBorder();
        Block base = at.getBlock();
        int n = 0;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double r2 = (dx * dx + dz * dz) / (double) (radius * radius);
            if (r2 > 1) continue;
            int d = Math.max(minDepth, (int) Math.round(depth * (1 - r2)));
            for (int dy = 2; dy >= -d; dy--) { // 땅 위 2칸 + 아래 d칸
                Block b = base.getRelative(dx, dy, dz);
                Material m = b.getType();
                if (m.isAir() || m == Material.BEDROCK || m == Material.BARRIER || m.getHardness() < 0 || !wb.isInside(b.getLocation())) continue;
                if (b.getY() <= b.getWorld().getMinHeight()) continue;
                rm.recordWithNeighbours(b);
                if (before != null) before.accept(b);
                b.setType(Material.AIR, false);
                n++;
            }
        }
        return n;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlast(org.bukkit.event.block.BlockExplodeEvent e) {
        if (!blasting) return;
        e.setYield(0);
        e.blockList().removeIf(b -> !b.getWorld().getWorldBorder().isInside(b.getLocation())); // 자기장 밖은 안 부숨
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBlastHurt(org.bukkit.event.entity.EntityDamageEvent e) {
        if (blasting && (e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION || e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)) e.setCancelled(true);
    }

    /** center 주변 radius 칸, 땅 위 빈 칸에 불 */
    public static int place(Location center, double radius) {
        Set<Block> mine = new HashSet<>();
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz > radius * radius || Math.random() > 0.35) continue; // 고르게 흩어지게 약 35%
            Block top = null;
            for (int dy = 3; dy >= -7; dy--) { // 폭발로 파인 구덩이 바닥까지
                Block b = center.getBlock().getRelative(dx, dy, dz);
                if (b.getType().isAir() && b.getRelative(0, -1, 0).getType().isSolid()) { top = b; break; }
            }
            if (top == null || !center.getWorld().getWorldBorder().isInside(top.getLocation())) continue;
            kr.yellowbear.yellowability.YellowAbility.get().restore().record(top); // 1.3.1
            top.setType(Material.FIRE, false);
            mine.add(top);
        }
        FIRES.addAll(mine);
        return mine.size();
    }

    public static void clearAll() {
        for (Block b : FIRES) if (b.getType() == Material.FIRE) b.setType(Material.AIR, false);
        FIRES.clear();
    }

    private static boolean ours(Block b) { return b != null && !FIRES.isEmpty() && FIRES.contains(b); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpread(BlockIgniteEvent e) { if (e.getCause() == BlockIgniteEvent.IgniteCause.SPREAD && ours(e.getIgnitingBlock())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { if (ours(e.getIgnitingBlock())) e.setCancelled(true); }

    /** 저절로 꺼지지 않게 */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) { if (ours(e.getBlock())) e.setCancelled(true); }
}
