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

/** 늪 (A): 느려지는 구역 */
public class Swamp extends Ability {
    public Swamp() {
        super("swamp", "늪", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, 6,
                "바라보는 곳(최대 15칸)에 반경 4칸 늪을 6초 동안 만듦. 안의 적은 구속 III + 1초마다 피해 1", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t0 = aim(p, target, 15);
        Block b0 = p.getTargetBlockExact(15);
        if (t0 == null && b0 == null) return fail(p, "15칸 안의 적이나 블록을 바라보세요");
        Location at = t0 != null ? t0.getLocation() : b0.getLocation().add(0.5, 1, 0.5);
        at.getWorld().playSound(at, Sound.BLOCK_MUD_PLACE, 1.2f, 0.6f);
        repeat(p, 10, duration() * 2, i -> {
            at.getWorld().spawnParticle(Particle.ITEM_SLIME, at.clone().add(0, 0.2, 0), 40, 2, 0.1, 2, 0);
            for (LivingEntity t : enemies(p, at, 4)) {
                effect(t, PotionEffectType.SLOWNESS, 1, 3);
                if (i % 2 == 0) sting(p, t, 1);
            }
            return true;
        });
        return true;
    }
}
