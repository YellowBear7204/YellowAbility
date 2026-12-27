package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 니드호그 (GOD, 1.6.0): 철괴 우클릭 = 모든 적 플레이어의 최대 체력 -4 (경기 끝까지, 거리 상관없음, 한 사람당 최대 3번 = -12). 전체 알림 */
public class Nidhogg extends Ability {
    static final String KEY = "nidhogg_root";
    static final int MAX = 3;

    public Nidhogg() {
        super("nidhogg", "니드호그", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 100, 0,
                "모든 적 플레이어의 최대 체력을 4 깎음 (경기 끝까지)\n- 거리 상관없음, 한 사람당 최대 3번 (-12)\n- 전체 알림: \"(닉네임)님이 세계수의 뿌리를 갉아먹었습니다.\"",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = 0;
        for (Player q : enemyPlayers(p)) {
            double now = Fx.attrAmount(q, KEY);
            if (now <= -4 * MAX) continue;
            Fx.attr(q, Attribute.GENERIC_MAX_HEALTH, KEY, now - 4, AttributeModifier.Operation.ADD_NUMBER, 0);
            q.getWorld().spawnParticle(Particle.CRIMSON_SPORE, q.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.02);
            q.playSound(q.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 0.5f);
            n++;
        }
        if (n == 0) return fail(p, "더 깎을 적이 없어요");
        tellAll(p, "§2" + p.getName() + "님이 세계수의 뿌리를 갉아먹었습니다.");
        return true;
    }
}
