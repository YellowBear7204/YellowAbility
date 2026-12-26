package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 판도라 (B, 1.6.0): 철괴 우클릭 = 10칸 안 적과 나에게 재앙 하나씩 (5초): 독 I·실명·구속 I·나약함 I·허기 II 중 무작위 */
public class Pandora extends Ability {
    static final PotionEffectType[] WOE = {PotionEffectType.POISON, PotionEffectType.BLINDNESS, PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.HUNGER};

    public Pandora() {
        super("pandora", "판도라", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "상자를 열어 10칸 안 모두에게 재앙을 하나씩 내림 (5초)\n- 독 I·실명·구속 I·나약함 I·허기 II 중 무작위 1개\n- 나도 재앙을 받음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> all = new ArrayList<>(enemies(p, 10));
        all.add(p);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.5f, 0.6f);
        p.getWorld().spawnParticle(Particle.SQUID_INK, p.getLocation().add(0, 1, 0), 40, 2, 1, 2, 0.02);
        for (LivingEntity t : all) {
            PotionEffectType w = WOE[ThreadLocalRandom.current().nextInt(WOE.length)];
            int lv = w == PotionEffectType.HUNGER ? 2 : 1;
            if (w == PotionEffectType.HUNGER && t instanceof Player q && Fx.factor(q, "potion:hunger") > 0) Fx.starve(q, 5);
            effect(t, w, 5, lv);
        }
        return true;
    }
}
