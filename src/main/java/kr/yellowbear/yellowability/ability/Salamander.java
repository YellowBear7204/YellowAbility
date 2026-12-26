package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

/** 살라만더 (C, 1.6.0): 불에 타는 동안 신속 I + 근접 피해 +1, 화염 피해 50% 감소 */
public class Salamander extends Ability {
    public Salamander() {
        super("salamander", "살라만더", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "불에 타는 동안 강해짐\n- 그동안 신속 I + 근접 피해 +1\n- 화염 피해 50% 감소", SAME);
    }

    @Override
    public void onGain(Player p) { tick(10, q -> { if (q.getFireTicks() > 0 && plugin().game().canUseAbility(q)) buff(q, PotionEffectType.SPEED, 0.8, 1); }); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (p.getFireTicks() > 0) e.setDamage(e.getDamage() + 1); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> e.setDamage(e.getDamage() * 0.5); default -> {} }
    }
}
