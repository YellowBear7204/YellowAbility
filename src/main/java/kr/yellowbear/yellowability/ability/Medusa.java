package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 메두사 (L, 1.6.0): 철괴 우클릭 = 6초 동안 20칸 안에서 나를 쳐다보는 적이 돌처럼 굳음 (이동·점프 불가, 시선을 돌리면 풀림). 패시브: 독에 안 걸림 */
public class Medusa extends Ability {
    static final int SEC = 6;
    static final double R = 20, GAZE = 20;

    public Medusa() {
        super("medusa", "메두사", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, SEC,
                "6초 동안 나를 쳐다보는 적이 돌처럼 굳음 (20칸 안)\n- 쳐다보는 동안 이동·점프 불가, 시선을 돌리면 풀림",
                "독에 걸리지 않음");
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 1.5f);
        repeat(p, 2, SEC * 10, i -> {
            if (!p.isValid() || p.isDead()) return false;
            if (i % 5 == 0) p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getEyeLocation(), 3, 0.3, 0.2, 0.3, 0);
            for (LivingEntity t : enemies(p, R)) {
                if (!looksAt(t, p.getEyeLocation().subtract(0, 0.4, 0), GAZE)) continue;
                if (Fx.root(t, 0.25) > 0 && i % 5 == 0) t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, org.bukkit.Material.STONE.createBlockData());
            }
            return true;
        });
        return true;
    }
}
