package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** 지진 (SS): 땅을 내리쳐 주변을 띄움 */
public class Quake extends Ability {
    public Quake() {
        super("quake", "지진", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, 5,
                "땅 위에서 쓰면 5초 동안 1.5초마다 주변 15칸 적에게 피해 6 + 위로 띄움 + 구속 I 3초 (공중에 뜬 적도 맞음)", "낙하 피해 30% 감소");
    }

    private static final double RADIUS = 15; // 1.3.7: 12칸 → 15칸 (피해·파티클 모두)

    @Override
    public int duration() { return 5; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!grounded(p)) return fail(p, "땅 위에서만 쓸 수 있어요");
        activate(p, duration());
        repeat(p, 30, 4, i -> { // 1.0.1: 5초 동안 1.5초마다 (0·1.5·3·4.5초, 모두 4번)
            for (LivingEntity t : enemies(p, RADIUS)) { // 1.3.6: 땅 위 적만 → 공중에 뜬 적도
                if (!hurt(p, t, 6)) continue;
                t.setVelocity(new Vector(0, 0.8, 0));
                effect(t, PotionEffectType.SLOWNESS, 3, 1);
            }
            Block under = p.getLocation().getBlock().getRelative(0, -1, 0);
            org.bukkit.block.data.BlockData bd = under.getType().isSolid() ? under.getBlockData() : org.bukkit.Material.DIRT.createBlockData();
            // 블록 파편: 피해 범위와 같은 반지름 15칸 원 전체 (테두리 + 안쪽 흩뿌림)
            org.bukkit.Location c = p.getLocation();
            for (int k = 0; k < 72; k++) { double a = k * Math.PI * 2 / 72; p.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(a) * RADIUS, 0.2, Math.sin(a) * RADIUS), 3, 0.2, 0.1, 0.2, 0.1, bd); }
            for (int k = 0; k < 220; k++) { double a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * RADIUS; p.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(a) * d, 0.2, Math.sin(a) * d), 2, 0.2, 0.1, 0.2, 0.1, bd); }
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_EMERGE, 1.2f, 0.7f); // 땅 흔들림
            return true;
        });
        return true;
    }

    /** 발밑 0.6칸 안에 막힌 블록이 있는지 (모서리에 서 있어도 인정) */
    private static boolean grounded(LivingEntity t) {
        for (double x : new double[]{-0.3, 0, 0.3}) for (double z : new double[]{-0.3, 0, 0.3})
            if (!t.getLocation().add(x, -0.6, z).getBlock().isPassable()) return true;
        return false;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.7);
    }
}
