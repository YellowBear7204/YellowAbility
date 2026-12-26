package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 거인의 손 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 1초 동안 들어 올린 뒤 내가 바라보는 쪽으로 멀리 던짐 (낙하 피해는 그대로) */
public class GiantHand extends Ability {
    static final int RANGE = 15;

    public GiantHand() {
        super("gianthand", "거인의 손", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, 0,
                "바라보는 적을 집어 들어 내던짐 (최대 " + RANGE + "칸)\n- 1초 동안 들어 올린 뒤 내가 바라보는 쪽으로 멀리 던짐\n- 낙하 피해는 그대로 받음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Location base = t.getLocation().clone();
        p.getWorld().playSound(t.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1.5f, 0.6f);
        Fx.disarm(t, 1);
        repeat(p, 1, 21, i -> {
            if (!t.isValid() || t.isDead()) return false;
            if (i < 20) {
                double up = Math.min(3, (i + 1) * 0.3) - (t.getLocation().getY() - base.getY());
                if (!shove(p, t, new Vector(0, Math.max(-0.1, Math.min(0.5, up * 0.5)), 0))) return false;
                t.setFallDistance(0);
                t.getWorld().spawnParticle(Particle.CLOUD, t.getLocation(), 2, 0.3, 0.1, 0.3, 0);
                return true;
            }
            Vector dir = p.getEyeLocation().getDirection().setY(0);
            if (dir.lengthSquared() < 0.01) dir = new Vector(0, 0, 1);
            shove(p, t, dir.normalize().multiply(2.4).setY(0.8));
            p.getWorld().playSound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
            return false;
        });
        return true;
    }
}
