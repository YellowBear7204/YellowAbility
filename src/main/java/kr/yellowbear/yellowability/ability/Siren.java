package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Map;

/** 세이렌 (L, 1.6.0): 철괴 우클릭 = 5초 동안 15칸 안의 적을 천천히 끌어당김 + 능력 사용 불가. 패시브: 물속에서 숨 쉴 수 있음 */
public class Siren extends Ability {
    static final int SEC = 5;
    static final double R = 15;

    public Siren() {
        super("siren", "세이렌", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "5초 동안 노래를 불러 15칸 안의 적을 끌어당김\n- 적: 나를 향해 천천히 끌려옴 + 능력 사용 불가",
                "물속에서 숨 쉴 수 있음");
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.WATER_BREATHING, 1); } // 1.6.3: 0 은 잘못된 단계(-1)

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        repeat(p, 4, SEC * 5, i -> {
            if (i % 5 == 0) p.getWorld().playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_FLUTE, 1.5f, 0.6f + (i % 15) / 15f);
            p.getWorld().spawnParticle(Particle.NOTE, p.getLocation().add(0, 2.2, 0), 2, 0.4, 0.2, 0.4, 1);
            for (LivingEntity t : enemies(p, R)) {
                Fx.seal(t, 0.4);
                Vector to = p.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
                if (to.lengthSquared() < 2.25) continue;
                shove(p, t, to.normalize().multiply(0.22 * Fx.factor(t, "root")).setY(t.getVelocity().getY()));
            }
            return true;
        });
        return true;
    }
}
