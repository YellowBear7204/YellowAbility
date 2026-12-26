package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 하데스 (GOD, 1.6.0): 철괴 우클릭 = 쓴 자리 8칸을 8초 동안 명계로 (자리 고정). 안의 적: 시듦 II + 어떤 방법으로도 회복 안 됨.
 * 패시브: 플레이어를 처치할 때마다 최대 체력 +2 (최대 +10, 경기 끝까지)
 */
public class Hades extends Ability {
    static final int SEC = 8;
    static final double R = 8;
    static final String HEALTH = "hades_health";
    private final Map<UUID, Integer> kills = new HashMap<>();

    public Hades() {
        super("hades", "하데스", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, SEC,
                "내 주변 8칸을 명계로 만듦 (8초 동안, 자리에 고정)\n- 안의 적: 시듦 II + 어떤 방법으로도 체력 회복 불가",
                "플레이어를 처치할 때마다 최대 체력 +2 (최대 +10)");
    }

    @Override
    public void onGain(Player p) {
        int k = kills.getOrDefault(p.getUniqueId(), 0);
        if (k > 0) Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, 2 * k, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onKill(Player p, Player victim) {
        int k = Math.min(5, kills.getOrDefault(p.getUniqueId(), 0) + 1);
        kills.put(p.getUniqueId(), k);
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, 2 * k, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location c = p.getLocation().clone();
        p.getWorld().playSound(c, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 2f, 0.7f);
        p.getWorld().playSound(c, Sound.ENTITY_WITHER_AMBIENT, 1f, 0.5f);
        repeat(p, 10, SEC * 2, i -> {
            for (int k = 0; k < 40; k++) {
                double a = Math.PI * 2 * k / 40;
                c.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, c.getX() + Math.cos(a) * R, c.getY() + 0.2, c.getZ() + Math.sin(a) * R, 1, 0, 0.05, 0, 0);
            }
            c.getWorld().spawnParticle(Particle.SOUL, c.clone().add(0, 0.5, 0), 10, R / 2, 0.3, R / 2, 0.01);
            for (LivingEntity t : enemies(p, c, R)) {
                effect(t, PotionEffectType.WITHER, 1.5, 2);
                Fx.noHeal(t, 0.6);
            }
            return true;
        });
        return true;
    }

    @Override
    public void reset(Player p) { kills.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HEALTH); }
}
