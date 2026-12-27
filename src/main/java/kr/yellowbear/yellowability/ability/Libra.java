package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.ArrayList;
import java.util.List;

/** 천칭 (GOD, 1.6.0): 철괴 우클릭 = 살아 있는 모든 플레이어(나 포함)의 체력을 평균으로 맞춤. 패시브: 체력이 가장 적은 플레이어일 때 받는 피해 20% 감소 */
public class Libra extends Ability {
    public Libra() {
        super("libra", "천칭", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 90, 0,
                "살아 있는 모든 플레이어의 체력을 평균값으로 맞춤\n- 나도 포함, 각자의 최대 체력을 넘지는 못함\n- 전체 알림: \"(닉네임)님이 천칭을 기울였습니다.\"",
                "체력이 가장 적은 플레이어일 때 받는 피해 20% 감소");
    }

    /** 살아 있는 참가자 (게임 밖이면 같은 월드의 관전자가 아닌 플레이어) */
    private List<Player> living(Player p) {
        List<Player> l = new ArrayList<>();
        for (Player q : p.getWorld().getPlayers()) {
            if (q.isDead() || q.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            if (plugin().game().running() && !plugin().game().isAlive(q)) continue;
            if ((q != p && plugin().game().invincible(q)) || spared(p, q)) continue; // 1.6.1: 무적 시간인 사람은 빠짐 (1.6.6: 써 보는 중이면 나만)
            if (q != p && Fx.untouchable(q)) continue; // 1.6.5: 피해를 받지 않는 상태(황금 조각상 등)도 빠짐
            l.add(q);
        }
        return l;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<Player> all = living(p);
        if (all.size() < 2) return fail(p, "맞출 다른 플레이어가 없어요");
        double sum = 0;
        for (Player q : all) sum += q.getHealth();
        double avg = sum / all.size();
        for (Player q : all) {
            double to = Math.max(0.5, Math.min(maxHealth(q), avg));
            if (to > q.getHealth() && Fx.noHeal(q)) continue; // 1.6.5: 회복 불가인 사람은 올라가지 않음
            q.setHealth(to);
            q.playSound(q.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5f, 1.6f);
        }
        tellAll(p, "§e" + p.getName() + "님이 천칭을 기울였습니다.");
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        for (Player q : living(p)) if (q != p && q.getHealth() < p.getHealth()) return;
        e.setDamage(e.getDamage() * 0.8);
    }
}
