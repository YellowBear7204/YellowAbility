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

/** 붕 띄우기 (B): 적을 띄움 */
public class Lifter extends Ability {
    public Lifter() {
        super("lift", "붕 띄우기", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 20, 0,
                "바라보는 적(최대 20칸)을 2초 동안 하늘로 떠오르게 함 (떨어질 때 낙하 피해)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (t == null) return fail(p, "20칸 안에 바라보는 적이 없어요");
        effect(t, PotionEffectType.LEVITATION, 2, 5);
        t.getWorld().spawnParticle(Particle.CLOUD, t.getLocation(), 25, 0.4, 0.1, 0.4, 0.05);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_SHULKER_SHOOT, 1f, 1.2f);
        return true;
    }
}
