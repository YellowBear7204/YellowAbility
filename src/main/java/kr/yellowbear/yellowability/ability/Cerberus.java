package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 케르베로스 (A, 1.6.0): 철괴 우클릭 후 근접 타격 = 10초 안의 다음 근접 타격 3번: 구속 I 2초 → 출혈 (1초마다 1, 3초) → 피해 +4 */
public class Cerberus extends Ability {
    private final Map<UUID, Integer> head = new HashMap<>();

    public Cerberus() {
        super("cerberus", "케르베로스", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "10초 안의 다음 근접 타격 3번이 차례로 강해짐\n- 1번째: 구속 I 2초\n- 2번째: 출혈 (1초마다 피해 1, 3초 동안)\n- 3번째: 피해 +4",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 후 근접 타격"; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        head.put(p.getUniqueId(), 0);
        activate(p, 10);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1.5f, 0.5f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!active(p) || !head.containsKey(p.getUniqueId()) || !(e.getEntity() instanceof LivingEntity t)) return;
        int n = head.get(p.getUniqueId());
        switch (n) {
            case 0 -> effect(t, PotionEffectType.SLOWNESS, 2, 1);
            case 1 -> Fx.bleed(p, t, 1, 3);
            default -> e.setDamage(e.getDamage() + 4);
        }
        if (n >= 2) { head.remove(p.getUniqueId()); deactivate(p); } else head.put(p.getUniqueId(), n + 1);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_HURT, 1f, 0.6f + n * 0.3f);
    }

    @Override
    public void reset(Player p) { head.remove(p.getUniqueId()); deactivate(p); }
}
