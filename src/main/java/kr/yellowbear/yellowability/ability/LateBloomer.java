package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 대기만성 (A, 1.6.0): 살아 있는 동안 2분마다 근접 피해 +1 (최대 +5) */
public class LateBloomer extends Ability {
    private final Map<UUID, Integer> alive = new HashMap<>();

    public LateBloomer() {
        super("latebloomer", "대기만성", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "경기가 길어질수록 강해짐\n- 살아 있는 동안 2분마다 근접 피해 +1 (최대 +5)", SAME);
        Fx.onClear(alive::clear);
    }

    int bonus(Player p) { return Math.min(5, alive.getOrDefault(p.getUniqueId(), 0) / 120); }

    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            if (!plugin().game().running() || q.isDead() || !plugin().game().canUseAbility(q)) return;
            int before = bonus(q);
            alive.merge(q.getUniqueId(), 1, Integer::sum);
            if (bonus(q) > before) Msg.bar(q, "§a대기만성: 근접 피해 +" + bonus(q));
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + bonus(p)); }

    @Override
    public void reset(Player p) { alive.remove(p.getUniqueId()); }
}
