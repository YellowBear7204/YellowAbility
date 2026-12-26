package kr.yellowbear.yellowability.ability;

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

/** 파우스트 (L, 1.6.0): 철괴 우클릭 = 최대 체력 4를 바치고 30초 동안 힘 II + 신속 II + 준 근접 피해의 20% 회복. 바친 체력은 안 돌아옴 (경기마다 3번) */
public class Faust extends Ability {
    static final int SEC = 30;
    static final String KEY = "faust_soul";
    private final Map<UUID, Integer> deals = new HashMap<>();

    public Faust() {
        super("faust", "파우스트", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "최대 체력 4를 바치고 30초 동안 악마의 힘을 얻음\n- 힘 II + 신속 II + 준 근접 피해의 20%만큼 회복\n- 바친 최대 체력은 돌아오지 않음 (경기마다 3번까지)",
                null);
        Fx.onClear(deals::clear);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = deals.getOrDefault(p.getUniqueId(), 0);
        if (n >= 3) return fail(p, "이번 경기에는 더 바칠 수 없어요 (3번)");
        deals.put(p.getUniqueId(), n + 1);
        Fx.attr(p, Attribute.GENERIC_MAX_HEALTH, KEY, -4 * (n + 1), AttributeModifier.Operation.ADD_NUMBER, 0);
        activate(p, SEC);
        buff(p, PotionEffectType.STRENGTH, SEC, 2);
        buff(p, PotionEffectType.SPEED, SEC, 2);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1f, 0.8f);
        p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.03);
        return true;
    }

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) { if (active(p)) heal(p, damage * 0.2); }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, KEY); }
}
