package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Random;

/** 행운아 (F): 가끔 피해를 피함 */
public class LuckyOne extends Ability {
    public LuckyOne() {
        super("lucky", "행운아", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0, "받는 피해를 10% 확률로 무시\n- 공허 피해는 피할 수 없음", SAME);
    }

    private final Random rnd = new Random();

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.KILL || e.getCause() == EntityDamageEvent.DamageCause.VOID || rnd.nextInt(10) != 0) return;
        e.setCancelled(true);
        Msg.bar(p, "§a운 좋게 피했어요!");
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 15, 0.4, 0.7, 0.4, 0);
    }
}
