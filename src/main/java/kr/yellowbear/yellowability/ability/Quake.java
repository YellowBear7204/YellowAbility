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

/** 지진 (L, 1.3.2 다시 만듦): 10초 동안 주변 12칸 안의 땅에 닿은 적에게 피해 4.5 + 띄움 (같은 적은 1초마다 한 번) */
public class Quake extends Ability {
    static final double RADIUS = 12, DAMAGE = 4.5;
    static final int SEC = 10;
    static final long GAP_MS = 1000; // 같은 적을 다시 칠 수 있는 간격

    public Quake() {
        super("earthquake", "지진", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "내 주변 땅을 흔듦 (12칸 안, 10초 동안)\n- 맞은 적: 피해 4.5 + 위로 띄움\n- 땅에 닿아 있는 적만 맞음 (공중은 안 맞음)\n- 같은 적은 1초에 한 번만 맞음\n- 땅 위에 서 있을 때만 쓸 수 있음", "낙하 피해 30% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!grounded(p)) return fail(p, "땅 위에서만 쓸 수 있어요");
        activate(p, SEC);
        java.util.Map<java.util.UUID, Long> last = new java.util.HashMap<>();
        repeat(p, 2, SEC * 10, i -> { // 0.1초마다 10초 동안
            long now = System.currentTimeMillis();
            for (LivingEntity t : enemies(p, RADIUS)) {
                if (!grounded(t) || now - last.getOrDefault(t.getUniqueId(), 0L) < GAP_MS) continue;
                if (!hurt(p, t, DAMAGE)) continue;
                last.put(t.getUniqueId(), now);
                shove(p, t, new Vector(0, 0.8, 0));
                t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation(), 20, 0.4, 0.1, 0.4, 0.1, t.getLocation().getBlock().getRelative(0, -1, 0).getBlockData());
            }
            if (i % 10 == 0) { // 1초마다 흔들림 효과
                Block under = p.getLocation().getBlock().getRelative(0, -1, 0);
                org.bukkit.block.data.BlockData bd = under.getType().isSolid() ? under.getBlockData() : org.bukkit.Material.DIRT.createBlockData();
                org.bukkit.Location c = p.getLocation();
                for (int k = 0; k < 60; k++) { double a = k * Math.PI * 2 / 60; p.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(a) * RADIUS, 0.2, Math.sin(a) * RADIUS), 3, 0.2, 0.1, 0.2, 0.1, bd); }
                for (int k = 0; k < 150; k++) { double a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * RADIUS; p.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(Math.cos(a) * d, 0.2, Math.sin(a) * d), 2, 0.2, 0.1, 0.2, 0.1, bd); }
                p.getWorld().playSound(c, Sound.ENTITY_WARDEN_EMERGE, 1.0f, 0.7f);
                if (i % 30 == 0) p.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.6f);
            }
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
