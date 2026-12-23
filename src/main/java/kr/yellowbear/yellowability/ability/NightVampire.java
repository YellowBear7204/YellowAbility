package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 뱀파이어 (B, 1.2.0): 낮에 하늘이 보이면 나약함 I, 밤에는 신속 I + 힘 I.
 * id 는 흡혈(vampire)과 겹치지 않게 vampnight.
 */
public class NightVampire extends Ability {
    /** 마크 시간: 0 이상 DAY_END 미만이 낮, 나머지(밤)는 신속·힘 */
    static final long DAY_END = 13000;
    /** 효과 길이(틱)와 다시 보는 간격(틱). 짧게 걸고 계속 갱신해서 조건이 바뀌면 바로 꺼짐 */
    static final int EFFECT_TICKS = 12, CHECK_TICKS = 4;

    public NightVampire() {
        super("vampnight", "뱀파이어", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "낮에 하늘이 보이는 곳에 있으면, 나약함 1을 받지만, 밤이 되면 신속1, 힘1을 받는다. (건물 안에 있으면 나약함1 제거)", SAME);
    }

    private final Map<UUID, BukkitTask> watch = new HashMap<>();

    static boolean night(long time) { return time % 24000 >= DAY_END; }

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
