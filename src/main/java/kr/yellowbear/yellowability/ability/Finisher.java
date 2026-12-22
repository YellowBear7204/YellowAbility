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

/** 마무리 일격 (S): 잃은 체력 비례 피해 */
public class Finisher extends Ability {
    public Finisher() {
        super("finisher", "마무리 일격", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 15, 0,
                "철괴로 때린 상대에게, 그 상대가 잃은 체력의 40%만큼 추가 피해 (최대 8)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var max = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        double lost = (max == null ? 20 : max.getValue()) - target.getHealth();
        if (lost < 1) return fail(p, "상대가 체력을 잃지 않았어요");
        bonus(p, target, hit, Math.min(8, lost * 0.4));
        target.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.2);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.2f, 0.6f);
        return true;
    }
}
