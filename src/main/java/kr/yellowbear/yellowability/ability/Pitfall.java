package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 구덩이 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 발밑에 3×3칸, 깊이 4칸 구덩이 (5초), 끝나면 원래 블록으로 (안에 있으면 위로 올라옴) */
public class Pitfall extends Ability {
    static final int SEC = 5, DEPTH = 4;

    public Pitfall() {
        super("pitfall", "구덩이", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "바라보는 적의 발밑에 구덩이를 팜 (최대 15칸, 3×3칸, 깊이 4칸, 5초 동안)\n- 끝나면 원래 블록으로 돌아옴 (안에 있으면 위로 올라옴)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Block feet = t.getLocation().getBlock();
        TempBlocks.Set set = new TempBlocks.Set();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 1; dy <= DEPTH; dy++) {
            Block b = feet.getRelative(dx, -dy, dz);
            if (!b.getType().isAir() && !b.isLiquid()) set.put(b, Material.AIR.createBlockData());
        }
        if (set.size() == 0) return fail(p, "팔 수 있는 땅이 없어요");
        Location c = feet.getLocation().add(0.5, 0, 0.5);
        c.getWorld().playSound(c, Sound.BLOCK_GRAVEL_BREAK, 2f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            set.restore();
            c.getWorld().playSound(c, Sound.BLOCK_GRAVEL_PLACE, 2f, 0.8f);
            for (var e : c.getWorld().getNearbyEntities(c.clone().add(0, -2, 0), 2.5, 3.5, 2.5)) {
                if (!(e instanceof LivingEntity l)) continue;
                Location at = l.getLocation();
                if (at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable()) continue;
                Location up = at.clone();
                up.setY(c.getY());
                while (!(up.getBlock().isPassable() && up.clone().add(0, 1, 0).getBlock().isPassable()) && up.getY() < c.getY() + 10) up.add(0, 1, 0);
                l.teleport(up);
                l.setFallDistance(0);
            }
        }, SEC * 20L);
        return true;
    }
}
