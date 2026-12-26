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

/** 헤라 (L): 피해를 대신 받게 함 */
public class Hera extends Ability {
    public Hera() {
        super("hera", "헤라", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, 10,
                "가장 가까운 적과 맹세로 이어짐 (10초 동안)\n- 15칸 안의 적만 이을 수 있음\n- 나: 받는 피해의 50%를 그 적이 대신 받음\n- 그 적이 쓰러지면 맹세가 끊어짐", "최대 체력 +4");
    }

    private final Map<UUID, LivingEntity> sworn = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity best = null;
        double near = 16;
        for (LivingEntity t : enemies(p, 15)) {
            double d = t.getLocation().distance(p.getLocation());
            if (d < near) { near = d; best = t; }
        }
        if (best == null) return fail(p, "15칸 안에 적이 없어요");
        LivingEntity t = best;
        sworn.put(p.getUniqueId(), t);
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 0.7f);
        repeat(p, 5, duration() * 4, i -> {
            if (t.isDead() || t.getWorld() != p.getWorld() || !hostile(p, t)) { deactivate(p); return false; }
            Vector a = p.getLocation().add(0, 1, 0).toVector(), d = t.getLocation().add(0, 1, 0).toVector().subtract(a);
            for (double k = 0.05; k < 1; k += 0.07) p.getWorld().spawnParticle(Particle.DUST, a.clone().add(d.clone().multiply(k)).toLocation(p.getWorld()), 1, 0, 0, 0, 0, new Particle.DustOptions(Color.FUCHSIA, 0.9f));
            return true;
        });
        return true;
    }

    /** 1.6.2: 나눠 준 피해는 다시 나누지 않음 (헤라 둘이 서로 맹세해도 한 번만) */
    private static boolean sharing;

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        LivingEntity t = sworn.get(p.getUniqueId());
        if (t == null || !active(p) || sharing || e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        double half = e.getDamage() * 0.5;
        e.setDamage(half);
        if (half >= 0.5) Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !t.isDead() && t.getWorld() == p.getWorld()) { sharing = true; try { hurt(p, t, half); } finally { sharing = false; } } });
    }

    @Override
    public void forget(UUID u) { super.forget(u); sworn.remove(u); }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "hera_health", 4, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER); }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "hera_health"); }
}
