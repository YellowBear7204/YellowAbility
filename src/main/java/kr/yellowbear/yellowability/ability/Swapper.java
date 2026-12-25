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

/** 자리바꿈 (A): 적과 위치 교환 */
public class Swapper extends Ability {
    public Swapper() {
        super("swap", "자리바꿈", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "바라보는 적과 자리를 바꿈 (최대 20칸)\n- 적: 구속 I 2초\n- 벽 너머의 적은 겨눌 수 없음", "낙하 피해 30% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (t == null) return fail(p, "20칸 안에 바라보는 적이 없어요");
        Location mine = p.getLocation(), theirs = t.getLocation();
        Location to = theirs.clone(), from = mine.clone();
        to.setDirection(mine.toVector().subtract(theirs.toVector()).setY(0)); // 서로 마주 보게
        from.setDirection(theirs.toVector().subtract(mine.toVector()).setY(0));
        for (Location l : List.of(mine, theirs)) l.getWorld().spawnParticle(Particle.PORTAL, l.clone().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.4);
        p.teleport(to); p.setFallDistance(0);
        t.teleport(from); t.setFallDistance(0);
        effect(t, PotionEffectType.SLOWNESS, 2, 1);
        p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.4f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.7);
    }
}
