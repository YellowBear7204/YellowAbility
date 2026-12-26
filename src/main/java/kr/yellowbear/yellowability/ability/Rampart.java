package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** 성벽 (A, 1.6.0): 철괴 우클릭 = 바라보는 곳(10칸)에 돌벽 (폭 5 × 높이 3, 6초), 빈 칸에만, 부술 수 없음 */
public class Rampart extends Ability {
    static final int RANGE = 10, SEC = 6;

    public Rampart() {
        super("rampart", "성벽", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "바라보는 곳에 돌벽을 세움 (최대 " + RANGE + "칸, 폭 5 × 높이 3, 6초 동안)\n- 빈 칸에만 생기고, 끝나면 사라짐\n- 벽은 부술 수 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector dir = p.getEyeLocation().getDirection();
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), dir, RANGE, org.bukkit.FluidCollisionMode.NEVER, true);
        Location c = r != null ? r.getHitPosition().toLocation(p.getWorld()).subtract(dir.clone().multiply(0.5)) : p.getEyeLocation().add(dir.clone().multiply(RANGE));
        Block base = c.getBlock();
        for (int k = 0; k < 4 && base.getRelative(0, -1, 0).isPassable(); k++) base = base.getRelative(0, -1, 0);
        Vector flat = dir.clone().setY(0);
        if (flat.lengthSquared() < 0.01) flat = new Vector(0, 0, 1);
        boolean alongX = Math.abs(flat.getZ()) >= Math.abs(flat.getX()); // 바라보는 방향에 가로로
        TempBlocks.Set set = new TempBlocks.Set();
        for (int w = -2; w <= 2; w++) for (int h = 0; h < 3; h++) {
            Block b = base.getRelative(alongX ? w : 0, h, alongX ? 0 : w);
            if (!b.getType().isAir() && b.getType() != Material.SHORT_GRASS && b.getType() != Material.SNOW) continue;
            BoundingBox box = BoundingBox.of(b);
            if (!b.getWorld().getNearbyEntities(box, e -> e instanceof LivingEntity).isEmpty()) continue; // 사람을 가두지 않게
            set.put(b, Material.STONE_BRICKS.createBlockData());
        }
        if (set.size() == 0) return fail(p, "벽을 세울 빈 칸이 없어요");
        Location at = base.getLocation().add(0.5, 1, 0.5);
        at.getWorld().playSound(at, Sound.BLOCK_STONE_PLACE, 2f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { set.restore(); Fx.unstick(at, 4); at.getWorld().playSound(at, Sound.BLOCK_STONE_BREAK, 1.5f, 0.8f); }, SEC * 20L);
        return true;
    }
}
