package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 워든 (GOD, 1.5.0): 철괴 좌클릭 = 1초 동안 소리를 모은 뒤 바라보는 방향으로 음파 (20칸, 벽 통과, 한 줄의 적 모두 피해 7 갑옷 무시 + 어둠 4초).
 * 패시브: 최대 체력 +4, 넉백 저항 100% (자기장에는 밀림), 15칸 안에서 움직이는 적 발광 (웅크리면 안 들킴), 이동 속도 10% 감소
 */
public class Warden extends Ability {
    static final int RANGE = 20, SENSE = 15;
    static final double HURT = 7, HP = 4, SLOW = 0.10;
    static final String HEALTH = "warden_health", KB = "warden_knockback", BOOM = "warden_explosion", SPEED = "warden_speed";
    static Warden INSTANCE;
    private final Map<UUID, Map<UUID, Location>> lastAt = new HashMap<>();

    public Warden() {
        super("warden", "워든", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.LEFT_CLICK, 55, 0,
                "바라보는 방향으로 음파를 쏨 (최대 " + RANGE + "칸)\n- 맞은 적: 피해 7 (갑옷 무시) + 어둠 4초\n- 벽을 통과하고, 한 줄에 있는 적은 모두 맞음\n- 쏘기 전 1초 동안 소리가 남",
                "최대 체력 +4\n- 넉백 저항 100% (자기장에는 밀림)\n- " + SENSE + "칸 안에서 움직이는 적이 발광 (웅크리면 안 들킴)\n- 이동 속도 10% 감소");
        INSTANCE = this;
    }

    /** e 가 워든을 가진 플레이어인지 (능력의 밀치기·띄우기를 받지 않음) */
    public static boolean immune(Entity e) { return INSTANCE != null && e instanceof Player q && INSTANCE.plugin().abilities().has(q, INSTANCE); }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, HP, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB, 1, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE, BOOM, 1, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, SPEED, -SLOW, AttributeModifier.Operation.ADD_SCALAR);
        tick(10, this::sense);
    }

    /** 0.5초마다: 15칸 안에서 걷거나 뛴 적(웅크리지 않은)에게 1.5초 발광 */
    private void sense(Player p) {
        Set<UUID> seen = new HashSet<>();
        lastAt.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        for (LivingEntity t : enemies(p, SENSE)) {
            seen.add(t.getUniqueId());
            Location now = t.getLocation(), before = lastAt.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).put(t.getUniqueId(), now.clone());
            if (before == null || before.getWorld() != now.getWorld()) continue;
            double dx = now.getX() - before.getX(), dy = now.getY() - before.getY(), dz = now.getZ() - before.getZ();
            if (dx * dx + dy * dy + dz * dz < 0.04) continue;
            if (t instanceof Player q && q.isSneaking()) continue;
            effect(t, PotionEffectType.GLOWING, 1.5, 1);
        }
        lastAt.get(p.getUniqueId()).keySet().retainAll(seen);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 2f, 1f);
        repeat(p, 1, 21, i -> {
            if (i < 20) { p.getWorld().spawnParticle(Particle.SCULK_SOUL, p.getEyeLocation(), 2, 0.3, 0.3, 0.3, 0.01); return true; }
            boom(p);
            return false;
        });
        return true;
    }

    private void boom(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        p.getWorld().playSound(eye, Sound.ENTITY_WARDEN_SONIC_BOOM, 3f, 1f);
        for (int d = 1; d <= RANGE; d++) p.getWorld().spawnParticle(Particle.SONIC_BOOM, eye.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        Set<LivingEntity> hitList = new HashSet<>();
        for (double d = 0.5; d <= RANGE; d += 0.5) {
            Location at = eye.clone().add(dir.clone().multiply(d));
            for (Entity e : at.getWorld().getNearbyEntities(at, 1.2, 1.2, 1.2)) {
                if (!(e instanceof LivingEntity t) || hitList.contains(t) || !hostile(p, t)) continue;
                if (!t.getBoundingBox().expand(0.6).contains(at.toVector())) continue;
                hitList.add(t);
            }
        }
        for (LivingEntity t : hitList) if (hurtPierce(p, t, HURT)) effect(t, PotionEffectType.DARKNESS, 4, 1);
    }

    @Override
    public void reset(Player p) {
        lastAt.remove(p.getUniqueId());
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HEALTH);
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB);
        Attrs.remove(p, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE, BOOM);
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, SPEED);
    }
}
