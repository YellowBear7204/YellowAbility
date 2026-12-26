package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 지킬과 하이드 (A, 1.6.0): 30초마다 인격이 바뀜. 지킬: 4초마다 체력 1 회복, 근접 피해 -2 / 하이드: 근접 피해 +4, 받는 피해 20% 증가 */
public class Jekyll extends Ability {
    private final Map<UUID, Integer> sec = new HashMap<>();

    public Jekyll() {
        super("jekyll", "지킬과 하이드", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "30초마다 두 인격이 번갈아 나옴\n- 지킬: 4초마다 체력 1 회복, 근접 피해 -2\n- 하이드: 근접 피해 +4, 받는 피해 20% 증가\n- 바뀔 때 채팅으로 알려 줌 (나에게만)", SAME);
    }

    boolean hyde(Player p) { return (sec.getOrDefault(p.getUniqueId(), 0) / 30) % 2 == 1; }

    @Override
    public void onGain(Player p) {
        sec.putIfAbsent(p.getUniqueId(), 0);
        Msg.send(p, "§a지금은 지킬이에요 §7(4초마다 체력 1 회복, 근접 피해 -2)");
        tick(20, q -> {
            int s = sec.merge(q.getUniqueId(), 1, Integer::sum);
            if (s % 30 == 0) Msg.send(q, hyde(q) ? "§c하이드가 나왔어요! §7(근접 피해 +4, 받는 피해 20% 증가)" : "§a지킬로 돌아왔어요 §7(4초마다 체력 1 회복, 근접 피해 -2)");
            if (!hyde(q) && s % 4 == 0 && plugin().game().canUseAbility(q)) heal(q, 1);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(Math.max(0, e.getDamage() + (hyde(p) ? 4 : -2))); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (hyde(p)) e.setDamage(e.getDamage() * 1.2); }

    @Override
    public void reset(Player p) { sec.remove(p.getUniqueId()); }
}
