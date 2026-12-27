package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 헤임달 (SS, 1.6.0): 철괴 우클릭 = 뿔피리, 30칸 안 나와 아군 힘 I + 신속 I, 적 발광 (8초). 패시브: 40칸 안에서 적이 능력을 쓰면 방향을 알려 줌 */
public class Heimdall extends Ability {
    static final int SEC = 8;
    static final double R = 30, HEAR = 40;
    private static boolean watching;

    public Heimdall() {
        super("heimdall", "헤임달", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "뿔피리를 불어 30칸 안에 알림 (8초 동안)\n- 나와 아군: 힘 I + 신속 I\n- 적: 발광",
                "40칸 안에서 적이 능력을 쓰면 방향을 알려 줌");
    }

    @Override
    public void onGain(Player p) {
        if (watching) return;
        watching = true;
        watchUse((user, a) -> {
            for (Player h : user.getWorld().getPlayers()) {
                if (h == user || !plugin().abilities().has(h, this) || !plugin().game().canUseAbility(h) || !hostile(h, user)) continue;
                double d = h.getLocation().distance(user.getLocation());
                if (d > HEAR) continue;
                Msg.bar(h, "§e" + Fx.arrow(h, user.getLocation()) + " §f적이 능력을 썼어요 §7(" + (int) d + "칸)");
                h.playSound(h.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.6f, 1.6f);
            }
        });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (Player q : trialOf(p) ? java.util.List.of(p) : p.getWorld().getPlayers()) q.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 3f, 1f);
        buff(p, PotionEffectType.STRENGTH, SEC, 1); buff(p, PotionEffectType.SPEED, SEC, 1);
        for (Player f : friends(p, R)) { if (f == p) continue; buff(f, PotionEffectType.STRENGTH, SEC, 1); buff(f, PotionEffectType.SPEED, SEC, 1); }
        for (LivingEntity t : enemies(p, R)) effect(t, PotionEffectType.GLOWING, SEC, 1);
        return true;
    }
}
