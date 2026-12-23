package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

/** 낮·밤과 날씨 고정 (/ya time, /ya weather). 게임과 상관없이 보통 월드(경기장 월드 포함) 모두 */
public class WorldRules implements Listener {
    private final YellowAbility plugin;
    public WorldRules(YellowAbility plugin) { this.plugin = plugin; }

    public String time() { return read(plugin, "시간고정"); }
    public String weather() { return read(plugin, "날씨고정"); }

    /** YAML 은 따옴표 없는 off 를 false 로 읽으므로 둘 다 off 로 봄 */
    static String read(YellowAbility plugin, String key) {
        String v = plugin.getConfig().getString(key, "off");
        return v == null || v.equalsIgnoreCase("false") ? "off" : v.toLowerCase(java.util.Locale.ROOT);
    }

    /** changed: 명령어로 막 바꿨으면 off 일 때 원래 흐름으로 되돌림. 서버를 켤 때는 off 면 건드리지 않음 */
    private boolean inGame() { return plugin.game() != null && plugin.game().running(); }

    /** 1.0.1: 게임 시작·끝에 모든 월드의 마크 기본 사망 문구를 끄고 켬 */
    public void deathText(boolean show) { for (World w : Bukkit.getWorlds()) w.setGameRule(GameRule.SHOW_DEATH_MESSAGES, show); }

    public void apply(boolean changed) { for (World w : Bukkit.getWorlds()) apply(w, changed); }

    private void apply(World w, boolean changed) {
        boolean keep = plugin.getConfig().getBoolean("인벤세이브", false); // 켜져 있으면 늘, 꺼져 있으면 명령어로 막 껐을 때만 되돌림
        w.setGameRule(GameRule.KEEP_INVENTORY, keep); // 인벤세이브 설정이 늘 gamerule 을 정함 (꺼짐이면 false)
        w.setGameRule(GameRule.SHOW_DEATH_MESSAGES, !inGame()); // 1.0.1: 게임 중에만 마크 기본 사망 문구를 숨김 (게임 밖에서는 평소처럼)
        if (w.getEnvironment() != World.Environment.NORMAL) return;
        String t = time(), r = weather();
        if (t.equals("day") || t.equals("night")) { w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false); w.setTime(t.equals("day") ? 6000 : 18000); }
        else if (changed) w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
        if (r.equals("clear") || r.equals("rain")) {
            w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            w.setThundering(false);
            w.setStorm(r.equals("rain"));
            if (r.equals("clear")) w.setClearWeatherDuration(0);
        } else if (changed) w.setGameRule(GameRule.DO_WEATHER_CYCLE, true);
    }

    @EventHandler
    public void onLoad(WorldLoadEvent e) { apply(e.getWorld(), false); }
}
