package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 운석 (L): 하늘에서 큰 한 방 */
public class FallingStar extends Ability {
    /** 이 거리(칸) 안이 더 아픈 자리 (폭발 18), 밖은 폭발 13 */
    static final double CORE = 3;
    public FallingStar() {
        super("meteorite", "운석", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 70, 0,
                "바라보는 곳(최대 50칸)에 1초 뒤 운석이 떨어져 큰 폭발로 블록이 부서져 구덩이(반지름 10칸, 깊이 5칸)가 생기고, 떨어진 곳 3칸 안 적은 폭발 피해 18 + 피해 5, 10칸 안 나머지 적은 폭발 피해 13 + 피해 5, 모두 불 4초, 파인 구덩이 안에 번지지 않는 불을 남김 (부서진 블록은 경기가 끝나면 되돌아옴)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t0 = aim(p, target, 50);
        Block b0 = p.getTargetBlockExact(50);
        if (t0 == null && b0 == null) return fail(p, "50칸 안의 적이나 블록을 바라보세요");
        Location at = t0 != null ? t0.getLocation() : b0.getLocation().add(0.5, 1, 0.5);
        at.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 2f, 0.5f);
        repeat(p, 2, 11, i -> { // 0.1초마다, 1초 뒤 떨어짐
            World w = at.getWorld();
            for (int a = 0; a < 60; a++) w.spawnParticle(Particle.DUST, at.clone().add(Math.cos(a * Math.PI / 30) * 10, 0.2, Math.sin(a * Math.PI / 30) * 10), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.ORANGE, 1.2f));
            Location star = at.clone().add(0, (10 - i) * 2.4, 0);
            w.spawnParticle(Particle.FLAME, star, 60, 1.0, 1.0, 1.0, 0.04);
            w.spawnParticle(Particle.LAVA, star, 10, 0.7, 0.7, 0.7, 0);
            if (i < 10) return true;
            MeteorFire.crater(at, 10, 5); // 큰 폭발: 반지름 10칸, 가운데 깊이 5칸 구덩이
            w.spawnParticle(Particle.EXPLOSION_EMITTER, at, 3, 2, 0.5, 2, 0);
            w.spawnParticle(Particle.FLAME, at, 200, 5, 0.5, 5, 0.05);
            w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
            for (LivingEntity t : enemies(p, at, 10)) if (hurtExplosion(p, t, t.getLocation().distance(at) <= CORE ? 18 : 13)) { hurt(p, t, 5); t.setFireTicks(Math.max(t.getFireTicks(), 80)); }
            MeteorFire.place(at, 10); // 파인 구덩이(반지름 10칸) 안에 번지지 않는 불, 꺼지지 않음 (게임이 끝나면 지움)
            return false;
        });
        return true;
    }
}
