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

/** 중력장 (SS): 주변 적을 자기 쪽으로 끌어당김 */
public class GravityField extends Ability {
    private static final double RADIUS = 7;
    private final Map<UUID, BukkitTask> running = new HashMap<>();

    public GravityField() {
        super("gravity", "중력장", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40,
                "주변 7칸 적에게 구속 IV 2초를 걸고 2초 동안 자신 쪽으로 빠르게 끌어당긴 뒤, 사방으로 멀리·높이 날려 보냄",
                "넉백 저항 30%");
    }

    @Override
    public int duration() { return 2; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        stop(p);
        java.util.List<LivingEntity> caught = enemies(p, RADIUS); // 쓴 순간 7칸 안의 적
        for (LivingEntity t : caught) t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 3)); // 구속 IV 2초
        int[] tick = {0};
        running.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!holds(p) || p.isDead()) { stop(p); return; }
            if (tick[0] >= duration() * 20) { launch(p, caught); stop(p); return; }
            for (LivingEntity t : caught) {
                if (!t.isValid() || t.getWorld() != p.getWorld() || !hostile(p, t)) continue;
                Location at = t.getLocation();
                Vector d = p.getLocation().toVector().subtract(at.toVector()).setY(0);
                double len = d.length();
                if (len <= 1.8) continue; // 1.8칸 안에서는 멈춰서 겹쳐 끼지 않게
                // 0.1초마다 조금씩 옮겨서 빠르게 끌어당김 (멀수록 빠름, 초당 약 4~9칸). 벽에 막히면 그 자리에 멈춤
                Location to = at.clone().add(d.normalize().multiply(Math.min(len - 1.8, Math.max(0.4, len * 0.12))));
                if (!to.getBlock().isPassable() || !to.clone().add(0, 1, 0).getBlock().isPassable()) continue;
                t.teleport(to);
                t.setFallDistance(0);
            }
            if (tick[0] % 4 == 0) p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 80, 3, 1, 3, 1.2);
            tick[0] += 2;
        }, 0L, 2L));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 0.6f);
        return true;
    }

    /** 2초가 끝나면 사방(사용자 중심에서 바깥쪽)으로 멀리·높이 날려 보냄. 피해는 없음 */
    private void launch(Player p, java.util.List<LivingEntity> caught) {
        var w = p.getWorld();
        w.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 2f, 0.6f);
        w.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, p.getLocation().add(0, 1, 0), 2, 0.5, 0.3, 0.5, 0);
        w.spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 120, 0.5, 0.5, 0.5, 0.6);
        java.util.Random rnd = new java.util.Random();
        for (LivingEntity t : caught) {
            if (!t.isValid() || t.getWorld() != w || !hostile(p, t) || t.getLocation().distance(p.getLocation()) > 12) continue;
            Vector out = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (out.lengthSquared() < 0.04) { double a = rnd.nextDouble() * Math.PI * 2; out = new Vector(Math.cos(a), 0, Math.sin(a)); }
            t.setVelocity(out.normalize().multiply(2.0).setY(1.2));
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
