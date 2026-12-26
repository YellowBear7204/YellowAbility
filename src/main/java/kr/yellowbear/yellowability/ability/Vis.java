package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.*;
import java.util.function.BiPredicate;

/**
 * 1.6.1: 능력이 플레이어를 숨기고 보이는 것을 한곳에서 셈.
 * - 숨긴 이유(능력)마다 따로 세어, 이유가 모두 끝났을 때만 다시 보임 (한 능력이 끝나도 다른 능력의 숨김은 그대로)
 * - 관전자에게는 언제나 모두 보임 (평행세계의 유령 관전처럼 따로 정한 경우만 예외)
 * - 중간에 들어온 사람에게도 숨김이 그대로 걸림
 */
public final class Vis implements Listener {
    private Vis() {}

    /** 보는 사람 → 숨은 사람 → 이유들 */
    private static final Map<UUID, Map<UUID, Set<String>>> PAIR = new HashMap<>();
    /** 숨은 사람 → 이유 → 누구에게서 숨나 (새로 들어온 사람에게도 적용) */
    private static final Map<UUID, Map<String, BiPredicate<Player, Player>>> ALL = new HashMap<>();
    private static boolean listening;

    private static YellowAbility pl() { return YellowAbility.get(); }

    private static void listen() {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Vis(), pl());
        Fx.onClear(Vis::clear);
    }

    /** 관전자는 숨김을 보지 않음. 평행세계의 유령 관전(Ghost.phasing)은 숨김을 따름 */
    private static boolean seesAll(Player viewer) { return viewer.getGameMode() == GameMode.SPECTATOR && !Ghost.phasing(viewer); }

    /** viewer 에게서 target 을 숨김 (이유 why) */
    public static void hideFrom(Player viewer, Player target, String why) {
        if (viewer == target) return;
        listen();
        PAIR.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>()).computeIfAbsent(target.getUniqueId(), k -> new HashSet<>()).add(why);
        if (!seesAll(viewer)) viewer.hidePlayer(pl(), target);
    }

    /** viewer 에게서 target 을 숨긴 이유 why 를 지움. 이유가 남지 않으면 다시 보임 */
    public static void showTo(Player viewer, Player target, String why) {
        Map<UUID, Set<String>> m = PAIR.get(viewer.getUniqueId());
        Set<String> s = m == null ? null : m.get(target.getUniqueId());
        if (s != null) { s.remove(why); if (s.isEmpty()) m.remove(target.getUniqueId()); if (m.isEmpty()) PAIR.remove(viewer.getUniqueId()); }
        if (s == null || s.isEmpty()) viewer.showPlayer(pl(), target);
    }

    /** who 에 맞는 모든 사람(지금 있는 사람과 나중에 들어오는 사람)에게서 target 을 숨김 */
    public static void hideAll(Player target, String why, BiPredicate<Player, Player> who) {
        listen();
        ALL.computeIfAbsent(target.getUniqueId(), k -> new HashMap<>()).put(why, who);
        for (Player v : Bukkit.getOnlinePlayers()) if (v != target && who.test(v, target)) hideFrom(v, target, why);
    }

    /** 모든 사람에게서 숨김 */
    public static void hideAll(Player target, String why) { hideAll(target, why, (v, t) -> true); }

    /** hideAll(target, why) 를 끝냄 */
    public static void showAll(Player target, String why) {
        Map<String, BiPredicate<Player, Player>> m = ALL.get(target.getUniqueId());
        if (m != null) { m.remove(why); if (m.isEmpty()) ALL.remove(target.getUniqueId()); }
        for (Player v : Bukkit.getOnlinePlayers()) if (v != target) showTo(v, target, why);
    }

    /** target 이 이 이유로 숨어 있는지 (누구에게든) */
    public static boolean hidden(Player target, String why) {
        Map<String, BiPredicate<Player, Player>> m = ALL.get(target.getUniqueId());
        return m != null && m.containsKey(why);
    }

    /** 경기 끝: 모두 보이게 하고 비움 */
    public static void clear() {
        for (Map.Entry<UUID, Map<UUID, Set<String>>> en : PAIR.entrySet()) {
            Player v = Bukkit.getPlayer(en.getKey());
            if (v == null) continue;
            for (UUID t : en.getValue().keySet()) { Player q = Bukkit.getPlayer(t); if (q != null) v.showPlayer(pl(), q); }
        }
        PAIR.clear(); ALL.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        Player v = e.getPlayer();
        for (Map.Entry<UUID, Map<String, BiPredicate<Player, Player>>> en : new ArrayList<>(ALL.entrySet())) {
            Player t = Bukkit.getPlayer(en.getKey());
            if (t == null || t == v) continue;
            for (Map.Entry<String, BiPredicate<Player, Player>> w : new ArrayList<>(en.getValue().entrySet())) if (w.getValue().test(v, t)) hideFrom(v, t, w.getKey());
        }
        // 숨은 사람이 다시 들어오면 그 사람을 숨긴 것도 다시 걸기
        Map<String, BiPredicate<Player, Player>> mine = ALL.get(v.getUniqueId());
        if (mine != null) for (Map.Entry<String, BiPredicate<Player, Player>> w : new ArrayList<>(mine.entrySet()))
            for (Player o : Bukkit.getOnlinePlayers()) if (o != v && w.getValue().test(o, v)) hideFrom(o, v, w.getKey());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) { PAIR.remove(e.getPlayer().getUniqueId()); }

    /** 관전자가 되면 모두 보이고, 관전자에서 돌아오면 숨김을 다시 걸음 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMode(PlayerGameModeChangeEvent e) {
        Player v = e.getPlayer();
        Bukkit.getScheduler().runTask(pl(), () -> {
            if (!v.isOnline()) return;
            Map<UUID, Set<String>> m = PAIR.get(v.getUniqueId());
            if (m == null) return;
            boolean all = seesAll(v);
            for (UUID t : m.keySet()) { Player q = Bukkit.getPlayer(t); if (q == null) continue; if (all) v.showPlayer(pl(), q); else v.hidePlayer(pl(), q); }
        });
    }
}
