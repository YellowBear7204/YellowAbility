package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 닉스 (GOD, 1.6.0): 철괴 우클릭 = 12초 동안 모든 적 플레이어에게 어둠 (거리 상관없음), 나는 야간 투시 + 신속 I. 전체 알림 */
public class Nyx extends Ability {
    static final int SEC = 12;

    public Nyx() {
        super("nyx", "닉스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "모든 적 플레이어의 눈앞이 어두워짐 (어둠 효과, 약 13.5초)\n- 거리 상관없음\n- 나: 야간 투시 + 신속 I (12초)\n- 전체 알림: \"(닉네임)님이 밤을 불렀습니다.\"",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        tellAll(p, "§8" + p.getName() + "님이 밤을 불렀습니다.");
        buff(p, PotionEffectType.NIGHT_VISION, SEC, 1);
        buff(p, PotionEffectType.SPEED, SEC, 1);
        repeat(p, 20, SEC, i -> {
            for (Player q : enemyPlayers(p)) {
                effect(q, PotionEffectType.DARKNESS, 2.5, 1);
                if (i == 0) q.playSound(q.getLocation(), Sound.AMBIENT_CAVE, 1f, 0.5f);
            }
            return true;
        });
        return true;
    }
}
