package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 고무줄 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(10칸)과 고무줄로 이어짐 (6초). 7칸 넘게 벌어지면 둘이 서로에게 튕겨 옴, 그때 적 피해 2 (1초에 1번) */
public class RubberBand extends Ability {
    static final int SEC = 6;

    public RubberBand() {
        super("rubberband", "고무줄", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "바라보는 적과 고무줄로 이어짐 (최대 10칸, 6초 동안)\n- 7칸 넘게 벌어지면 둘이 서로에게 튕겨 옴\n- 튕길 때 적: 피해 2 (1초에 1번)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 10);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        long[] last = {0};
        Particle.DustOptions band = new Particle.DustOptions(Color.fromRGB(220, 120, 60), 0.7f);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_LEASH_KNOT_PLACE, 1.5f, 1.2f);
        repeat(p, 2, SEC * 10, i -> {
            if (!t.isValid() || t.isDead() || t.getWorld() != p.getWorld()) return false;
            Location a = p.getLocation().add(0, 1, 0), b = t.getLocation().add(0, 1, 0);
            Vector d = b.toVector().subtract(a.toVector());
            double len = d.length();
            for (double s = 0; s < len; s += 0.6) p.getWorld().spawnParticle(Particle.DUST, a.clone().add(d.clone().multiply(s / len)), 1, 0, 0, 0, 0, band);
            if (len <= 7) return true;
            Vector n = d.clone().normalize();
            double pull = Math.min(1.6, 0.5 + (len - 7) * 0.25);
            shove(p, t, n.clone().multiply(-pull).setY(0.25));
            p.setVelocity(n.clone().multiply(pull * 0.6).setY(0.2));
            long now = System.currentTimeMillis();
            if (now - last[0] >= 1000) { last[0] = now; sting(p, t, 2); p.getWorld().playSound(b, Sound.ENTITY_LEASH_KNOT_BREAK, 1.5f, 1.4f); }
            return true;
        });
        return true;
    }
}
