package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 핏빛 달 (GOD, 1.6.0): 철괴 우클릭 = 20초 동안 밤 + 모든 플레이어가 주는 피해 50% 증가 (나도 포함). 나: 준 근접 피해의 30%만큼 회복. 전체 알림.
 * 시간: 월드 시간을 20초 동안 밤(18000)으로 두었다가, 쓰기 전 시간(+흐른 시간)으로 되돌림. 시간 고정 설정·게임 규칙은 건드리지 않음
 */
public class BloodMoon extends Ability {
    static final int SEC = 20;
    static final double MORE = 1.5, DRAIN = 0.3;
    /** 월드 → 끝나는 시각 */
    static final Map<UUID, Long> MOON = new HashMap<>();
    /** 월드 → 쓰기 전 시간 */
    static final Map<UUID, long[]> BEFORE = new HashMap<>();
    private static boolean listening;

    public BloodMoon() {
        super("bloodmoon", "핏빛 달", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 110, SEC,
                "20초 동안 밤이 되고 모든 플레이어가 주는 피해가 50% 늘어남\n- 나도 포함\n- 나: 준 근접 피해의 30%만큼 체력 회복\n- 전체 알림: \"핏빛 달이 떠올랐습니다.\"",
                null);
    }

    static boolean up(World w) { return !MOON.isEmpty() && MOON.getOrDefault(w.getUID(), 0L) > System.currentTimeMillis(); }
    /** 1.6.6: 써 보는 사람 → 끝 시각 (그 사람의 피해만 늘어남) */
    private static final Map<UUID, Long> TRIAL = new HashMap<>();
    private static boolean trialUp(Player p) { return p != null && TRIAL.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Moon(), plugin());
        Fx.onClear(() -> { for (UUID w : new java.util.ArrayList<>(BEFORE.keySet())) restore(Bukkit.getWorld(w)); });
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        World w = p.getWorld();
        if (trialOf(p)) { // 1.6.6: 써 보는 중에는 월드 시간·다른 사람의 피해는 그대로, 나에게만 밤이 보임
            TRIAL.put(p.getUniqueId(), System.currentTimeMillis() + SEC * 1000L);
            activate(p, SEC);
            Msg.send(p, "§4핏빛 달이 떠올랐습니다. §7(써 보는 중: 나에게만)");
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 0.5f);
            p.setPlayerTime(18000, false);
            Bukkit.getScheduler().runTaskLater(plugin(), () -> { TRIAL.remove(p.getUniqueId()); if (p.isOnline()) p.resetPlayerTime(); }, SEC * 20L);
            return true;
        }
        if (!BEFORE.containsKey(w.getUID())) BEFORE.put(w.getUID(), new long[]{w.getTime(), System.currentTimeMillis()});
        MOON.put(w.getUID(), System.currentTimeMillis() + SEC * 1000L);
        activate(p, SEC);
        Msg.all("§4핏빛 달이 떠올랐습니다.");
        for (Player q : w.getPlayers()) q.playSound(q.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 0.5f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (!up(w)) restore(w); }, SEC * 20 + 10L); // 내가 먼저 죽어도 시간을 되돌림
        repeat(p, 20, SEC + 1, i -> {
            if (i >= SEC || !up(w)) { if (!up(w)) restore(w); return false; }
            w.setTime(18000);
            return true;
        });
        return true;
    }

    /** 쓰기 전 시간으로 (낮·밤이 흐르는 월드면 흐른 만큼 더함) */
    static void restore(World w) {
        if (w == null) return;
        MOON.remove(w.getUID());
        long[] b = BEFORE.remove(w.getUID());
        if (b == null) return;
        boolean flows = !Boolean.FALSE.equals(w.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE));
        w.setTime(flows ? b[0] + (System.currentTimeMillis() - b[1]) / 50 : b[0]);
    }

    @Override
    public void reset(Player p) { deactivate(p); }

    final class Moon implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            Player by = GameListener.attacker(e.getDamager());
            if (by == null) by = e.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player s ? s : null;
            boolean mine = trialUp(by);
            if (!mine && (MOON.isEmpty() || !up(e.getEntity().getWorld()))) return;
            if (by == null || by == e.getEntity()) return;
            e.setDamage(e.getDamage() * MORE);
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onDrain(EntityDamageByEntityEvent e) {
            if ((MOON.isEmpty() && TRIAL.isEmpty()) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e.getDamager() instanceof Player p)) return;
            if (!active(p) || !plugin().abilities().has(p, BloodMoon.this)) return;
            heal(p, e.getFinalDamage() * DRAIN);
            p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation().add(0, 1, 0), 3, 0.2, 0.3, 0.2, 0);
        }
    }
}
