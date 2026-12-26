package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 촛불 (C, 1.6.0): 항상 야간 투시, 화염 피해 50% 감소 */
public class Candle extends Ability {
    public Candle() {
        super("candle", "촛불", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "항상 야간 투시\n- 화염 피해 50% 감소", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> { if (plugin().game().canUseAbility(q)) q.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 15 * 20, 0, true, false, true)); });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> e.setDamage(e.getDamage() * 0.5);
            default -> {}
        }
    }

    @Override
    public void reset(Player p) { PotionEffect n = p.getPotionEffect(PotionEffectType.NIGHT_VISION); if (n != null && n.isAmbient()) p.removePotionEffect(PotionEffectType.NIGHT_VISION); }
}
