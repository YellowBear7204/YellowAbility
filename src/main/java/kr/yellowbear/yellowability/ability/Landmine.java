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
                "서 있는 곳에 숨은 지뢰를 묻음(최대 3개, 60초). 적이 2칸 안에 오면 터져서 주변 3칸 적에게 피해 6 + 위로 띄움", null);
    }

    private final Map<UUID, Deque<Location>> mines = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!p.isOnGround()) return fail(p, "땅 위에서만 묻을 수 있어요");
        Location at = p.getLocation().add(0, 0.1, 0);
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
            for (LivingEntity t : enemies(p, at, 3)) if (hurt(p, t, 6)) t.setVelocity(t.getVelocity().setY(0.7));
            return false;
        });
        return true;
    }

    @Override
    public void forget(UUID u) { super.forget(u); mines.remove(u); }
}
