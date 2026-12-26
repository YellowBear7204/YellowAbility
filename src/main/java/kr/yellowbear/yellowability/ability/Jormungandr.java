package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 요르문간드 (GOD, 1.6.0): 철괴 우클릭 = 쓴 자리에서 독안개가 10초 동안 5칸 → 20칸으로 퍼짐. 안의 적: 독 II + 구속 I. 패시브: 독·시듦에 안 걸림 */
public class Jormungandr extends Ability {
    static final int SEC = 10;
    static final Particle.DustOptions FOG = new Particle.DustOptions(Color.fromRGB(80, 160, 40), 2.5f);

    public Jormungandr() {
        super("jormungandr", "요르문간드", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "내 자리에서 독안개가 퍼져 나감 (10초 동안)\n- 범위가 5칸에서 20칸까지 점점 넓어짐\n- 안의 적: 독 II + 구속 I",
                "독·시듦에 걸리지 않음");
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON, PotionEffectType.WITHER); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().clone();
        c.getWorld().playSound(c, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.6f);
        repeat(p, 10, SEC * 2, i -> {
            double r = 5 + 15.0 * i / (SEC * 2 - 1);
            for (int k = 0; k < 30; k++) {
                double a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * r;
                c.getWorld().spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * d, c.getY() + 0.3 + Math.random() * 1.5, c.getZ() + Math.sin(a) * d, 1, 0, 0, 0, 0, FOG);
            }
            for (LivingEntity t : enemies(p, c, r)) { effect(t, PotionEffectType.POISON, 1.5, 2); effect(t, PotionEffectType.SLOWNESS, 1.5, 1); }
            return true;
        });
        return true;
    }
}
