package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 출석부 (C, 1.6.0): 철괴 우클릭 = 살아 있는 플레이어와 각자의 능력 등급 (이름은 안 나옴, 나에게만) */
public class Roster extends Ability {
    public Roster() {
        super("roster", "출석부", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 60, 0,
                "살아 있는 플레이어와 각자의 능력 등급을 알려 줌\n- 능력 이름은 안 나옴, 나에게만 채팅으로 보임",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Msg.send(p, "§e── 출석부 ──");
        int n = 0;
        for (Player q : Bukkit.getOnlinePlayers()) {
            if (plugin().game().running() && !plugin().game().isAlive(q)) continue;
            Ability a = plugin().abilities().of(q);
            p.sendMessage("§f" + q.getName() + " §7- " + (a == null ? "§7능력 없음" : a.rankText()));
            n++;
        }
        p.sendMessage("§7살아 있는 플레이어 " + n + "명");
        return true;
    }
}
