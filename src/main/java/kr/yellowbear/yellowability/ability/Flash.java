package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 플래시 (A, 1.3.0): 항상 빠르고, 쓰면 3초 동안 아주 빠름 */
public class Flash extends Ability {
    static final double PASSIVE = 0.25; // 패시브 이동 속도 증가 비율
    static final double BURST = 5.0;    // 기술 이동 속도 증가 비율 (500%)

    public Flash() {
        super("flash", "플래시", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, 3,
                "3초 동안 이동 속도 500% 증가", "항상 빠르게 움직임\n- 이동 속도 25% 증가\n- 신속 II 상시");
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.SPEED, 2); }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "flash_speed", PASSIVE, AttributeModifier.Operation.ADD_SCALAR); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "flash_burst", BURST, AttributeModifier.Operation.ADD_SCALAR);
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1.6f);
        repeat(p, 2, duration() * 10, i -> { p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 6, 0.3, 0.5, 0.3, 0.05); return true; });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (p.isOnline()) Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "flash_burst"); }, duration() * 20L);
        return true;
    }

    @Override
    public void reset(Player p) {
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "flash_speed");
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "flash_burst");
    }
}
