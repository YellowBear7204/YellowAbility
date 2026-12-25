package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 흡혈귀 (S, 1.3.2): 흡혈(vampire)과 뱀파이어(vampnight)를 합침. id 는 vampire, 옛 vampnight 도 알아들음.
 * 근접으로 준 피해의 40% 회복 + 낮에 하늘이 보이면 나약함 I, 밤에는 신속 I·힘 I.
 */
public class Vampire extends Ability {
    /** 효과 길이(틱)와 다시 보는 간격(틱). 짧게 걸고 계속 갱신해서 조건이 바뀌면 바로 꺼짐 */
    static final int EFFECT_TICKS = 12, CHECK_TICKS = 4;
    static final double HEAL = 0.4;

    private final Map<UUID, BukkitTask> watch = new HashMap<>();

    public Vampire() {
        super("vampire", "흡혈귀", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 공격으로 준 피해의 40%만큼 체력 회복. 낮에 하늘이 보이는 곳에 있으면 나약함 I을 받지만, 밤에는 신속 I·힘 I을 받음 (건물 안에 있으면 나약함 I 없음, 밤 = 마크 시간 12300~23850)", SAME);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) { return false; }

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) {
        if (p.isDead() || damage <= 0) return;
        double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + damage * HEAL));
        p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0);
    }

    /** 머리 위로 하늘이 보이는지 (머리보다 높은 블록이 없음) */
    static boolean underSky(Player p) {
        var eye = p.getEyeLocation();
        return p.getWorld().getHighestBlockYAt(eye) < eye.getBlockY();
    }

    @Override
    public void onGain(Player p) {
        reset(p);
        watch.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!p.isOnline() || !plugin().abilities().has(p, this)) { reset(p); return; }
            boolean on = !p.isDead() && plugin().game().canUseAbility(p);
            boolean night = night(p.getWorld().getTime());
            mine(p, PotionEffectType.WEAKNESS, on && !night && underSky(p));
            mine(p, PotionEffectType.SPEED, on && night);
            mine(p, PotionEffectType.STRENGTH, on && night);
        }, 1L, CHECK_TICKS));
    }

    /** 이 능력이 거는 짧은 1단계 효과만 켜고 끔 (다른 데서 받은 효과는 건드리지 않음) */
    private void mine(Player p, PotionEffectType type, boolean want) {
        PotionEffect now = p.getPotionEffect(type);
        boolean ours = now != null && now.getAmplifier() == 0 && now.getDuration() <= EFFECT_TICKS;
        if (want) { if (now == null || ours) p.addPotionEffect(new PotionEffect(type, EFFECT_TICKS, 0, true, false, true)); }
        else if (ours) p.removePotionEffect(type);
    }

    @Override
    public void reset(Player p) {
        BukkitTask t = watch.remove(p.getUniqueId());
        if (t != null) t.cancel();
        mine(p, PotionEffectType.WEAKNESS, false);
        mine(p, PotionEffectType.SPEED, false);
        mine(p, PotionEffectType.STRENGTH, false);
    }
}
