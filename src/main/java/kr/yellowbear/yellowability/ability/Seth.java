package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 세트 (A, 1.6.0): 철괴 우클릭 = 5초 동안 모래폭풍이 나를 따라다님 (4칸), 안의 적 실명, 나는 신속 I */
public class Seth extends Ability {
    static final int SEC = 5;

    public Seth() {
        super("seth", "세트", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "5초 동안 모래폭풍이 나를 따라다님 (4칸)\n- 안의 적: 실명\n- 나: 폭풍 안에서 신속 I",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        buff(p, PotionEffectType.SPEED, SEC, 1);
        p.getWorld().playSound(p.getLocation(), Sound.WEATHER_RAIN_ABOVE, 1.5f, 0.6f);
        repeat(p, 5, SEC * 4, i -> {
            p.getWorld().spawnParticle(Particle.FALLING_DUST, p.getLocation().add(0, 1, 0), 40, 2.5, 1.2, 2.5, 0, Material.SAND.createBlockData());
            for (LivingEntity t : enemies(p, 4)) effect(t, PotionEffectType.BLINDNESS, 1.5, 1);
            return true;
        });
        return true;
    }
}
