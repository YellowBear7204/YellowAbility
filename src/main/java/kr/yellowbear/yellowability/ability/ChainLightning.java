package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** 연쇄 번개 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)에게 번개, 8칸 안의 다른 적에게 튀어 감 (최대 4명), 피해 8 → 6 → 4 → 2 */
public class ChainLightning extends Ability {
    static final double[] HURT = {8, 6, 4, 2};

    public ChainLightning() {
        super("chainlightning", "연쇄 번개", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "바라보는 적에게 번개를 쏨 (최대 15칸)\n- 8칸 안의 다른 적에게 튀어 감 (최대 4명)\n- 피해 8 → 6 → 4 → 2",
                null);
    }

    static void bolt(Location a, Location b) {
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        d.normalize();
        for (double s = 0; s < len; s += 0.4) {
            Location l = a.clone().add(d.clone().multiply(s)).add((Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.3);
            l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        List<LivingEntity> chain = new ArrayList<>();
        Location from = p.getEyeLocation();
        for (int k = 0; k < HURT.length && t != null; k++) {
            chain.add(t);
            Location to = t.getLocation().add(0, t.getHeight() / 2, 0);
            bolt(from, to);
            t.getWorld().playSound(to, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1.6f);
            hurt(p, t, HURT[k]);
            from = to;
            LivingEntity next = null;
            double best = 65;
            for (LivingEntity o : enemies(p, t.getLocation(), 8)) {
                if (chain.contains(o)) continue;
                double d = o.getLocation().distanceSquared(t.getLocation());
                if (d < best) { best = d; next = o; }
            }
            t = next;
        }
        return true;
    }
}
