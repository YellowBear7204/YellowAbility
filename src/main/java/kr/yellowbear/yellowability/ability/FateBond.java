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

/** 운명의 끈 (C): 피해를 나눠 받게 함 */
public class FateBond extends Ability {
    public FateBond() {
        super("fatebond", "운명의 끈", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, 6,
                "바라보는 적과 이어짐 (최대 15칸, 6초 동안)\n- 내가 실제로 받은 피해의 40%를 적도 받음\n- 그 피해도 적 갑옷에 줄어듦 (철 갑옷 약 16%)\n- 내가 받은 기술 피해는 나누지 않음\n- 이어진 적이 죽으면 끝남", null);
    }

    private final Map<UUID, LivingEntity> tied = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "15칸 안에 바라보는 적이 없어요");
        tied.put(p.getUniqueId(), t);
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, 1f, 0.7f);
        repeat(p, 5, duration() * 4, i -> {
            if (t.isDead() || t.getWorld() != p.getWorld() || !hostile(p, t)) { deactivate(p); return false; }
            Vector a = p.getLocation().add(0, 1, 0).toVector(), d = t.getLocation().add(0, 1, 0).toVector().subtract(a);
            for (double k = 0.1; k < 1; k += 0.1) p.getWorld().spawnParticle(Particle.CRIMSON_SPORE, a.clone().add(d.clone().multiply(k)).toLocation(p.getWorld()), 2, 0, 0, 0, 0);
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        LivingEntity t = tied.get(p.getUniqueId());
        if (t == null || !active(p) || dealing()) return;
        double share = e.getFinalDamage() * 0.4;
        if (share > 0) Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !t.isDead() && t.getWorld() == p.getWorld()) hurt(p, t, share); });
    }

    @Override
    public void forget(UUID u) { super.forget(u); tied.remove(u); }
}
