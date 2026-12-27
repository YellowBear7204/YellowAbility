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

/** 제우스 (GOD): 번개 네 번, 한 번에 가운데 + 동서남북 5칸 */
public class Zeus extends Ability {
    public Zeus() {
        super("zeus", "제우스", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45, 0, // 1.3.2: 쿨 40 → 45
                "바라보는 곳에 번개를 4번 내림 (최대 30칸)\n- 한 번에 5개: 가운데 + 동서남북 5칸에 1개씩\n- 맞은 적: 피해 6 + 구속 I 1초\n- 범위: 가운데 6칸, 바깥 번개 3칸\n- 0.5초 간격, 한 차례에 한 번만 맞음", "번개 피해를 받지 않음\n- 낙하 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t0 = aim(p, target, 30);
        Block b0 = p.getTargetBlockExact(30);
        if (t0 == null && b0 == null) return fail(p, "30칸 안의 적이나 블록을 바라보세요");
        Location at = t0 != null ? t0.getLocation() : b0.getLocation().add(0.5, 1, 0.5);
        repeat(p, 10, 4, i -> {
            List<Location> bolts = new ArrayList<>(List.of(at));
            for (int[] d : new int[][]{{0, -5}, {5, 0}, {0, 5}, {-5, 0}}) bolts.add(ground(at.clone().add(d[0], 0, d[1]))); // 북·동·남·서
            for (Location b : bolts) at.getWorld().strikeLightningEffect(b);
            for (int a = 0; a < 36; a++) at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at.clone().add(Math.cos(a * Math.PI / 18) * 6, 0.3, Math.sin(a * Math.PI / 18) * 6), 1, 0, 0, 0, 0);
            Set<UUID> hitNow = new HashSet<>();
            for (LivingEntity t : enemies(p, at, 6)) if (hitNow.add(t.getUniqueId()) && hurtLightning(p, t, 6)) effect(t, PotionEffectType.SLOWNESS, 1, 1);
            for (Location b : bolts.subList(1, bolts.size())) for (LivingEntity t : enemies(p, b, 3))
                if (hitNow.add(t.getUniqueId()) && hurtLightning(p, t, 6)) effect(t, PotionEffectType.SLOWNESS, 1, 1);
            return true;
        });
        return true;
    }

    /** 바깥 번개가 땅에 떨어지게: 위아래 4칸 안에서 서 있을 자리 */
    private static Location ground(Location l) {
        Block b = l.getBlock();
        for (int dy = 0; dy <= 4; dy++) {
            Block d = b.getRelative(0, -dy, 0), u = b.getRelative(0, dy, 0);
            if (d.isPassable() && !d.getRelative(0, -1, 0).isPassable()) return d.getLocation().add(0.5, 0, 0.5);
            if (u.isPassable() && !u.getRelative(0, -1, 0).isPassable()) return u.getLocation().add(0.5, 0, 0.5);
        }
        return l;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.LIGHTNING || lightning()) e.setCancelled(true); // 1.6.5: 능력 번개도 (토르와 같게)
        else if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.5);
    }
}
