package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;

/** 구울 (A, 1.6.0): 철괴 우클릭 = 플레이어가 죽은 자리 5칸 안에서 시체를 먹음: 체력 10 회복 + 힘 I 10초 (60초 안의 자리, 한 자리에 1번) */
public class Ghoul extends Ability {
    private final Set<String> eaten = new HashSet<>();

    public Ghoul() {
        super("ghoul", "구울", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 15, 0,
                "플레이어가 죽은 자리 5칸 안에서 쓰면 시체를 먹음\n- 체력 10 회복 + 힘 I 10초\n- 죽은 지 60초가 지난 자리는 안 됨, 한 자리에 1번",
                null);
        Fx.onClear(eaten::clear);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (Fx.Death d : Fx.deathsSince(60_000)) {
            if (!d.player() || d.at().getWorld() != p.getWorld() || d.at().distanceSquared(p.getLocation()) > 25) continue;
            String k = d.who() + "@" + d.time();
            if (!eaten.add(k)) continue;
            heal(p, 10);
            buff(p, PotionEffectType.STRENGTH, 10, 1);
            p.getWorld().spawnParticle(Particle.BLOCK, d.at().clone().add(0, 0.5, 0), 30, 0.4, 0.3, 0.4, org.bukkit.Material.REDSTONE_BLOCK.createBlockData());
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EAT, 1.5f, 0.6f);
            return true;
        }
        return fail(p, "5칸 안에 60초 안에 플레이어가 죽은 자리가 없어요");
    }
}
