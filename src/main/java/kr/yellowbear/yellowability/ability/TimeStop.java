package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.List;

/** 크로노스 (GOD, 1.2.1 전 이름 시간 정지): 모든 적 플레이어(거리 무관)와 주변 몹을 잠시 멈춰 세움 */
public class TimeStop extends Ability {
    public TimeStop() {
        super("chronos", "크로노스", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 80, 3, // 1.3.2: 쿨 90 → 80
                "모든 적 플레이어를 3초 동안 완전히 멈춰 세움 (무방비 상태, 맞아도 밀리지 않음). 몹은 주변 10칸만. 쓰면 모두에게 \"(닉네임)님이 시간을 멈췄습니다.\" 알림", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> all = enemies(p, 10);
        all.removeIf(t -> t instanceof Player);
        for (Player q : Bukkit.getOnlinePlayers()) if (hostile(p, q)) all.add(q);
        TimeLock.lock(p, all, duration() * 20);
        Bukkit.broadcastMessage("§a" + p.getName() + "§f님이 시간을 멈췄습니다."); // 1.0.3: 전체 알림
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1.5f, 0.5f);
        return true;
    }

    @Override
    public void reset(Player p) { TimeLock.release(p.getUniqueId()); }

    @Override
    public void forget(java.util.UUID u) { super.forget(u); TimeLock.release(u); }
}
