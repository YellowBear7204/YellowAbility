package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/** 핀볼 (S, 1.6.0): 철괴로 적 타격 = 공처럼 튕겨 날림. 벽에 부딪힐 때마다 피해 3 + 다시 튕김 (최대 3번), 날아가다 다른 적과 부딪히면 둘 다 피해 4. 3초 */
public class Pinball extends Ability {
    public Pinball() {
        super("pinball", "핀볼", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 30, 0,
                "철괴로 때린 적을 공처럼 튕겨 날림\n- 벽에 부딪힐 때마다 피해 3 + 다시 튕김 (최대 3번)\n- 날아가다 다른 적과 부딪히면 둘 다 피해 4\n- 3초가 지나면 끝남",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (target == null || !hostile(p, target)) return false;
        LivingEntity t = target;
        Vector v = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (v.lengthSquared() < 0.01) v = p.getLocation().getDirection().setY(0);
        Vector[] vel = {v.normalize().multiply(0.9)}; // 1.6.0: 한 번 밀고 끝나지 않고 3초 동안 공처럼 굴러감 (조금씩 느려짐)
        if (!shove(p, t, vel[0].clone().setY(0.3))) return true;
        int[] bounces = {0};
        Set<LivingEntity> bumped = new HashSet<>();
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.5f, 1.6f);
        repeat(p, 1, 60, i -> {
            if (!t.isValid() || t.isDead()) return false;
            if (!hostile(p, t)) return false; // 1.6.2: 무적이 되거나 더 이상 적이 아니면 굴러가기를 멈춤
            if (i < 2) return true;
            t.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 0.5, 0), 2, 0.2, 0.2, 0.2, 0);
            if (vel[0].lengthSquared() < 0.0025) return false;
            Vector h = vel[0].clone().setY(0).normalize();
            Block ahead = t.getLocation().add(h.clone().multiply(0.7)).add(0, 0.5, 0).getBlock();
            if (!ahead.isPassable() && bounces[0] < 3) {
                bounces[0]++;
                // 부딪힌 면에 따라 반사 (x 또는 z 성분 반전)
                Block ax = t.getLocation().add(h.getX() * 0.7, 0.5, 0).getBlock(), az = t.getLocation().add(0, 0.5, h.getZ() * 0.7).getBlock();
                if (!ax.isPassable()) vel[0].setX(-vel[0].getX());
                if (!az.isPassable()) vel[0].setZ(-vel[0].getZ());
                if (ax.isPassable() && az.isPassable()) vel[0].multiply(-1);
                vel[0] = vel[0].clone().setY(0).normalize().multiply(0.9);
                sting(p, t, 3);
                shove(p, t, vel[0].clone().setY(0.25));
                t.getWorld().playSound(t.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.5f, 1.2f + bounces[0] * 0.2f);
            }
            else { vel[0].multiply(0.95); t.setVelocity(new Vector(vel[0].getX(), Math.min(t.getVelocity().getY(), 0.4), vel[0].getZ())); }
            for (LivingEntity o : enemies(p, t.getLocation(), 1.3)) {
                if (o == t || !bumped.add(o)) continue;
                sting(p, o, 4);
                sting(p, t, 4);
                t.getWorld().playSound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.5f, 1.4f);
            }
            return true;
        });
        return true;
    }
}
