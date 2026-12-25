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

/** 지뢰 (B): 밟으면 터지는 함정 */
public class Landmine extends Ability {
    public Landmine() {
        super("landmine", "지뢰", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 12, 60,
                "바라보는 블록에 숨은 지뢰를 묻음 (6칸, 60초)\n- 최대 3개 (넘으면 가장 오래된 것부터 사라짐)\n- 적이 2칸 안에 오면 터짐 (묻고 1초 뒤부터)\n- 맞은 적(2칸 안): 피해 4 + 위로 띄움\n- 주변 2칸 블록이 부서져 떨어짐 (경기 후 복원)\n- 허공이면 안 묻히고 쿨타임도 안 돎", null);
    }

    private static final int RANGE = 6;
    private final Map<UUID, Deque<Location>> mines = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        // 1.0.1: 서 있는 곳 → 우클릭한(바라보는) 블록 위 (6칸 안, 허공이면 설치 안 하고 쿨타임도 안 돎)
        org.bukkit.block.Block b = p.getTargetBlockExact(RANGE, org.bukkit.FluidCollisionMode.NEVER);
        if (b == null || !b.getType().isSolid()) return fail(p, RANGE + "칸 안의 땅(블록)을 바라보고 우클릭하세요");
        if (!b.getRelative(0, 1, 0).isPassable()) return fail(p, "그 블록 위가 막혀 있어요");
        Location at = b.getLocation().add(0.5, 1.1, 0.5);
        Deque<Location> l = mines.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        if (l.size() >= 3) l.removeFirst();
        l.addLast(at);
        p.playSound(at, Sound.BLOCK_STONE_PRESSURE_PLATE_CLICK_ON, 1f, 0.7f);
        repeat(p, 4, duration() * 5, i -> {
            if (!l.contains(at)) return false;
            if (i % 5 == 0) p.spawnParticle(Particle.SMOKE, at, 4, 0.15, 0, 0.15, 0); // 주인에게만 보임
            if (i == duration() * 5 - 1) { l.remove(at); return false; }
            if (i < 5 || enemies(p, at, 2).isEmpty()) return true; // 묻고 1초 뒤부터
            l.remove(at);
            at.getWorld().spawnParticle(Particle.EXPLOSION, at, 3, 0.5, 0.3, 0.5, 0);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.2f);
            for (LivingEntity t : enemies(p, at, 2)) if (hurt(p, t, 4)) // 1.3.1: 범위 2칸, 피해 4
                shove(p, t, t.getVelocity().setY(0.7));
            Blast.blocks(plugin(), at.clone().add(0, -0.6, 0), 2, 4f); // 1.3.1: TNT처럼 주변 2칸 블록이 부서지고 아이템으로 떨어짐 (경기 끝에 복원)
            return false;
        });
        return true;
    }

    @Override
    public void forget(UUID u) { super.forget(u); mines.remove(u); }
}
