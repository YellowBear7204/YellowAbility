package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 펜리르 (S, 1.6.0): 철괴 우클릭 = 6초 동안 신속 I + 때린 적 출혈 (1초마다 피해 1, 3초). 패시브: 플레이어를 처치할 때마다 근접 피해 +0.5 (최대 3번) */
public class Fenrir extends Ability {
    static final int SEC = 6;
    private final Map<UUID, Integer> kills = new HashMap<>();

    public Fenrir() {
        super("fenrir", "펜리르", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "6초 동안 신속 I + 때린 적에게 출혈\n- 출혈: 1초마다 피해 1, 3초 동안 (다시 때리면 시간만 갱신)",
                "플레이어를 처치할 때마다 근접 피해 +0.5 (최대 3번)");
        Fx.onClear(kills::clear);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        buff(p, PotionEffectType.SPEED, SEC, 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1.5f, 0.6f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        e.setDamage(e.getDamage() + 0.5 * kills.getOrDefault(p.getUniqueId(), 0));
        if (active(p) && e.getEntity() instanceof LivingEntity t) Fx.bleed(p, t, 1, 3);
    }

    @Override
    public void onKill(Player p, Player victim) { kills.merge(p.getUniqueId(), 1, (a, b) -> Math.min(3, a + b)); }

    @Override
    public void reset(Player p) { deactivate(p); kills.remove(p.getUniqueId()); }
}
