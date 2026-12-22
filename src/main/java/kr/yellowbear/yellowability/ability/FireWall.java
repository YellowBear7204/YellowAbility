package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 불의 장막 (A): 불의 벽 */
public class FireWall extends Ability {
    public FireWall() {
        super("firewall", "불의 장막", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, 5,
                "바라보는 곳(최대 12칸)에 너비 7칸 불의 벽을 5초 동안 세움. 닿은 적은 0.5초마다 피해 1.5 + 불 3초 (블록은 안 탐)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location at;
        LivingEntity t0 = aim(p, target, 12);
        if (t0 != null) at = t0.getLocation();
        else {
            Block b = p.getTargetBlockExact(12);
            at = b != null ? b.getLocation().add(0.5, 1, 0.5) : p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(12));
        }
        double yaw = Math.toRadians(p.getLocation().getYaw());
        Vector side = new Vector(Math.cos(yaw), 0, Math.sin(yaw)); // 바라보는 쪽과 직각
        World w = at.getWorld();
        w.playSound(at, Sound.ITEM_FIRECHARGE_USE, 1f, 0.7f);
        repeat(p, 5, duration() * 4, i -> {
            for (double k = -3.5; k <= 3.5; k += 0.5) w.spawnParticle(Particle.FLAME, at.clone().add(side.clone().multiply(k)).add(0, 1, 0), 3, 0.1, 0.8, 0.1, 0.005);
            if (i % 2 == 0) for (LivingEntity t : enemies(p, at, 5)) {
                Vector d = t.getLocation().toVector().subtract(at.toVector());
                double along = d.dot(side), off = d.clone().setY(0).subtract(side.clone().multiply(along)).length();
                if (Math.abs(along) <= 3.8 && off <= 1 && Math.abs(d.getY()) <= 2.5 && sting(p, t, 1.5)) t.setFireTicks(Math.max(t.getFireTicks(), 60));
            }
            return true;
        });
        return true;
    }
}
