package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 천벌 (S): 경기장 안 모든 적에게 번개 */
public class Wrath extends Ability {
    public Wrath() {
        super("wrath", "천벌", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 120, 0, // 1.4.0: 쿨타임 150초 → 120초
                "같은 월드에 있는 모든 적에게 번개를 떨어뜨림\n- 맞은 적: 피해 10\n- 경기장 밖에 있는 적도 포함", "자기장 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = 0;
        for (Player t : p.getWorld().getPlayers()) {
            if (!hurtLightning(p, t, 10)) continue;
            t.getWorld().strikeLightningEffect(t.getLocation());
            n++;
        }
        return n > 0 || fail(p, "번개를 떨어뜨릴 적이 없어요");
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.WORLD_BORDER || kr.yellowbear.yellowability.ArenaManager.zoneHit) e.setDamage(e.getDamage() * 0.5);
    }
}
