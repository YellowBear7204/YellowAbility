package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 광전사 (SS, 패시브): 체력이 적을수록 세짐 */
public class Berserker extends Ability {
    private final Map<UUID, BukkitTask> watch = new HashMap<>();

    public Berserker() {
        super("berserker", "광전사", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "체력이 80% 이하면 근접 피해 10% 증가, 60% 이하면 20%, 40% 이하면 30% 증가 + 신속 I, 20% 이하면 50% 증가 + 힘 I + 신속 II (가장 높은 단계 하나만)", SAME);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) { return false; }

    /** 남은 체력 비율 */
    private double ratio(Player p) { return p.getHealth() / maxHealth(p); }

    /** 근접 피해 배율 (가장 높은 단계 하나만) */
    static double multiplier(double r) { return r <= 0.2 ? 1.5 : r <= 0.4 ? 1.3 : r <= 0.6 ? 1.2 : r <= 0.8 ? 1.1 : 1.0; } // 1.3.1: 80·60·40·20%

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() * multiplier(ratio(p))); }

    @Override
    public void onGain(Player p) {
        reset(p);
        // 0.2초마다 체력을 보고 신속·힘을 켜고 끔 (단계를 벗어나면 바로 해제)
        watch.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!p.isOnline() || !plugin().abilities().has(p, this)) { reset(p); return; }
            double r = ratio(p);
            boolean on = !p.isDead() && plugin().game().canUseAbility(p);
            mine(p, PotionEffectType.SPEED, on && r <= 0.4, on && r <= 0.2 ? 1 : 0); // 1.3.1: 40% 신속 I, 20% 신속 II
            mine(p, PotionEffectType.STRENGTH, on && r <= 0.2, 0);
        }, 1L, 4L));
    }

    /** 이 능력이 거는 짧은 효과(1단계, 0.5초)를 켜거나, 이 능력이 건 것만 끔 */
    private void mine(Player p, PotionEffectType type, boolean want) { mine(p, type, want, 0); }

    private void mine(Player p, PotionEffectType type, boolean want, int amp) {
        PotionEffect now = p.getPotionEffect(type);
        boolean ours = now != null && now.getAmplifier() <= 1 && now.getDuration() <= 12;
        if (want) { if (now == null || ours) p.addPotionEffect(new PotionEffect(type, 12, amp, true, false, true)); }
        else if (ours) p.removePotionEffect(type);
    }

    @Override
    public void reset(Player p) {
        BukkitTask t = watch.remove(p.getUniqueId());
        if (t != null) t.cancel();
        mine(p, PotionEffectType.SPEED, false);
        mine(p, PotionEffectType.STRENGTH, false);
    }
}
