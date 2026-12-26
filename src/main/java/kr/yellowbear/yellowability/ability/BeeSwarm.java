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

/** 벌 떼 (B): 벌 소환 */
public class BeeSwarm extends Ability {
    public BeeSwarm() {
        super("bees", "벌 떼", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.LEFT_CLICK, 40, 8,
                "바라보는 적에게 벌 3마리를 보냄 (최대 18칸)\n- 8초 동안 그 적을 따라가 쏨 (벌마다 1번)\n- 쏘인 적: 독 (보통 난이도 10초, 어려움 18초, 쉬움은 독 없음)\n- 적이 죽으면 벌이 사라짐", "독에 걸리지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 18);
        if (t == null) return fail(p, "18칸 안에 바라보는 적이 없어요");
        List<Bee> bees = new ArrayList<>();
        for (int k = 0; k < 3; k++) bees.add(track(p, p.getWorld().spawn(p.getEyeLocation().add(p.getLocation().getDirection()), Bee.class, b -> {
            b.setAdult();
            b.setPersistent(false);
            b.getAttribute(Attribute.GENERIC_FLYING_SPEED).setBaseValue(1.2);
        })));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 1f, 1f);
        repeat(p, 5, duration() * 4 + 1, i -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (i == duration() * 4 || t.isDead() || !hostile(p, t)) { bees.forEach(Entity::remove); return false; }
            for (Bee b : bees) if (b.isValid() && !b.hasStung()) { b.setAnger(200); b.setTarget(t); }
            return true;
        }, () -> bees.forEach(Entity::remove));
        return true;
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }
}
