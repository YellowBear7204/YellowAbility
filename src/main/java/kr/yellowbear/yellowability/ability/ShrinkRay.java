package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.*;

/** 축소 광선 (S, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 절반 크기로 (7초). 적: 근접 피해 30% 감소 + 근접 공격 거리 -1칸 + 받는 넉백 1.5배 */
public class ShrinkRay extends Ability {
    static final int SEC = 7;
    static final Map<UUID, Long> SMALL = new HashMap<>();
    private static boolean listening;

    public ShrinkRay() {
        super("shrinkray", "축소 광선", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "바라보는 적을 절반 크기로 줄임 (최대 15칸, 7초 동안)\n- 적: 근접 피해 30% 감소 + 근접 공격 거리 -1칸\n- 적: 받는 넉백 1.5배",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(SMALL::clear);
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onHit(EntityDamageByEntityEvent e) {
                if (!(e.getEntity() instanceof LivingEntity t) || SMALL.getOrDefault(t.getUniqueId(), 0L) < System.currentTimeMillis()) return;
                Bukkit.getScheduler().runTask(plugin(), () -> { if (t.isValid()) { var v = t.getVelocity(); t.setVelocity(new org.bukkit.util.Vector(v.getX() * 1.5, v.getY(), v.getZ() * 1.5)); } });
            }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Fx.attr(t, Attribute.GENERIC_SCALE, "shrink_scale", -0.5, AttributeModifier.Operation.MULTIPLY_SCALAR_1, SEC);
        Fx.attr(t, Attribute.GENERIC_ATTACK_DAMAGE, "shrink_hit", -0.3, AttributeModifier.Operation.MULTIPLY_SCALAR_1, SEC);
        if (t instanceof Player) Fx.attr(t, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, "shrink_reach", -1, AttributeModifier.Operation.ADD_NUMBER, SEC);
        SMALL.put(t.getUniqueId(), System.currentTimeMillis() + SEC * 1000L);
        for (double s = 0; s < p.getEyeLocation().distance(t.getEyeLocation()); s += 0.5)
            p.getWorld().spawnParticle(Particle.DUST, p.getEyeLocation().add(t.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize().multiply(s)), 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.AQUA, 0.8f));
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 2f);
        return true;
    }
}
