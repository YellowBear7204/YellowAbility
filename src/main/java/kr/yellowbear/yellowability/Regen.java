package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRegainHealthEvent;

/**
 * 1.4.1 자연 회복: 켜져 있으면 모든 플레이어가 정해진 간격(기본 2.5초)마다 체력(기본 1 = 하트 반 칸)을 회복.
 * 게임 중·밖, 전투 중에도 적용. 죽은 사람·관전자·크리에이티브는 빼고 최대 체력까지만.
 * 켜져 있는 동안 마크 기본 자연 회복(배고픔으로 차는 것)은 막음. 능력·포션·황금 사과 회복은 그대로.
 */
public class Regen implements Listener {
    public static final int MIN_AMOUNT = 1, MAX_AMOUNT = 20;
    public static final double MIN_TIME = 0.5, MAX_TIME = 60, DEF_TIME = 2.5;
    private final YellowAbility plugin;
    private int count;

    public Regen(YellowAbility plugin) { this.plugin = plugin; }

    public boolean on() { return plugin.getConfig().getBoolean("자연회복.사용", true); }
    public int amount() { return Math.max(MIN_AMOUNT, Math.min(MAX_AMOUNT, plugin.getConfig().getInt("자연회복.회복량", 1))); }
    /** 간격(초, 0.5초 단위, 기본 2.5) */
    public double time() { double v = Math.round(plugin.getConfig().getDouble("자연회복.간격", DEF_TIME) * 2) / 2.0; return Math.max(MIN_TIME, Math.min(MAX_TIME, v)); }

    /** 0.5초(10틱)마다 */
    public void half() {
        if (!on()) { count = 0; return; }
        if (++count < Math.round(time() * 2)) return;
        count = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) continue;
            var a = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            double max = a == null ? 20 : a.getValue(), h = p.getHealth();
            if (h <= 0 || h >= max || kr.yellowbear.yellowability.ability.Fx.blockRegen(p)) continue; // 1.6.0: 놀부·하데스
            p.setHealth(Math.min(max, h + amount()));
        }
    }

    /** 바꾼 뒤 간격을 처음부터 셈 */
    public void restart() { count = 0; }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (on() && e.getEntity() instanceof Player && e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED) e.setCancelled(true);
    }
}
