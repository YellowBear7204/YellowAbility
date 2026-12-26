package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/** 니케 (SS, 1.6.0): 플레이어를 처치하면 체력을 전부 회복 + 10초 동안 신속 II */
public class Nike extends Ability {
    public Nike() {
        super("nike", "니케", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "플레이어를 처치하면 체력을 전부 회복함\n- 처치 후 10초 동안 신속 II", SAME);
    }

    @Override
    public void onKill(Player p, Player victim) {
        heal(p, maxHealth(p));
        buff(p, PotionEffectType.SPEED, 10, 2);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.2);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f);
    }
}
