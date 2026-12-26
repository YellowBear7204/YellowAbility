package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 세크메트 (A, 1.6.0): 철괴 우클릭 = 6초 동안 근접 타격마다 피해 +0.5씩 쌓임 (최대 +3), 끝나면 처음으로 */
public class Sekhmet extends Ability {
    static final int SEC = 6;
    private final Map<UUID, Double> rage = new HashMap<>();

    public Sekhmet() {
        super("sekhmet", "세크메트", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "6초 동안 때릴수록 사나워짐\n- 근접 타격마다 피해 +0.5씩 쌓임 (최대 +3)\n- 끝나면 처음으로",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        rage.put(p.getUniqueId(), 0.0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.6f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!active(p)) { rage.remove(p.getUniqueId()); return; }
        double r = Math.min(3, rage.getOrDefault(p.getUniqueId(), 0.0) + 0.5);
        rage.put(p.getUniqueId(), r);
        e.setDamage(e.getDamage() + r);
    }

    @Override
    public void reset(Player p) { deactivate(p); rage.remove(p.getUniqueId()); }
}
