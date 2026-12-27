package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 라그나로크 (GOD, 1.6.0): 철괴 우클릭 = 10초 동안 모든 플레이어(나 포함)의 방어구가 아무 효과도 없음 (벗기지는 않음). 전체 알림 */
public class Ragnarok extends Ability {
    static final int SEC = 10;
    static final String KEY = "ragnarok_armor";

    public Ragnarok() {
        super("ragnarok", "라그나로크", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 110, SEC,
                "10초 동안 모든 플레이어의 방어구가 아무 효과도 없어짐\n- 나도 포함 (방어구를 벗기지는 않음)\n- 전체 알림: \"(닉네임)님이 라그나로크를 일으켰습니다.\"",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        tellAll(p, "§4" + p.getName() + "님이 라그나로크를 일으켰습니다.");
        for (Player q : p.getWorld().getPlayers()) {
            if (q.getGameMode() == org.bukkit.GameMode.SPECTATOR || (plugin().game().running() && !plugin().game().isAlive(q))) continue;
            if ((q != p && plugin().game().invincible(q)) || spared(p, q)) continue; // 1.6.1: 무적 시간인 사람은 빠짐 (1.6.6: 써 보는 중이면 나만)
            Fx.armorCut(q, KEY, 1, SEC);
            q.playSound(q.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 0.6f);
        }
        return true;
    }
}
