package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 가시 (C): 때린 상대도 아픔 */
public class ThornSkin extends Ability {
    public ThornSkin() {
        super("thorns", "가시", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 공격을 받으면 공격자에게 피해 2", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (melee(e) && e instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof LivingEntity t && t != p)
            Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline()) hurt(p, t, 2); });
    }
}
