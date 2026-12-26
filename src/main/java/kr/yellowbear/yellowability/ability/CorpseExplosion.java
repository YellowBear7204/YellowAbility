package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 시체 폭발 (S, 1.6.0): 철괴 우클릭 = 최근 30초 안에 플레이어나 몹이 죽은 자리를 모두 터뜨림 (40칸 안), 자리마다 반경 4칸 피해 8 */
public class CorpseExplosion extends Ability {
    public CorpseExplosion() {
        super("corpseexplosion", "시체 폭발", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "최근 30초 안에 플레이어나 몹이 죽은 자리를 모두 터뜨림 (40칸 안)\n- 자리마다 반경 4칸 피해 8\n- 죽은 자리가 없으면 쓸 수 없음 (쿨타임 안 돎)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<Location> spots = new ArrayList<>();
        for (Fx.Death d : Fx.deathsSince(30_000))
            if (d.at().getWorld() == p.getWorld() && d.at().distanceSquared(p.getLocation()) <= 40 * 40) spots.add(d.at());
        if (spots.isEmpty()) return fail(p, "40칸 안에 최근 30초 동안 죽은 자리가 없어요");
        for (Location c : spots) {
            c.getWorld().spawnParticle(Particle.EXPLOSION, c, 3, 0.5, 0.5, 0.5, 0);
            c.getWorld().spawnParticle(Particle.BLOCK, c, 20, 0.5, 0.5, 0.5, org.bukkit.Material.REDSTONE_BLOCK.createBlockData());
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.8f);
            Set<LivingEntity> hitHere = new HashSet<>(enemies(p, c, 4));
            for (LivingEntity t : hitHere) hurtExplosion(p, t, 8);
        }
        return true;
    }
}
