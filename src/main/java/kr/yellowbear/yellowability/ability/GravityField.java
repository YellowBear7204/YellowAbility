package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 화이트홀 (SS, 1.1.1 중력장에서 바뀜): 주변 적을 사방으로 날려 보냄 */
public class GravityField extends Ability {
    private final Map<UUID, BukkitTask> running = new HashMap<>();

    public GravityField() {
        super("gravity", "화이트홀", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45,
                "0.5초 뒤 주변 8칸 적을 사방으로 멀리·높이 날려 보내며 피해 8",
                "넉백 저항 30%");
    }

    /** 1.1.1 화이트홀: 0.5초 뒤 주변 8칸 적을 사방으로 멀리·높이 날리며 피해 8. 지속시간 없음 */
    static final double RANGE = 8, DAMAGE = 8;

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        stop(p);
        var w = p.getWorld();
        w.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);
        w.spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 60, 1.5, 1, 1.5, 0.05);
        running.put(p.getUniqueId(), Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            running.remove(p.getUniqueId());
            if (!holds(p) || p.isDead()) return;
            launch(p, enemies(p, RANGE));
        }, 10L));
        return true;
    }

    /** 사방(사용자 중심에서 바깥쪽)으로 멀리·높이 날려 보내며 피해 */
    private void launch(Player p, java.util.List<LivingEntity> caught) {
        var w = p.getWorld();
        w.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 2f, 0.6f);
        w.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, p.getLocation().add(0, 1, 0), 2, 0.5, 0.3, 0.5, 0);
        w.spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 150, 0.5, 0.5, 0.5, 0.6);
        java.util.Random rnd = new java.util.Random();
        for (LivingEntity t : caught) {
            if (!t.isValid() || t.getWorld() != w || !hostile(p, t)) continue;
            Vector out = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (out.lengthSquared() < 0.04) { double a = rnd.nextDouble() * Math.PI * 2; out = new Vector(Math.cos(a), 0, Math.sin(a)); }
            Vector v = out.normalize().multiply(2.0).setY(1.2);
            if (hurt(p, t, DAMAGE)) Bukkit.getScheduler().runTask(plugin(), () -> { if (t.isValid() && !t.isDead()) t.setVelocity(v); }); // 맞은 넉백 뒤에 날림
        }
    }

    private void stop(Player p) {
        BukkitTask t = running.remove(p.getUniqueId());
        if (t != null) t.cancel();
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "gravity_knockback", 0.3, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void reset(Player p) {
        stop(p);
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "gravity_knockback");
    }
}
