package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 알리바바 (B, 1.6.0): 철괴 우클릭 = 바라보는 벽에 구멍 (3×3칸, 깊이 4칸, 5초), 끝나면 원래 블록 (안에 있으면 밀려 나옴) */
public class Alibaba extends Ability {
    static final int SEC = 5;

    public Alibaba() {
        super("alibaba", "알리바바", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "바라보는 벽에 구멍을 엶 (3×3칸, 깊이 4칸, 5초 동안)\n- 끝나면 원래 블록으로 돌아옴 (안에 있으면 밀려 나옴)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 6, org.bukkit.FluidCollisionMode.NEVER, true);
        if (r == null || r.getHitBlock() == null || r.getHitBlockFace() == null) return fail(p, "가까운 벽을 바라봐 주세요");
        BlockFace in = r.getHitBlockFace().getOppositeFace();
        Block c = r.getHitBlock();
        boolean vertical = in == BlockFace.UP || in == BlockFace.DOWN;
        TempBlocks.Set set = new TempBlocks.Set();
        for (int depth = 0; depth < 4; depth++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            Block x = c.getRelative(in, depth);
            if (vertical) x = x.getRelative(a, 0, b);
            else if (in == BlockFace.NORTH || in == BlockFace.SOUTH) x = x.getRelative(a, b, 0);
            else x = x.getRelative(0, b, a);
            if (!x.getType().isAir() && !x.isLiquid()) set.put(x, Material.AIR.createBlockData());
        }
        if (set.size() == 0) return fail(p, "열 수 있는 벽이 없어요");
        Location at = c.getLocation().add(0.5, 0.5, 0.5);
        at.getWorld().playSound(at, Sound.BLOCK_PISTON_EXTEND, 1.5f, 0.6f);
        Location out = r.getHitPosition().toLocation(p.getWorld()).add(r.getHitBlockFace().getDirection().multiply(1.2));
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            set.restore();
            at.getWorld().playSound(at, Sound.BLOCK_PISTON_CONTRACT, 1.5f, 0.6f);
            for (var e : at.getWorld().getNearbyEntities(at.clone().add(in.getDirection().multiply(2)), 3, 3, 3)) {
                if (!(e instanceof LivingEntity l)) continue;
                Location lo = l.getLocation();
                if (lo.getBlock().isPassable() && lo.clone().add(0, 1, 0).getBlock().isPassable()) continue;
                Location to = Fx.free(out.clone());
                to.setYaw(lo.getYaw()); to.setPitch(lo.getPitch());
                l.teleport(to);
            }
        }, SEC * 20L);
        return true;
    }
}
