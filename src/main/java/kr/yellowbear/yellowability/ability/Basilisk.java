package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 바실리스크 (S, 1.6.0): 철괴 우클릭 = 5초 동안 바라보는 적(12칸)에게 1초마다 피해 1 → 2 → 3 → 4 → 5. 시선을 떼거나 벽에 가리면 1부터. 패시브: 독에 안 걸림 */
public class Basilisk extends Ability {
    static final int SEC = 5;

    public Basilisk() {
        super("basilisk", "바실리스크", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "5초 동안 내가 바라보는 적을 눈빛으로 괴롭힘 (최대 12칸)\n- 1초마다 피해 1 → 2 → 3 → 4 → 5\n- 시선을 떼거나 벽에 가리면 1부터 다시",
                "독에 걸리지 않음");
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity[] last = {null};
        int[] lv = {0};
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_AMBIENT, 1f, 1.6f);
        repeat(p, 20, SEC + 1, i -> {
            if (i == 0) return true;
            LivingEntity t = aim(p, null, 12);
            if (t == null || t != last[0]) lv[0] = 0;
            last[0] = t;
            if (t == null) return true;
            lv[0] = Math.min(5, lv[0] + 1);
            if (sting(p, t, lv[0])) t.getWorld().spawnParticle(Particle.DUST, t.getEyeLocation(), 8, 0.2, 0.2, 0.2, 0, new Particle.DustOptions(org.bukkit.Color.LIME, 1f));
            return true;
        });
        return true;
    }
}
