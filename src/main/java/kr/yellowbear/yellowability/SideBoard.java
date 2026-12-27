package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/**
 * 게임 중 오른쪽 스코어보드 (플레이어마다 자기 것, 1초마다).
 * 줄마다 보이지 않는 이름(§0, §1 …)을 쓰고 글은 팀 접두어로 넣어서, 같은 빈 줄도 따로 두고 순서를 고정함.
 * 오른쪽 숫자는 숨김 (Paper 는 숫자 모양 API, 안 되면 숫자가 보임).
 */
public class SideBoard {
    private final YellowAbility plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private static final String[] KEYS = {"§0", "§1", "§2", "§3", "§4", "§5", "§6", "§7", "§8", "§9", "§a", "§b", "§c", "§d", "§e"};

    public SideBoard(YellowAbility plugin) { this.plugin = plugin; }

    public boolean on() { return plugin.getConfig().getBoolean("스코어보드.사용", true); }

    public String address() { return plugin.getConfig().getString("스코어보드.서버주소", ""); }

    /** 1초마다 */
    public void tick() {
        GameManager g = plugin.game();
        if (!g.running() || !on()) { clear(); return; }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!g.isParticipant(p)) { drop(p); continue; }
            Scoreboard b = boards.computeIfAbsent(p.getUniqueId(), k -> make());
            syncTeams(b);
            fill(b, lines(p));
            if (p.getScoreboard() != b) p.setScoreboard(b);
        }
    }

    private Scoreboard make() {
        Scoreboard b = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = b.registerNewObjective("ya_side", "dummy", "§e§l[YellowAbility]");
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        blankNumbers(o);
        return b;
    }

    /** 오른쪽 숫자 숨기기: Paper 의 numberFormat(blank) 를 찾아서 씀 */
    private static void blankNumbers(Objective o) {
        try {
            Class<?> nf = Class.forName("io.papermc.paper.scoreboard.numbers.NumberFormat");
            Object blank = nf.getMethod("blank").invoke(null);
            o.getClass().getMethod("numberFormat", nf).invoke(o, blank);
        } catch (Throwable ignored) { /* Spigot: 숫자가 보임 */ }
    }

    /** 팀전 색·아군 표시는 기본 스코어보드의 팀에 있으므로 개인 스코어보드에도 똑같이 */
    private void syncTeams(Scoreboard b) {
        for (Team t : Bukkit.getScoreboardManager().getMainScoreboard().getTeams()) {
            if (!t.getName().startsWith("ya_")) continue;
            Team c = b.getTeam(t.getName());
            if (c == null) {
                c = b.registerNewTeam(t.getName());
                c.setColor(t.getColor()); c.setPrefix(t.getPrefix());
                c.setAllowFriendlyFire(t.allowFriendlyFire()); c.setCanSeeFriendlyInvisibles(t.canSeeFriendlyInvisibles());
            }
            if (c.getOption(Team.Option.NAME_TAG_VISIBILITY) != t.getOption(Team.Option.NAME_TAG_VISIBILITY)) c.setOption(Team.Option.NAME_TAG_VISIBILITY, t.getOption(Team.Option.NAME_TAG_VISIBILITY)); // 1.6.0: 이름표 숨김 (장산범·달걀귀신)
            for (String e : t.getEntries()) if (!c.hasEntry(e)) c.addEntry(e);
            for (String e : new ArrayList<>(c.getEntries())) if (!t.hasEntry(e)) c.removeEntry(e);
        }
    }

    private List<String> lines(Player p) {
        GameManager g = plugin.game();
        AbilityManager am = plugin.abilities();
        Ability a = am.of(p);
        if (a == null) { String n = g.lastAbilityName(p.getUniqueId()); if (n != null) a = am.find(org.bukkit.ChatColor.stripColor(n)); }
        String name = a == null ? "§7없음" : "§b" + org.bukkit.ChatColor.stripColor(a.name()) + " §7| " + a.rankText();
        String cd, dur;
        List<String> skill = new ArrayList<>();
        if (a == null) { cd = "없음"; dur = "없음"; }
        else {
            long left = am.cooldownLeft(p);
            cd = a.cooldown <= 0 ? "없음" : left > 0 ? left + "초" : "준비";
            long d = am.durationLeft(p);
            dur = d > 0 ? d + "초" : "없음"; // 1.3.2: 기술마다 지속시간이 다른 능력(얼음 여왕)도 남은 시간 그대로
        }
        Ability sk = a == null ? null : a.activeFor(p);
        if (sk != null && sk.hasGold()) { // 1.3.2: 금괴 기술이 있으면 철괴·금괴 따로
            long gl = am.goldCooldownLeft(p), gd = am.goldDurationLeft(p);
            String gc = gl > 0 ? gl + "초" : "없음", gdur = gd > 0 ? gd + "초" : "없음", ic = cd.equals("준비") ? "없음" : cd; // 1.3.2: 쿨타임이 안 돌면 "없음"
            String l1 = sk.firstLabel(), l2 = sk.secondLabel(); // 1.5.0: 철 골렘·거미는 기술 이름
            skill.addAll(List.of("§c[" + l1 + "]쿨타임: §f" + ic, "§c[" + l2 + "]쿨타임: §f" + gc, "§c[" + l1 + "]지속시간: §f" + dur, "§c[" + l2 + "]지속시간: §f" + gdur));
        } else skill.addAll(List.of("§c쿨타임: §f" + cd, "§c지속시간: §f" + dur));
        List<String> l = new ArrayList<>(List.of("", "§f능력: " + name));
        l.addAll(skill);
        int away = g.awayCount(); // 1.6.6: 끊김 유예 중인 사람도 남은 인원에 들어감
        l.addAll(List.of("",
                "§f킬: " + g.killsOf(p.getUniqueId()), "§f어시스트: " + g.assistsOf(p.getUniqueId()), "", "§a남은 인원수: §e" + g.aliveCount() + "명" + (away > 0 ? " §7(끊김 " + away + ")" : ""))); // 1.0.1
        List<String> tail = new ArrayList<>();
        String addr = address();
        if (addr != null && !addr.isBlank()) { tail.add(""); tail.add("§f" + org.bukkit.ChatColor.translateAlternateColorCodes('&', addr)); }
        org.bukkit.Location at = p.getLocation(); // 1.2.1: 맨 아래 줄에 내 좌표 (관전자도 자기 위치)
        tail.add(""); tail.add("§f좌표: X " + at.getBlockX() + " Y " + at.getBlockY() + " Z " + at.getBlockZ());
        List<String> teams = g.teamSummary(); // 1.6.6: 팀전은 팀마다 색·생존/전체 (예: RED 2/2), 줄이 15줄을 넘지 않게 묶음
        if (!teams.isEmpty()) {
            int room = KEYS.length - l.size() - tail.size();
            if (room <= 0) l.set(l.size() - 1, String.join(" ", teams));
            else {
                int per = Math.max(2, (int) Math.ceil(teams.size() / (double) room));
                for (int i = 0; i < teams.size(); i += per) l.add(String.join(" §7| ", teams.subList(i, Math.min(teams.size(), i + per))));
            }
        }
        l.addAll(tail);
        return l;
    }

    private static String color(Ability a) {
        String lb = a.grade.label;
        return lb.length() >= 2 && lb.charAt(0) == '§' ? lb.substring(0, 2) : "§f";
    }

    private void fill(Scoreboard b, List<String> lines) {
        Objective o = b.getObjective("ya_side");
        for (int i = 0; i < KEYS.length; i++) {
            String key = KEYS[i];
            Team t = b.getTeam("ya_line" + i);
            if (i >= lines.size()) { if (t != null) { b.resetScores(key); t.unregister(); } continue; }
            if (t == null) { t = b.registerNewTeam("ya_line" + i); t.addEntry(key); }
            if (!lines.get(i).equals(t.getPrefix())) t.setPrefix(lines.get(i));
            o.getScore(key).setScore(lines.size() - i);
        }
    }

    private void drop(Player p) {
        Scoreboard b = boards.remove(p.getUniqueId());
        if (b != null && p.getScoreboard() == b) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    /** 게임이 끝나면 모두 원래 스코어보드로 */
    public void clear() {
        if (boards.isEmpty()) return;
        for (UUID id : new ArrayList<>(boards.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Scoreboard b = boards.remove(id);
            if (p != null && p.getScoreboard() == b) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }
}
