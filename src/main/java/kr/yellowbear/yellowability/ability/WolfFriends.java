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

/** 늑대 친구 (S): 늑대 소환 */
public class WolfFriends extends Ability {
    public WolfFriends() {
        super("wolffriends", "늑대 친구", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, 15,
                "늑대 2마리를 불러 함께 싸움 (15초 동안)\n- 늑대마다 16칸 안의 가장 가까운 적을 공격\n- 늑대 체력 16\n- 같은 팀·길들인 동물은 노리지 않음", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<Wolf> pets = new ArrayList<>();
        for (int k = 0; k < 2; k++) pets.add(track(p, p.getWorld().spawn(p.getLocation(), Wolf.class, w -> {
            w.setOwner(p);
            w.setAdult();
            w.setPersistent(false);
            w.setCustomName("§f" + p.getName() + "의 늑대");
            w.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(16);
            w.setHealth(16);
        })));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_HOWL, 1f, 1f);
        repeat(p, 10, duration() * 2 + 1, i -> { // 1.6.3: 주인이 죽거나 능력을 잃어도 남지 않게 (onStop)
            if (i == duration() * 2) { pets.forEach(Entity::remove); return false; }
            for (Wolf w : pets) {
                if (!w.isValid()) continue;
                w.setSitting(false);
                LivingEntity best = null;
                double near = 17;
                for (LivingEntity t : enemies(p, w.getLocation(), 16)) {
                    double d = t.getLocation().distance(w.getLocation());
                    if (!(t instanceof Tameable) && d < near) { near = d; best = t; }
                }
                w.setTarget(best); // 아군이나 관전자를 물지 않게 계속 다시 정함
            }
            return true;
        }, () -> pets.forEach(Entity::remove));
        return true;
    }
}
