package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 지니 (L, 1.6.0): 철괴 우클릭 = 소원 (경기마다 3번, 순서대로): 1 체력 전부 회복, 2 힘 II 30초, 3 바라보는 적(20칸)에게 피해 15 */
public class Genie extends Ability {
    private final Map<UUID, Integer> wishes = new HashMap<>();

    public Genie() {
        super("genie", "지니", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "소원을 빎 (경기마다 3번, 순서대로)\n- 1번째: 체력 전부 회복\n- 2번째: 힘 II 30초\n- 3번째: 바라보는 적에게 피해 15 (최대 20칸)",
                null);
        Fx.onClear(wishes::clear);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = wishes.getOrDefault(p.getUniqueId(), 0);
        if (n >= 3) return fail(p, "이번 경기의 소원을 모두 썼어요");
        if (n == 2) {
            LivingEntity t = aim(p, target, 20);
            if (t == null) return fail(p, "바라보는 적이 없어요 (3번째 소원)");
            t.getWorld().spawnParticle(Particle.ENCHANT, t.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 1);
            hurt(p, t, 15);
        } else if (n == 1) buff(p, PotionEffectType.STRENGTH, 30, 2);
        else { if (Fx.noHeal(p)) return fail(p, "지금은 회복할 수 없어요 (1번째 소원)"); p.setHealth(maxHealth(p)); } // 1.6.5: 회복 불가 상태 따름
        wishes.put(p.getUniqueId(), n + 1);
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 1.4f);
        Msg.bar(p, "§d" + (n + 1) + "번째 소원을 이뤘어요 §7(남은 소원 " + (2 - n) + "번)");
        return true;
    }
}
