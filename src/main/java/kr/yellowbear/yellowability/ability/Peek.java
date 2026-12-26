package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 엿보기 (C, 1.6.0): 철괴 우클릭 = 바라보는 적(20칸)의 능력 이름과 남은 체력을 나에게만 채팅으로 */
public class Peek extends Ability {
    public Peek() {
        super("peek", "엿보기", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 15, 0,
                "바라보는 적의 능력 이름과 남은 체력을 알려 줌 (최대 20칸)\n- 나에게만 채팅으로 보임",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        Ability a = plugin().abilities().of(q);
        Msg.send(p, "§e" + q.getName() + "§f: " + (a == null ? "§7능력 없음" : a.rankText() + " §b" + a.name()) + " §7/ §c체력 " + String.format("%.1f", q.getHealth()));
        return true;
    }
}
