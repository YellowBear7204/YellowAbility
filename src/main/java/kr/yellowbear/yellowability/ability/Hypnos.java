package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 히프노스 (L, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)을 4초 동안 잠재움 (이동·공격 불가 + 실명). 피해를 받으면 바로 깸, 깨우는 첫 타격 피해 +6 */
public class Hypnos extends Ability {
    static final int RANGE = 15, SEC = 4;
    static final double WAKE = 6;
    static final Map<UUID, Long> ASLEEP = new HashMap<>();
    private static boolean listening;

    public Hypnos() {
        super("hypnos", "히프노스", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "바라보는 적을 잠재움 (최대 " + RANGE + "칸, 4초 동안)\n- 대상: 이동·공격 불가 + 실명\n- 피해를 받으면 바로 깸\n- 잠든 적을 깨우는 첫 공격 피해 +6 (누가 때려도, 화살·능력 포함)",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Wake(), plugin()); Fx.onClear(ASLEEP::clear); } }

    static boolean asleep(LivingEntity t) { return !ASLEEP.isEmpty() && ASLEEP.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis(); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, RANGE);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        double sec = SEC * Fx.factor(t, "sleep");
        p.getWorld().playSound(t.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 0.5f);
        if (sec <= 0) { fail(p, "잠들지 않는 적이에요"); return true; }
        double[] held = {0}; double want = sec;
        Fx.as("hypnos", () -> held[0] = Fx.hold(t, want, false)); // 1.6.6
        sec = held[0];
        if (sec <= 0) return true;
        ASLEEP.put(t.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000));
        Fx.effectFrom("hypnos", t, PotionEffectType.BLINDNESS, sec, 1);
        double s = sec;
        repeat(p, 10, (int) Math.ceil(s * 2), i -> { if (!asleep(t)) return false; t.getWorld().spawnParticle(Particle.NOTE, t.getLocation().add(0, 2.2, 0), 1, 0.2, 0.1, 0.2, 0); return true; });
        return true;
    }

    static void wake(LivingEntity t) {
        ASLEEP.remove(t.getUniqueId());
        Fx.clearFrom(t, "hypnos"); // 1.6.6: 다른 능력이 건 꼼짝 못함·실명은 그대로
        Fx.clearEffect("hypnos", t, PotionEffectType.BLINDNESS);
    }

    static final class Wake implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHurt(EntityDamageEvent e) {
            if (!(e.getEntity() instanceof LivingEntity t) || !asleep(t)) return;
            if (e instanceof EntityDamageByEntityEvent && !Installment.paying()) e.setDamage(e.getDamage() + WAKE);
            wake(t);
        }
    }
}
