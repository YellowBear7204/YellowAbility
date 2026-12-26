package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 제갈량 (SS, 1.6.0): 철괴 우클릭 = 5초 동안 날아오는 화살을 모두 받아 냄 (피해 없음). 끝나면 받은 화살을 바라보는 방향으로 한꺼번에 쏨 (최대 12발). 없으면 쿨타임 절반 */
public class Zhuge extends Ability {
    static final int SEC = 5, MAX = 12;
    private final Map<UUID, Integer> caught = new HashMap<>();

    public Zhuge() {
        super("zhuge", "제갈량", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "5초 동안 날아오는 화살을 모두 받아 냄 (피해 없음)\n- 끝나면 받아 낸 화살을 바라보는 방향으로 한꺼번에 쏨 (최대 12발)\n- 받아 낸 화살이 없으면 쿨타임 절반",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        caught.put(p.getUniqueId(), 0);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1.5f, 0.6f);
        repeat(p, 5, SEC * 4 + 1, i -> {
            if (i < SEC * 4) { p.getWorld().spawnParticle(Particle.CRIT, p.getLocation().add(0, 1.2, 0), 2, 0.6, 0.6, 0.6, 0); return true; }
            deactivate(p);
            int n = Math.min(MAX, caught.getOrDefault(p.getUniqueId(), 0));
            caught.remove(p.getUniqueId());
            if (n == 0) { plugin().abilities().cutCooldown(p, 0.5); return false; }
            var r = ThreadLocalRandom.current();
            for (int k = 0; k < n; k++) {
                Vector d = p.getEyeLocation().getDirection().add(new Vector(r.nextGaussian() * 0.06, r.nextGaussian() * 0.04, r.nextGaussian() * 0.06)).normalize().multiply(3);
                Arrow a = p.launchProjectile(Arrow.class, d);
                a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                a.setCritical(true);
            }
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.5f, 0.6f);
            return false;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!active(p) || !(e instanceof EntityDamageByEntityEvent b) || !(b.getDamager() instanceof AbstractArrow a)) return;
        e.setCancelled(true);
        a.remove();
        caught.merge(p.getUniqueId(), 1, Integer::sum);
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 1f, 1.4f);
    }

    @Override
    public void reset(Player p) { deactivate(p); caught.remove(p.getUniqueId()); }
}
