package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 풍선 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)을 3초 동안 공중 부양 II */
public class Balloon extends Ability {
    public Balloon() {
        super("balloon", "풍선", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 22, 3,
                "바라보는 적을 풍선처럼 띄움 (최대 12칸, 3초 동안)\n- 대상: 공중 부양 II",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        effect(t, PotionEffectType.LEVITATION, 3, 2);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_CHICKEN_EGG, 1.5f, 1.6f);
        return true;
    }
}
