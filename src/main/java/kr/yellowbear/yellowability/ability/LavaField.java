package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 용암 지대 (SS, 1.6.0): 철괴 우클릭 = 바라보는 곳(15칸)의 바닥을 반경 3칸 용암으로 5초 동안, 끝나면 원래 블록으로. 패시브: 화염·용암 피해 없음 */
public class LavaField extends Ability {
    static final int RANGE = 15, SEC = 5, R = 3;

    public LavaField() {
        super("lavafield", "용암 지대", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 곳의 바닥을 용암으로 바꿈 (최대 " + RANGE + "칸, 반경 3칸, 5초 동안)\n- 같은 팀도 용암 피해를 받음\n- 끝나면 원래 블록으로 돌아옴",
                "화염·용암 피해 없음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), RANGE, org.bukkit.FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null) return fail(p, RANGE + "칸 안의 바닥을 바라봐 주세요");
        Block c = r.getHitBlock();
        TempBlocks.Set set = new TempBlocks.Set();
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            if (dx * dx + dz * dz > R * R + 1) continue;
            for (int dy = 2; dy >= -2; dy--) { // 그 자리의 맨 위 바닥 블록
                Block b = c.getRelative(dx, dy, dz);
                if (!b.getType().isSolid() || !b.getRelative(0, 1, 0).isPassable() || b.getRelative(0, 1, 0).isLiquid()) continue;
                set.put(b, Material.LAVA.createBlockData());
                break;
            }
        }
        if (set.size() == 0) return fail(p, "용암으로 바꿀 바닥이 없어요");
        Location at = c.getLocation().add(0.5, 1, 0.5);
        p.getWorld().playSound(at, Sound.ITEM_BUCKET_EMPTY_LAVA, 1.5f, 0.8f);
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin(), () -> { set.restore(); Fx.unstick(at, R + 1); at.getWorld().playSound(at, Sound.BLOCK_LAVA_EXTINGUISH, 1f, 1f); }, SEC * 20L);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> { e.setCancelled(true); p.setFireTicks(0); } default -> { } }
    }
}
