package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.*;

/** 능력 주인에게만: 쿨타임·지속시간이 카운트초(기본 3초) 이내로 남으면 1초마다 알림. 한 사람에게 쿨타임 하나, 지속시간 하나만 셈 */
public class Countdown {
    private final YellowAbility plugin;
    private final Map<UUID, Count> counts = new HashMap<>();
    private final Map<UUID, Count> gold = new HashMap<>(); // 1.3.2: 금괴 기술 (쿨타임·지속시간 따로)
    public Countdown(YellowAbility plugin) { this.plugin = plugin; }

    /** 쿨타임이 이 초 이하인 능력은 쿨타임 채팅을 보내지 않음 */
    public static final int QUIET_COOL = 3;

    private static final class Count {
        final Ability ability; final long used, end; long ready; final boolean flagged; final int coolSec; final String tag;
        int cool = -1, last = -1; boolean coolDone, endDone;
        Count(Ability a, long used, boolean flagged, int coolSec, int durSec, String tag) {
            ability = a; this.used = used; this.flagged = flagged; this.coolSec = coolSec; this.tag = tag;
            ready = used + coolSec * 1000L; end = used + durSec * 1000L; endDone = durSec <= 0;
        }
    }

    /** 기술을 쓴 순간부터 셈 (앞의 것은 이걸로 바뀜) */
    public void start(Player p, Ability a, long used) { counts.put(p.getUniqueId(), new Count(a, used, a.flagged(p), a.cooldown, a.duration(), a.hasGold() ? "[" + a.firstLabel() + "] " : "")); }
    /** 1.3.2: 금괴 기술을 쓴 순간부터 셈 */
    public void startGold(Player p, Ability a, long used) { gold.put(p.getUniqueId(), new Count(a, used, false, a.goldCooldown(), a.goldDuration(), "[" + a.secondLabel() + "] ")); }
    public void stop(UUID u) { counts.remove(u); gold.remove(u); }
    /** 1.2.0: 쿨타임이 줄었을 때 알림 시각도 맞춤 */
    public void moveReady(UUID u, long ready) { Count c = counts.get(u); if (c != null) { c.ready = ready; c.cool = -1; } }
    /** 1.6.5: 금괴 기술 쪽도 (써 보기에서 금괴 쿨타임을 바로 끝낼 때) */
    public void moveGoldReady(UUID u, long ready) { Count c = gold.get(u); if (c != null) { c.ready = ready; c.cool = -1; } }
    public void clear() { counts.clear(); gold.clear(); }

    /** 2틱마다 */
    public void tick() { tick(counts); tick(gold); }

    private void tick(Map<UUID, Count> counts) {
        if (counts.isEmpty()) return;
        boolean on = plugin.getConfig().getBoolean("카운트표시", true);
        int from = plugin.getConfig().getInt("카운트초", 3);
        boolean bar = "액션바".equals(plugin.getConfig().getString("카운트위치", "채팅"));
        for (Map.Entry<UUID, Count> en : new ArrayList<>(counts.entrySet())) {
            Player p = Bukkit.getPlayer(en.getKey());
            Count c = en.getValue();
            long now = System.currentTimeMillis();
            if (bar && now - c.used < 700) continue; // '사용!' 표시를 먼저 보여 줌
            List<String> say = new ArrayList<>();
            boolean tick = false;
            if (!c.endDone) {
                int left = c.flagged && (p == null || !c.ability.flagged(p)) ? 0 : (int) Math.ceil((c.end - now) / 1000.0); // 일찍 끝난 기술은 바로 끝
                if (left <= 0) { c.endDone = true; say.add("§b" + c.tag + "지속 끝"); }
                else if (left <= from && left != c.last) { c.last = left; tick = true; say.add("§b" + c.tag + "지속 " + left + "초 남음"); }
            }
            boolean quiet = c.coolSec <= QUIET_COOL; // 1.2.1·1.3.2: 쿨타임 3초 이하 능력은 채팅은 그대로, "쿨타임 N초 전"·"다시 사용 가능" 소리는 안 냄
            if (!c.coolDone) {
                int left = (int) Math.ceil((c.ready - now) / 1000.0);
                if (left <= 0) {
                    c.coolDone = true;
                    if (p != null) {
                        String m = "§a" + c.ability.name() + (c.tag.isEmpty() ? "" : " " + c.tag.trim()) + " 다시 사용 가능";
                        if (on && !bar) p.sendMessage(m);
                        Msg.bar(p, m);
                        if (!quiet) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.6f); // 1.2.1: 쿨타임 3초 이하(검사·심판자)는 다시 사용 가능 소리 없음
                        if (bar) say.clear();
                    }
                } else if (left <= from && left != c.cool) { c.cool = left; { if (!quiet) tick = true; say.add("§e" + c.tag + "쿨타임 " + left + "초 전"); } } // 1.3.2: 쿨타임 3초 이하 능력은 "쿨타임 N초 전" 소리도 없음
            }
            if (on && p != null && !say.isEmpty()) {
                if (bar) Msg.bar(p, String.join(" §7/ ", say)); else say.forEach(p::sendMessage);
                if (tick) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.4f, 1.2f);
            }
            if (c.coolDone && c.endDone) counts.remove(en.getKey(), c);
        }
    }
}
