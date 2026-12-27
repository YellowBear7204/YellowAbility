package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 현무 (L, 1.6.0): 철괴 우클릭 = 내 자리에 등껍질 결계 (반경 4칸, 6초). 밖의 적은 못 들어오고, 밖에서 날아온 투사체를 막음, 안의 적은 처음에 밀려남. 패시브: 넉백 저항 30% */
public class Hyeonmu extends Ability {
    static final int SEC = 6;
    static final double R = 4;

    public Hyeonmu() {
        super("hyeonmu", "현무", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "내 자리에 등껍질 결계를 침 (반경 4칸, 6초 동안)\n- 밖의 적: 들어올 수 없음\n- 밖에서 날아온 투사체를 막음\n- 안에 있던 적은 처음에 밖으로 밀려남\n- 나는 드나들 수 있음",
                "넉백 저항 30%");
    }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "hyeonmu_kb", 0.3, AttributeModifier.Operation.ADD_NUMBER); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().clone();
        p.getWorld().playSound(c, Sound.ENTITY_TURTLE_EGG_CRACK, 2f, 0.5f);
        repeat(p, 1, SEC * 20, i -> {
            if (i % 4 == 0) for (int k = 0; k < 24; k++) {
                double a = Math.PI * 2 * k / 24 + i * 0.05;
                c.getWorld().spawnParticle(Particle.SCRAPE, c.getX() + Math.cos(a) * R, c.getY() + 0.2 + (k % 3), c.getZ() + Math.sin(a) * R, 1, 0, 0, 0, 0);
            }
            for (LivingEntity t : enemies(p, c, R + 1.5)) {
                Vector d = t.getLocation().toVector().subtract(c.toVector()).setY(0);
                double len = d.length();
                if (len > R + 0.6) continue;
                if (len < 0.01) d = new Vector(1, 0, 0); else d.multiply(1 / len);
                if (i == 0 || len < R) shove(p, t, d.clone().multiply(i == 0 ? 1.3 : 0.6).setY(0.25));
            }
            for (Entity e : c.getWorld().getNearbyEntities(c, R + 2, R + 2, R + 2)) {
                if (!(e instanceof Projectile pr) || pr.getShooter() == p || e.getLocation().distanceSquared(c) > R * R) continue;
                if (pr.getShooter() instanceof Player s && plugin().game().sameTeam(p.getUniqueId(), s.getUniqueId())) continue; // 1.6.2: 같은 팀이 쏜 것은 그대로
                if (pr.getShooter() instanceof Player s && spared(p, s)) continue; // 1.6.8: 써 보는 중엔 다른 사람이 쏜 것을 지우지 않음
                if (pr.getShooter() instanceof Entity s && s.getLocation().distanceSquared(c) <= R * R) continue;
                c.getWorld().spawnParticle(Particle.CRIT, e.getLocation(), 6, 0.1, 0.1, 0.1, 0.1);
                e.remove();
            }
            return true;
        });
        return true;
    }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "hyeonmu_kb"); }
}
