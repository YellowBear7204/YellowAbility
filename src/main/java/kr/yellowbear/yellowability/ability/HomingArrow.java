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

/** 유도 화살 (1.3.2: 따라가는 화살에서 이름 바꿈) */
public class HomingArrow extends Ability {
    public HomingArrow() {
        super("homingarrow", "유도 화살", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "쏜 화살이 가장 가까운 적 쪽으로 휘어짐\n- 화살에서 12칸 안, 앞쪽 120° 안의 적\n- 가까울수록 더 세게 꺾임\n- 4초 동안 따라감", null);
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return false;
        repeat(p, 1, 80, i -> {
            if (!a.isValid() || a.isInBlock()) return false;
            Vector v = a.getVelocity();
            double speed = Math.max(0.8, v.length());
            Vector best = null;
            double near = 12;
            for (LivingEntity t : enemies(p, a.getLocation(), 12)) {
                Vector d = t.getLocation().add(0, t.getHeight() * 0.6, 0).toVector().subtract(a.getLocation().toVector());
                if (d.length() < near && d.length() > 0.01 && d.angle(v) < Math.PI / 3) { near = d.length(); best = d; }
            }
            if (best != null) { // 가까울수록 세게 꺾음
                double w = 0.4 + 0.5 * (1 - near / 12);
                a.setVelocity(v.multiply(1 - w).add(best.normalize().multiply(speed * w)).normalize().multiply(speed));
            }
            a.getWorld().spawnParticle(Particle.END_ROD, a.getLocation(), 1, 0, 0, 0, 0);
            return true;
        });
        return true;
    }
}
