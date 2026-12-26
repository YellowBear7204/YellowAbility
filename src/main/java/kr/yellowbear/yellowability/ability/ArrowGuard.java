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

/** 화살 막이 (C): 투사체 지우기 */
public class ArrowGuard extends Ability {
    public ArrowGuard() {
        super("arrowguard", "화살 막이", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, 5,
                "적 투사체를 모두 없앰 (앞뒤·양옆·위아래 5칸 안, 5초 동안)\n- 화살 등 날아오는 투사체가 그 자리에서 사라짐\n- 몸에 닿은 투사체도 피해 없이 사라짐", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.8f);
        activate(p, duration());
        repeat(p, 1, duration() * 20, i -> {
            Location c = p.getLocation().add(0, 1, 0);
            if (i % 4 == 0) for (int a = 0; a < 20; a++) c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a * Math.PI / 10) * 3, 0, Math.sin(a * Math.PI / 10) * 3), 1, 0, 0, 0, 0);
            for (Entity x : c.getWorld().getNearbyEntities(c, 5, 5, 5)) {
                if (!(x instanceof Projectile pr) || !(pr.getShooter() instanceof Entity by) || !hostile(p, by)) continue;
                if (x instanceof AbstractArrow a && a.isInBlock()) continue;
                x.getWorld().spawnParticle(Particle.SMOKE, x.getLocation(), 8, 0.1, 0.1, 0.1, 0.02);
                x.remove();
            }
            return true;
        });
        return true;
    }

    /** 아주 빠른 화살이 한 틱에 닿아도 막음 */
    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (active(p) && e instanceof EntityDamageByEntityEvent h && h.getDamager() instanceof Projectile) { e.setCancelled(true); vanish(e); }
    }
}
