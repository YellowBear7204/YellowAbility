package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 캇파 (C, 1.6.0): 물속에 있으면 4초마다 체력 1 회복, 물속에서 근접 피해 +1 */
public class Kappa extends Ability {
    private final Map<UUID, Integer> wet = new HashMap<>();

    public Kappa() {
        super("kappa", "캇파", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "물속에 있으면 4초마다 체력 1 회복\n- 물속에서 근접 피해 +1", SAME);
    }


    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            if (!inWater(q)) { wet.remove(q.getUniqueId()); return; }
            if (wet.merge(q.getUniqueId(), 1, Integer::sum) % 4 == 0 && plugin().game().canUseAbility(q)) heal(q, 1);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (inWater(p)) e.setDamage(e.getDamage() + 1); }

    @Override
    public void reset(Player p) { wet.remove(p.getUniqueId()); }
}
