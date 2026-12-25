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
        super("whitehole", "화이트홀", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 45,
                "주변 적을 사방으로 날려 보냄 (8칸 안)\n- 쓰고 0.5초 뒤에 터짐\n- 맞은 적: 피해 8 + 멀리·높이 날아감\n- 나에게서 그 적 쪽 방향으로 날아감\n- 적이 나보다 높으면 더 높이, 낮으면 덜 높이",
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
            // 1.3.1: 사용자 → 적 방향 그대로(높낮이 포함) 날림. 같은 높이면 예전과 같은 세기(수평 2.0, 위 1.2), 위에 있으면 더 높이, 아래면 덜 높이
            Vector out = t.getLocation().add(0, t.getHeight() / 2, 0).toVector().subtract(p.getLocation().add(0, p.getHeight() / 2, 0).toVector());
            if (out.clone().setY(0).lengthSquared() < 0.04) { double a = rnd.nextDouble() * Math.PI * 2; out = new Vector(Math.cos(a), out.getY(), Math.sin(a)); }
            out.normalize();
            Vector v = out.clone().setY(0).normalize().multiply(2.0 * Math.sqrt(1 - Math.min(0.81, out.getY() * out.getY())));
            v.setY(Math.max(0.7, Math.min(1.6, 1.2 + out.getY() * 0.8))); // 위·아래 차이는 조금만 (예전 1.2 와 비슷하게)
            if (hurt(p, t, DAMAGE)) Bukkit.getScheduler().runTask(plugin(), () -> { if (t.isValid() && !t.isDead()) shove(p, t, v); }); // 맞은 넉백 뒤에 날림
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
