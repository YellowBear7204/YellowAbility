package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 크리퍼 (A, 1.5.0): 철괴 우클릭 = 1.5초 뒤 내 자리에서 폭발 (5칸, 한가운데 14 → 5칸에서 6, 나는 폭발 피해 대신 체력 6 소모, 체력 6 이하면 못 씀).
 * 터지기 전까지 깜빡이고 치익 소리. 블록은 경기 후 복원. 패시브: 폭발 피해 50% 감소, 번개에 맞으면 충전 (다음 폭발 피해 1.5배)
 */
public class Creeper extends Ability {
    static final int FUSE = 30;
    static final double R = 5, CENTER = 14, EDGE = 6, COST = 6, CHARGED = 1.5;
    private final Set<UUID> charged = new HashSet<>();

    public Creeper() {
        super("creeper", "크리퍼", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 35, 0,
                "1.5초 뒤 내 자리에서 폭발함 (5칸)\n- 피해: 한가운데 14, 멀수록 줄어 5칸에서 6\n- 나: 폭발 피해를 받지 않는 대신 체력 6 소모\n- 터지기 전까지 몸이 깜빡이고 치익 소리가 남\n- 체력이 6 이하면 쓸 수 없음\n- 부서진 블록은 경기 후 복원",
                "폭발 피해 50% 감소\n- 번개에 맞으면 충전되어 다음 폭발 피해 1.5배");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (p.getHealth() <= COST) return fail(p, "체력이 6 이하라 쓸 수 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 1.5f, 1f);
        repeat(p, 1, FUSE + 1, i -> {
            if (i < FUSE) {
                if (i % 6 == 0) p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 3, 0, true, false, false)); // 깜빡임
                if (i % 5 == 0) p.getWorld().spawnParticle(Particle.WHITE_ASH, p.getLocation().add(0, 1, 0), 15, 0.4, 0.6, 0.4, 0.01);
                return true;
            }
            explode(p);
            return false;
        });
        return true;
    }

    private void explode(Player p) {
        Location at = p.getLocation();
        boolean power = charged.remove(p.getUniqueId());
        p.setHealth(Math.max(1, p.getHealth() - COST)); // 폭발 피해 대신
        MeteorFire.blast(at, 3f);
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1f);
        for (LivingEntity t : enemies(p, at, R)) {
            double d = Math.min(R, t.getLocation().distance(at));
            double dmg = CENTER - (CENTER - EDGE) * d / R;
            hurtExplosion(p, t, power ? dmg * CHARGED : dmg);
        }
        if (power) p.sendMessage("§a충전된 폭발! §7(피해 1.5배)");
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) {
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> e.setDamage(e.getDamage() * 0.5);
            case LIGHTNING -> { if (charged.add(p.getUniqueId())) { p.sendMessage("§b번개를 맞아 충전되었어요! §7(다음 폭발 피해 1.5배)"); p.getWorld().playSound(p.getLocation(), Sound.ENTITY_CREEPER_PRIMED, 1f, 0.5f); } }
            default -> {}
        }
    }

    @Override
    public void reset(Player p) { charged.remove(p.getUniqueId()); }
}
