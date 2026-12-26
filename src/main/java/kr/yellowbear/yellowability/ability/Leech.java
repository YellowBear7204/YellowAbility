package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 거머리 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)에게 8초 동안 거머리, 1초마다 그 적의 체력 1을 빨아 내 체력 1 회복 */
public class Leech extends Ability {
    static final int SEC = 8;

    public Leech() {
        super("leech", "거머리", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "바라보는 적에게 거머리를 붙임 (최대 15칸, 8초 동안)\n- 1초마다 그 적의 체력 1을 빨아 내 체력 1 회복",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        p.getWorld().playSound(t.getLocation(), Sound.BLOCK_SLIME_BLOCK_PLACE, 1.5f, 0.6f);
        repeat(p, 20, SEC + 1, i -> {
            if (!t.isValid() || t.isDead()) return false;
            if (i == 0) return true;
            if (hurtPierce(p, t, 1)) heal(p, 1);
            t.getWorld().spawnParticle(Particle.DUST, t.getLocation().add(0, 1, 0), 8, 0.2, 0.4, 0.2, 0, new Particle.DustOptions(Color.fromRGB(120, 0, 0), 1.2f));
            return i < SEC;
        });
        return true;
    }
}
