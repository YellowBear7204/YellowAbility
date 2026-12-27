package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import kr.yellowbear.yellowability.ability.Attrs;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/** 게임 진행: 대기 → 추첨 → 준비(무적) → 전투 → (최종 구역) → 종료 → 복원 */
public class GameManager {
    public enum State { IDLE, LOADING, DRAW, PREP, BATTLE, ENDING }

    private static final ChatColor[] TEAM_COLORS = {ChatColor.RED, ChatColor.BLUE, ChatColor.GREEN, ChatColor.YELLOW,
            ChatColor.LIGHT_PURPLE, ChatColor.AQUA, ChatColor.GOLD, ChatColor.DARK_GREEN, ChatColor.DARK_AQUA,
            ChatColor.DARK_PURPLE, ChatColor.GRAY, ChatColor.WHITE};
    private static final String[] TEAM_NAMES = {"RED", "BLUE", "GREEN", "YELLOW", "PINK", "AQUA", "ORANGE", "DARK GREEN", "CYAN",
            "PURPLE", "GRAY", "WHITE"};

    private final YellowAbility plugin;
    private final Random rnd = new Random();
    private State state = State.IDLE;
    private World world;
    private boolean teamMode, practice;
    private long startMillis;
    private int initialCount;
    private boolean locked; // 모두 확정해 시작 카운트로 넘어감
    private int matchNo; // 경기 번호. 취소한 경기의 경기장 탐색이 늦게 끝나도 다음 경기에 끼어들지 않게

    private final LinkedHashSet<UUID> participants = new LinkedHashSet<>();
    private final Set<UUID> alive = new HashSet<>();
    private final Set<UUID> excluded = new HashSet<>();
    private final Set<UUID> confirmed = new HashSet<>();
    private final Map<UUID, Integer> rerolls = new HashMap<>();
    private final Map<UUID, Integer> team = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Map<UUID, Integer> deaths = new HashMap<>(); // 1.6.6: 탈락을 끈 판에서 죽은 횟수
    private final Map<UUID, Integer> assists = new HashMap<>();

    public int killsOf(UUID id) { return kills.getOrDefault(id, 0); }
    public int assistsOf(UUID id) { return assists.getOrDefault(id, 0); }
    public void addAssist(UUID id) { if (participants.contains(id)) assists.merge(id, 1, Integer::sum); }
    public String lastAbilityName(UUID id) { return lastAbility.get(id); }
    public boolean sameTeam(UUID a, UUID b) { return teamMode && team.get(a) != null && team.get(a).equals(team.get(b)); }
    private final Map<UUID, String> names = new LinkedHashMap<>();
    private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();
    private final Map<UUID, Long> diedAt = new HashMap<>(); // 1.6.4: 탈락한 때 (순위·생존 시간)
    private final Map<UUID, GameMode> specModes = new HashMap<>(); // 1.6.4: 게임 중에 들어와 관전한 사람의 원래 게임 모드
    private final Set<UUID> extraSpectators = new HashSet<>();
    private final List<BukkitTask> tasks = new ArrayList<>();

    public GameManager(YellowAbility plugin) { this.plugin = plugin; }

    public State state() { return state; }
    public boolean running() { return state != State.IDLE; }
    public World world() { return world; }
    public boolean isParticipant(Player p) { return participants.contains(p.getUniqueId()); }
    /** 준비·전투 단계에서 살아 있는 참가자인지 */
    /** 1.6.3: 추첨이 끝나기 전(아직 원래 인벤토리)인 참가자 */
    public boolean beforeKit(Player p) { return (state == State.LOADING || state == State.DRAW) && isParticipant(p); }
    public boolean fighting(Player p) { return (state == State.PREP || state == State.BATTLE) && isAlive(p); }
    /** 설정대로 Minecraft 1.8 처럼 공격 딜레이를 없애거나 원래대로. 경기와 상관없이 모두에게 */
    public void attackDelay(Player p) {
        Attrs.remove(p, Attribute.GENERIC_ATTACK_SPEED, "old_combat");
        if (plugin.getConfig().getBoolean("옛날전투", true))
            Attrs.add(p, Attribute.GENERIC_ATTACK_SPEED, "old_combat", 1024, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER);
    }
    /** 진행 중인 게임에도 바로 적용 */
    public void attackDelay() { for (Player p : Bukkit.getOnlinePlayers()) attackDelay(p); }
    /** 추첨 중인지 (능력이 아직 비밀) */
    public boolean drawing() { return state == State.DRAW; }
    public boolean isAlive(Player p) { return alive.contains(p.getUniqueId()); }
    public int aliveCount() { return alive.size(); }

    /** 살아 있는 참가자 (관전자 이동 GUI) */
    public List<Player> alivePlayers() { List<Player> l = new ArrayList<>(); for (UUID id : participants) { Player q = Bukkit.getPlayer(id); if (q != null && alive.contains(id) && !q.isDead()) l.add(q); } return l; }
    public boolean teamMode() { return teamMode; }

    // ===================== 규칙 판정 =====================

    public boolean canUseAbility(Player p) {
        if (!running()) return true;                // 게임 밖: /ya give 로 받은 능력 시험용
        return state == State.BATTLE && isAlive(p);
    }

    /** 경기장이 정해져 몹을 없앤 뒤부터 경기가 끝날 때까지 */
    public boolean mobsCleared() { return state != State.IDLE && state != State.LOADING; }

    /** 배고픔을 고정하는 값 (0이면 고정 안 함). 경기 밖에서도 모두에게 적용 */
    public int fixedFood() {
        if (!plugin.getConfig().getBoolean("배고픔고정사용", true)) return 0;
        return Math.max(0, Math.min(20, plugin.getConfig().getInt("배고픔고정", 19)));
    }
    /** 접속·부활·경기 끝처럼 배고픔이 바로 바뀌는 때까지 맞춤. 1초마다 */
    public void keepFood() {
        int f = fixedFood();
        if (f > 0) for (Player p : Bukkit.getOnlinePlayers()) if (!p.isDead() && p.getFoodLevel() != f && !kr.yellowbear.yellowability.ability.Fx.starving(p)) p.setFoodLevel(f); // 1.6.0: 탄탈로스·판도라 허기 중에는 빼고, 끝나면 다시 맞춤
    }

    /** 패시브(상시 효과 등)가 켜지는 단계. 기술과 달리 준비 시간부터. 추첨 중에는 능력이 드러나지 않게 꺼 둠 */
    public boolean passiveOn(Player p) {
        return canUseAbility(p) || (state == State.PREP && isAlive(p));
    }

    public boolean allies(Player a, Player b) {
        if (!teamMode || a == b) return false;
        Integer ta = team.get(a.getUniqueId()), tb = team.get(b.getUniqueId());
        return ta != null && ta.equals(tb);
    }

    /** 능력·공격으로 대상에게 피해를 줄 수 있는지 */
    public boolean canHarm(Player attacker, Entity target) {
        TryMode tm = plugin.tryMode();
        boolean trying = tm != null && tm.trying(attacker);
        // 1.6.6: 써 보는 사람과 다른 플레이어는 서로 기술·공격이 닿지 않음
        if (target instanceof Player t && t != attacker && tm != null && (trying || tm.trying(t))) return false;
        if (!(target instanceof Player)) { // 1.6.6: 내 소환물·길들인 동물(팀전은 같은 팀 것까지)은 적이 아님
            UUID o = kr.yellowbear.yellowability.ability.Ability.summonOwner(target);
            if (o != null) {
                if (o.equals(attacker.getUniqueId())) return false;
                if (trying) return false; // 써 보는 사람은 남의 소환물·동물도 건드리지 않음
                if (running() && sameTeam(o, attacker.getUniqueId())) return false;
                Player op = Bukkit.getPlayer(o);
                if (op != null && tm != null && tm.trying(op)) return false;
            }
        }
        if (!running()) return true;
        if (target instanceof Player t) {
            if (!isParticipant(t)) return false;
            if (state != State.BATTLE || !isAlive(t) || !isAlive(attacker)) return false;
            if (invincible(t)) return false; // 1.3.1: 최종 장소 이동 뒤 무적 중엔 피해 없는 기술도 안 걸림
            return !allies(attacker, t);
        }
        return true;
    }

    /** 경기 참가자가 피해를 받지 않는 단계(추첨·준비·종료) */
    public boolean invincible(Player p) {
        if (state == State.BATTLE) { Long u = finalSafe.get(p.getUniqueId()); if (u != null && u > System.currentTimeMillis()) return true; } // 1.2.1: 최종 장소 이동 뒤 3초
        return isParticipant(p) && (state == State.LOADING || state == State.DRAW || state == State.PREP || state == State.ENDING);
    }

    /** 1.2.1: 최종 장소로 옮긴 사람의 무적 끝 시각 */
    private final Map<UUID, Long> finalSafe = new HashMap<>();
    /** 1.2.1: 최종 장소 이동 10초 기다리는 중 */
    private boolean finalPending;
    public static final int FINAL_WAIT = 10, FINAL_SAFE = 3;

    // ===================== 시작 =====================

    public void start(CommandSender sender, Boolean teamOpt) {
        if (restoring()) { Msg.send(sender, "§c지난 게임의 맵과 플레이어를 되돌리는 중이에요. 끝나면 시작할 수 있어요."); return; } // 1.6.5
        if (running()) { Msg.send(sender, "§c이미 게임이 진행 중이에요. /ya stop 으로 끝낼 수 있어요."); return; }
        List<Player> players = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (!excluded.contains(p.getUniqueId())) players.add(p);
        if (players.isEmpty()) { Msg.send(sender, "§c참가할 플레이어가 없어요."); return; }
        boolean tm = teamOpt != null ? teamOpt : plugin.getConfig().getBoolean("팀전.기본사용");
        int minTeam = plugin.getConfig().getInt("팀전.최소참가인원", 3);
        if (tm && players.size() < minTeam) {
            Msg.send(sender, "§c팀전은 최소 " + minTeam + "명부터 가능해요. (지금 " + players.size() + "명)");
            return;
        }
        if (plugin.abilities().enabled().isEmpty()) { Msg.send(sender, "§c켜진 능력이 없어요."); return; }

        // 1.6.6: 경기장을 정해 두었으면 그 월드에서 (명령 친 사람이 다른 월드에 있어도, 콘솔에서도). 네더·엔드에서는 시작하지 않음
        World aw = plugin.arena().arenaWorld();
        World w0 = aw != null ? aw : sender instanceof Player sp ? sp.getWorld() : Bukkit.getWorlds().get(0);
        if (w0.getEnvironment() != World.Environment.NORMAL) {
            Msg.send(sender, "§c네더·엔드에서는 게임을 시작할 수 없어요. " + (aw != null ? "경기장(" + w0.getName() + ")을 오버월드에 다시 정해 주세요." : "오버월드에서 /ya start 해 주세요."));
            return;
        }
        world = w0;
        if (aw != null && sender instanceof Player sp && sp.getWorld() != aw) Msg.send(sender, "§7정해 둔 경기장이 있는 월드(" + aw.getName() + ")에서 열어요.");
        teamMode = tm;
        practice = players.size() == 1;
        participants.clear(); alive.clear(); confirmed.clear(); rerolls.clear(); team.clear();
        kills.clear(); assists.clear(); names.clear(); snapshots.clear(); extraSpectators.clear(); deaths.clear(); spawnedDuring.clear();
        winHold.clear(); lastAbility.clear(); cleaning = false; winQueued = false; // 1.6.3: 앞 판 기록이 남지 않게
        GameListener.clearHits(); // 1.3.1
        plugin.tryMode().stopAll(); // 1.6.4: 능력을 써 보던 사람은 원래 인벤토리로 되돌린 뒤에 경기 전 상태를 적음
        diedAt.clear();
        for (Player p : players) {
            participants.add(p.getUniqueId()); alive.add(p.getUniqueId()); names.put(p.getUniqueId(), p.getName());
            snapshots.put(p.getUniqueId(), new PlayerSnapshot(p));
            snapshots.get(p.getUniqueId()).keep(plugin.guard(), p.getUniqueId());
        }
        plugin.guard().save();
        initialCount = players.size(); finalSkipSaid = false; finalPending = false; finalSafe.clear();
        int npcGone = plugin.npc() == null ? 0 : plugin.npc().removeAll(); // 1.4.0: 시험용 NPC 는 게임에서 빠짐
        if (npcGone > 0) Msg.all("§7시험용 NPC " + npcGone + "개를 지웠어요.");
        state = State.LOADING;
        plugin.rules().deathText(false); // 1.0.1: 게임 중에는 플러그인 처치 문구만
        plugin.restore().start();
        locked = false;
        Msg.all("§a잠시 후 게임을 시작합니다." + (practice ? " §7(혼자 연습 모드: 기록 안 남음)" : ""));
        int no1 = ++matchNo;
        // 1.2.1 시작 안내 순서 (3초 간격은 모두 2초로): 잠시 후 → 1초 → 참가자 명단 → 2초 → 경기장 → 2초 → 플러그인 정보 → 2초 → 총·활성화된 능력 개수 → 2초 → (팀전: 팀 배정 → 2초) → 능력 초기화 및 추첨 중... → 2초 → 추첨
        String[] arenaLine = {null}; boolean[] arenaDue = {false};
        Runnable after = () -> later(40, () -> {
            if (state != State.LOADING || no1 != matchNo) return;
            Bukkit.broadcastMessage("§6§lYellowAbility"); // 1.2.0: "플러그인: " 머리 없앰
            Bukkit.broadcastMessage("§f플러그인 버전: §e" + plugin.getDescription().getVersion());
            Bukkit.broadcastMessage("§f제작자: §eYellowGomMa");
            Runnable drawing = () -> {
                if (state != State.LOADING || no1 != matchNo) return;
                Msg.all("§e능력 초기화 및 추첨 중...");
                later(40, () -> { if (state == State.LOADING && no1 == matchNo) beginDraw(); });
            };
            later(40, () -> { // 1.2.1: 제작자 2초 뒤 능력 개수 (활성화 = 금지 뺀 수)
                if (state != State.LOADING || no1 != matchNo) return;
                Bukkit.broadcastMessage("§f총 능력 개수: §e" + plugin.abilities().all().size() + "개");
                Bukkit.broadcastMessage("§f활성화된 능력 개수: §e" + plugin.abilities().enabled().size() + "개");
                later(40, () -> {
                    if (state != State.LOADING || no1 != matchNo) return;
                    if (!teamMode) { drawing.run(); return; }
                    makeTeams(players.stream().filter(p -> alive.contains(p.getUniqueId())).toList());
                    later(40, drawing);
                });
            });
        });
        Runnable showArena = () -> { // 경기장 탐색이 늦으면 준비된 뒤에 이어감
            if (state != State.LOADING || no1 != matchNo || arenaLine[0] == null || !arenaDue[0]) return;
            arenaDue[0] = false;
            Msg.all("§f경기장: §e" + arenaLine[0]);
            after.run();
        };
        later(20, () -> {
            if (state != State.LOADING || no1 != matchNo) return;
            Bukkit.broadcastMessage("§6━━━━━ §e참가자 §6━━━━━");
            int no = 1;
            for (Player p : players) Bukkit.broadcastMessage("§e" + no++ + ". §f" + p.getName());
            Bukkit.broadcastMessage("§a총 인원수 " + players.size() + "명");
            List<String> obs = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) if (excluded.contains(p.getUniqueId())) obs.add(p.getName());
            if (!obs.isEmpty()) Bukkit.broadcastMessage("§7불참: " + String.join(", ", obs));
            Bukkit.broadcastMessage("§6━━━━━━━━━━━━━━━━");
            later(40, () -> { arenaDue[0] = true; showArena.run(); });
        });
        plugin.arena().prepare(world, desc -> {
            if (state != State.LOADING || no1 != matchNo) return;
            plugin.getLogger().info("경기장: " + desc);
            String name = plugin.arena().current();
            arenaLine[0] = !desc.startsWith("직접") ? "자동" : name != null ? name : "직접 지정";
            showArena.run();
        });
    }

    private void later(int ticks, Runnable r) { tasks.add(Bukkit.getScheduler().runTaskLater(plugin, r, ticks)); }

    public static int maxTeams() { return TEAM_COLORS.length; }

    // ===================== 1.0.1 팀 지정 =====================
    private static final String PRESET = "팀전.지정"; // config: 팀전.지정.<uuid>: 팀 이름
    private String[] gameTeamNames = TEAM_NAMES.clone();
    public static List<String> defaultTeamNames() { return Arrays.asList(TEAM_NAMES); }
    public String teamName(int i) { return gameTeamNames[i]; }
    public static ChatColor teamColor(int i) { return TEAM_COLORS[i]; }

    /** 지정한 팀 (uuid → 이름) */
    public Map<UUID, String> presets() {
        Map<UUID, String> m = new LinkedHashMap<>();
        var sec = plugin.getConfig().getConfigurationSection(PRESET);
        if (sec != null) for (String k : sec.getKeys(false)) { try { m.put(UUID.fromString(k), sec.getString(k)); } catch (IllegalArgumentException ignored) {} }
        return m;
    }

    /** 기본 이름(RED·blue…)이면 그 표기로, 아니면 색 코드·점을 뺀 이름 */
    private static String cleanTeam(String raw) {
        String n = ChatColor.stripColor(raw).replace(".", "").trim();
        for (String d : TEAM_NAMES) if (d.equalsIgnoreCase(n) || d.replace(" ", "").equalsIgnoreCase(n.replace(" ", ""))) return d;
        return n;
    }

    public void presetTeam(org.bukkit.command.CommandSender by, org.bukkit.OfflinePlayer t, String raw) {
        String name = cleanTeam(raw);
        if (name.isEmpty() || name.length() > 16) { Msg.send(by, "§c팀 이름은 1~16글자로 넣어 주세요."); return; }
        Map<UUID, String> m = presets();
        int per = Math.max(1, plugin.getConfig().getInt("팀전.팀당최대인원", 2));
        long in = m.entrySet().stream().filter(e -> !e.getKey().equals(t.getUniqueId()) && e.getValue().equalsIgnoreCase(name)).count();
        if (in >= per) { Msg.send(by, "§c" + name + "팀은 최대 인원입니다."); return; }
        Set<String> teams = new HashSet<>(); m.forEach((k, v) -> { if (!k.equals(t.getUniqueId())) teams.add(v.toLowerCase()); });
        if (!teams.contains(name.toLowerCase()) && teams.size() >= TEAM_COLORS.length) { Msg.send(by, "§c팀은 " + TEAM_COLORS.length + "개까지 정할 수 있어요."); return; }
        plugin.getConfig().set(PRESET + "." + t.getUniqueId(), name); plugin.saveConfig();
        Msg.send(by, "§a" + t.getName() + "님을 §e" + name + "§a팀으로 정했어요. §7(팀전에서 적용, 지정 안 한 사람은 무작위" + (running() ? ", 지금 게임은 그대로" : "") + ")");
    }

    public void unpresetTeam(org.bukkit.command.CommandSender by, org.bukkit.OfflinePlayer t) {
        if (!presets().containsKey(t.getUniqueId())) { Msg.send(by, "§7" + t.getName() + "님은 지정한 팀이 없어요."); return; }
        plugin.getConfig().set(PRESET + "." + t.getUniqueId(), null); plugin.saveConfig();
        Msg.send(by, "§a" + t.getName() + "님의 팀 지정을 지웠어요. §7(무작위)");
    }

    public void clearPresetTeams(org.bukkit.command.CommandSender by) {
        int n = presets().size();
        plugin.getConfig().set(PRESET, null); plugin.saveConfig();
        Msg.send(by, "§a팀 지정 " + n + "개를 모두 지웠어요. §7(모두 무작위)");
    }

    public void listPresetTeams(org.bukkit.command.CommandSender by) {
        Map<UUID, String> m = presets();
        if (m.isEmpty()) { Msg.send(by, "§7지정한 팀이 없어요. §f/ya team set <닉> <팀>"); return; }
        Map<String, List<String>> byTeam = new LinkedHashMap<>();
        m.forEach((k, v) -> { String n = Bukkit.getOfflinePlayer(k).getName(); byTeam.computeIfAbsent(v, x -> new ArrayList<>()).add(n == null ? k.toString().substring(0, 8) : n); });
        Msg.send(by, "§6팀 지정 §7(" + m.size() + "명, 팀당 최대 " + plugin.getConfig().getInt("팀전.팀당최대인원", 2) + "명)");
        byTeam.forEach((t, l) -> by.sendMessage("§e" + t + "팀§f: " + String.join(", ", l)));
    }

    /**
     * 팀 수. fixed > 0 이면 그 수(인원·색 수까지), 0 이면 자동: 올림(인원 ÷ 팀당 최대), 고르게 나눴을 때 혼자인 팀이 생기면 팀을 줄임(최소 2팀)
     */
    public static int teamCount(int n, int per, int fixed) {
        int count;
        if (fixed > 0) count = Math.min(fixed, n);
        else {
            count = Math.max(2, (int) Math.ceil(n / (double) Math.max(1, per)));
            if (per >= 3) while (count > 2 && n < count * 2) count--; // 팀당 최대 3명 이상이면 1명 팀이 없게 한 팀씩 줄이기 (2명 이하면 1명 팀 허용)
        }
        return Math.max(1, Math.min(count, TEAM_COLORS.length));
    }

    private void makeTeams(List<Player> players) {
        int per = Math.max(1, plugin.getConfig().getInt("팀전.팀당최대인원", 2));
        int count = teamCount(players.size(), per, plugin.getConfig().getInt("팀전.팀개수", 0));
        // 1.0.1 팀 지정: 지정한 팀 이름마다 자리(색)를 잡음. 기본 이름은 그 색 자리, 새 이름은 빈 자리
        gameTeamNames = TEAM_NAMES.clone();
        Map<UUID, String> pre = presets();
        List<String> wanted = new ArrayList<>();
        for (Player p : players) { String n = pre.get(p.getUniqueId()); if (n != null && wanted.stream().noneMatch(n::equalsIgnoreCase)) wanted.add(n); }
        count = Math.max(count, Math.min(wanted.size(), TEAM_COLORS.length));
        if (players.size() >= 2) count = Math.max(count, 2);
        count = Math.min(count, TEAM_COLORS.length);
        Map<String, Integer> slot = new HashMap<>(); boolean[] taken = new boolean[count];
        for (String n : wanted) { int d = Arrays.asList(TEAM_NAMES).indexOf(n); if (d >= 0 && d < count && !taken[d]) { taken[d] = true; slot.put(n.toLowerCase(), d); } }
        for (String n : wanted) {
            if (slot.containsKey(n.toLowerCase())) continue;
            for (int i = 0; i < count; i++) if (!taken[i]) { taken[i] = true; slot.put(n.toLowerCase(), i); gameTeamNames[i] = n; break; }
        }
        int biggest = (int) Math.ceil(players.size() / (double) count);
        if (biggest > per) Msg.all("§7팀 " + count + "개로 고르게 나눠서 팀당 최대 " + biggest + "명이 됐어요. (팀당 최대 인원 " + per + "명)");
        List<Player> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, rnd);
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        for (int i = 0; i < count; i++) {
            Team t = sb.getTeam("ya_" + i);
            if (t == null) t = sb.registerNewTeam("ya_" + i);
            t.setColor(TEAM_COLORS[i]);
            t.setPrefix(TEAM_COLORS[i] + "[" + gameTeamNames[i] + "] ");
            t.setAllowFriendlyFire(false);
            t.setCanSeeFriendlyInvisibles(true);
        }
        int[] size = new int[count];
        List<Player> free = new ArrayList<>();
        for (Player p : shuffled) { // 지정한 사람 먼저
            String n = pre.get(p.getUniqueId()); Integer t = n == null ? null : slot.get(n.toLowerCase());
            if (t == null) { free.add(p); continue; }
            team.put(p.getUniqueId(), t); size[t]++; sb.getTeam("ya_" + t).addEntry(p.getName());
        }
        for (Player p : free) { // 나머지는 무작위로, 가장 적은 팀부터
            int best = -1;
            for (int i = 0; i < count; i++) if (best < 0 || size[i] < size[best]) best = i;
            team.put(p.getUniqueId(), best); size[best]++; sb.getTeam("ya_" + best).addEntry(p.getName());
        }
        for (int i = 0; i < count; i++) {
            StringBuilder sbm = new StringBuilder();
            for (Player p : shuffled) if (team.get(p.getUniqueId()) == i) sbm.append(p.getName()).append(" ");
            Msg.all(TEAM_COLORS[i] + gameTeamNames[i] + "팀§f: " + sbm.toString().trim());
        }
        Msg.all("§7팀 채팅은 메시지 앞에 ! 를 붙이세요.");
    }

    // ===================== 추첨 =====================

    private void beginDraw() {
        int gone = plugin.mobs().clear(world.getEntities());
        if (gone > 0) plugin.getLogger().info("경기장 안의 몹 " + gone + "마리를 없앴어요. (길들인 동물·이름표 붙은 몹은 그대로)");
        state = State.DRAW;
        checkWin(); // 경기장을 찾는 동안 나간 사람 반영
        if (state != State.DRAW) return;
        int reroll = plugin.getConfig().getInt("추첨.재추첨횟수", 1);
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !alive.contains(id)) continue;
            rerolls.put(id, reroll);
            plugin.abilities().assign(p, pick(null));
            showDraw(p);
        }
        int wait = confirmWait(plugin), every = plugin.getConfig().getInt("추첨.확정안내간격", 1) == 0 ? 0 : remindEvery(wait); // 1.2.1: 안내 간격 = 대기 시간 ÷ 6 (내림, 최소 5초), 확정안내간격 0 이면 안 보냄
        Msg.all(chooseLine(wait)); // 1.2.0 문구
        if (every > 0) for (int s = every; s < wait; s += every) { final int left = wait - s; later(s * 20, () -> remind(left)); }
        later(wait * 20, this::confirmRest);
    }

    /** 1.2.1: 능력 확정 대기 시간 범위 */
    public static final int CONFIRM_MIN = 30, CONFIRM_MAX = 600;
    public static int confirmWait(YellowAbility pl) { return Math.max(CONFIRM_MIN, Math.min(CONFIRM_MAX, pl.getConfig().getInt("추첨.확정대기시간", 180))); }
    /** 1.2.1: 안내 간격 = 대기 시간 ÷ 6 (내림), 최소 5초 */
    public static int remindEvery(int wait) { return Math.max(5, wait / 6); }

    /** 아직 확정 안 한 사람이 있으면 (대기 시간 ÷ 6)초마다 알림 */
    private void remind(int left) {
        if (state != State.DRAW || locked) return;
        Msg.all(chooseLine(left)); // 1.2.0: 그때 남은 초

        for (UUID id : waiting()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) Msg.send(p, "§c능력을 확정하지 않았습니다. 당신의 능력을 확정하세요.");
        }
    }

    /** 1.2.0: "N초 안에 /ya yes 로 확정 또는 /ya no 로 재추첨을 골라주세요." */
    private static String chooseLine(int left) { return "§f" + left + "초 안에 §e/ya yes§f 로 확정 또는 §e/ya no§f 로 재추첨을 골라주세요."; }

    private List<UUID> waiting() { return participants.stream().filter(id -> alive.contains(id) && !confirmed.contains(id)).toList(); }

    /** 시간이 다 되면 남은 사람을 자동 확정 */
    private void confirmRest() {
        if (state != State.DRAW || locked) return;
        for (UUID id : waiting()) {
            confirmed.add(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Msg.send(p, "§7시간이 지나 능력이 자동으로 확정됐어요. §e/ya help§7 로 확인하세요.");
            announceConfirm(p);
        }
        checkAllConfirmed();
    }

    /** 무작위 능력 하나 (가능하면 다른 사람과 겹치지 않게, except 는 제외) */
    /** 1.2.1 시험용(콘솔 /ya drawtest <n>): 추첨을 n 번 돌린 능력별 횟수 */
    public Map<Ability, Integer> drawTest(int n) { Map<Ability, Integer> m = new LinkedHashMap<>(); for (int i = 0; i < n; i++) m.merge(pick(null), 1, Integer::sum); return m; }

    private Ability pick(Ability except) {
        List<Ability> pool = new ArrayList<>(plugin.abilities().enabled()); // 1.2.1: 금지한 능력은 추첨·재추첨에 안 나옴
        if (pool.isEmpty()) pool = new ArrayList<>(plugin.abilities().all()); // 모두 금지할 수는 없지만 혹시 config 로 다 넣었을 때
        if (except != null && pool.size() > 1) pool.remove(except);
        if (!plugin.getConfig().getBoolean("추첨.중복허용")) {
            List<Ability> free = new ArrayList<>(pool);
            for (UUID id : participants) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) free.remove(plugin.abilities().of(p));
            }
            if (!free.isEmpty()) pool = free;
        }
        return pool.get(rnd.nextInt(pool.size()));
    }

    private void showDraw(Player p) {
        Msg.send(p, "§f임시 능력이 정해졌어요. §e/ya help§f 로 내 능력을 확인한 뒤 확정하거나 재추첨하세요.");
        TextComponent help = new TextComponent("  [내 능력 보기] ");
        help.setColor(net.md_5.bungee.api.ChatColor.YELLOW); help.setBold(true);
        help.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ya help"));
        help.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("내 능력 설명 보기 (/ya help)")));
        int left = rerolls.getOrDefault(p.getUniqueId(), 0);
        TextComponent yes = new TextComponent(" [확정] ");
        yes.setColor(net.md_5.bungee.api.ChatColor.GREEN); yes.setBold(true);
        yes.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ya yes"));
        yes.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("이 능력으로 확정 (/ya yes)")));
        TextComponent no = new TextComponent(" [재추첨 " + left + "회 남음]");
        no.setColor(left > 0 ? net.md_5.bungee.api.ChatColor.RED : net.md_5.bungee.api.ChatColor.DARK_GRAY);
        no.setBold(true);
        if (left > 0) {
            no.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/ya no"));
            no.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(left > 1 ? "다른 능력 뽑기 (/ya no)" : "다른 능력 뽑기, 결과는 자동 확정 (/ya no)")));
        }
        p.spigot().sendMessage(new ComponentBuilder().append(help).append(yes).append(no).create());
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
    }

    public void yes(Player p) {
        if (state != State.DRAW || !isParticipant(p)) { Msg.send(p, "§7지금은 추첨 시간이 아니에요."); return; }
        if (!confirmed.add(p.getUniqueId())) { Msg.send(p, "§7이미 확정했어요."); return; }
        announceConfirm(p);
        checkAllConfirmed();
    }

    /** 1.0.1 /ya skip: 추첨 중 확정 안 한 모든 참가자의 능력을 그대로 확정 (관리자) */
    public void skipAll(org.bukkit.command.CommandSender by) {
        if (state != State.DRAW) { Msg.send(by, "§7지금은 추첨 시간이 아니에요."); return; }
        List<UUID> w = new ArrayList<>(waiting());
        if (w.isEmpty()) { Msg.send(by, "§7이미 모두 확정했어요."); return; }
        confirmed.addAll(w);
        Msg.all("§e관리자가 확정하지 않은 " + w.size() + "명의 능력을 모두 확정했습니다.");
        for (UUID id : w) { Player q = Bukkit.getPlayer(id); if (q != null) Msg.send(q, "§a능력이 확정됐어요. §f(관리자가 모두 확정)"); }
        checkAllConfirmed();
    }

    public void no(Player p) {
        if (state != State.DRAW || !isParticipant(p)) { Msg.send(p, "§7지금은 추첨 시간이 아니에요."); return; }
        if (confirmed.contains(p.getUniqueId())) { Msg.send(p, "§7이미 확정했어요."); return; }
        int left = rerolls.getOrDefault(p.getUniqueId(), 0);
        if (left <= 0) { Msg.send(p, "§c재추첨 기회가 없어요."); return; }
        rerolls.put(p.getUniqueId(), left - 1);
        Ability old = plugin.abilities().of(p);
        plugin.abilities().assign(p, null == old ? pick(null) : pickExcept(p, old));
        Msg.send(p, "§e재추첨했어요. §7(남은 기회 " + (left - 1) + "회)");
        plugin.abilities().of(p).describe("새 능력").forEach(p::sendMessage);
        // 1.6.1: 재추첨 기회가 남아 있으면 다시 고를 수 있음 (/ya reroll 로 정한 횟수만큼). 마지막 재추첨 결과는 바로 확정
        if (left - 1 > 0) { showDraw(p); return; }
        confirmed.add(p.getUniqueId());
        announceConfirm(p);
        checkAllConfirmed();
    }

    /** 모두에게 누가 확정했는지, 본인에게 확정 안내 (능력 이름은 비밀) */
    private void announceConfirm(Player p) {
        Msg.all("§e" + p.getName() + "§f님이 능력을 확정했습니다.");
        Msg.all("§f남은 인원: §e" + waiting().size() + "명");
        Msg.send(p, "§a능력을 확정했습니다. §f다른 사람을 기다리세요.");
    }

    private Ability pickExcept(Player p, Ability old) {
        plugin.abilities().clear(p);
        return pick(old);
    }

    private void checkAllConfirmed() {
        if (state != State.DRAW || locked || !waiting().isEmpty()) return;
        locked = true;
        cancelTasks();
        later(40, () -> { // 1.2.1: 3초 → 2초
            Msg.all("§a모든 플레이어가 능력을 확정했습니다.");
            Msg.all("§f잠시 후 게임이 시작됩니다.");
        });
        for (int i = 0; i < 5; i++) {
            int s = 5 - i;
            later(80 + i * 20, () -> { // 1.2.1: 확정 알림 2초 뒤부터 5초 세기 (1초 간격 그대로)
                Msg.all("§e" + s + "초 전");
                for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
            });
        }
        later(180, this::beginPrep);
    }

    // ===================== 준비 =====================

    /** 무적 시간(초). 예전 config.yml 에 준비시간만 있으면 그 값 */
    static int safeSeconds(org.bukkit.configuration.file.FileConfiguration c) {
        boolean old = !c.contains("무적시간", true) && c.contains("준비시간", true);
        return Math.max(0, c.getInt(old ? "준비시간" : "무적시간", 60));
    }

    private void beginPrep() {
        if (state != State.DRAW) return;
        cancelTasks();
        state = State.PREP;
        Msg.all("§a게임이 시작되었습니다.");
        if (plugin.arena().zoneOn()) plugin.arena().startBorder(world);
        else Msg.all("§7자기장이 꺼져 있어요. 경기장 벽과 자기장 없이 진행해요.");
        boolean scatter = plugin.getConfig().getBoolean("시작위치흩어짐", true);
        Map<UUID, Location> teamSpots = startSpots(scatter);
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !alive.contains(id)) continue; // 추첨 중 나갔다 돌아온 사람은 관전자
            plugin.abilities().refresh(p); // 최대 체력·크기 같은 속성은 여기서 적용
            resetBody(p);
            giveKit(p);
            plugin.axes().apply(p);
            attackDelay(p);
            if (fixedFood() > 0) p.setFoodLevel(fixedFood());
            p.setGameMode(GameMode.SURVIVAL);
            Location spot = teamSpots.get(id);
            p.teleport(spot != null ? spot : scatter ? randomSpot() : plugin.arena().center());
        }
        plugin.abilities().second(); // 상시 효과를 준비 시간부터 적용
        int prep = plugin.getConfig().getBoolean("무적사용", true) ? safeSeconds(plugin.getConfig()) : 0;
        if (prep <= 0) { beginBattle(); return; }
        Msg.all("§b준비 시간 " + prep + "초! §f이 동안은 피해를 받지 않아요.");
        for (int s : new int[]{30, 10, 5, 4, 3, 2, 1}) {
            if (s >= prep) continue;
            tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Msg.all("§b전투 시작까지 " + s + "초");
                if (s <= 5) for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
            }, (prep - s) * 20L));
        }
        tasks.add(Bukkit.getScheduler().runTaskLater(plugin, this::beginBattle, prep * 20L));
    }

    /** 1.0.1 /ya safe skip: 남은 무적 시간을 바로 끝내고 전투 시작 */
    public void skipSafe(org.bukkit.command.CommandSender by) {
        if (state != State.PREP) { Msg.send(by, "§7지금은 무적 시간이 아니에요."); return; }
        Msg.all("§b무적 시간이 끝났습니다.");
        beginBattle();
    }

    /** 시작 위치 방식(random·spawn·points)에 따라 정한 자리. 없는 사람은 원래대로 */
    private Map<UUID, Location> startSpots(boolean scatter) {
        String mode = plugin.getConfig().getString("시작위치방식", "random");
        List<List<UUID>> groups = new ArrayList<>();
        if (teamMode) {
            Map<Integer, List<UUID>> t = new TreeMap<>();
            for (Map.Entry<UUID, Integer> e : team.entrySet()) if (alive.contains(e.getKey())) t.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
            groups.addAll(t.values());
        } else for (UUID id : participants) if (alive.contains(id)) groups.add(List.of(id));
        Map<UUID, Location> r = new HashMap<>();
        if (mode.equals("spawn")) {
            Location at = ArenaManager.exactSpawn(world);
            if (at == null) { Location s = world.getSpawnLocation(); at = standable(s.getBlockX(), s.getBlockZ()); if (at == null) at = s.clone().add(0.5, 0, 0.5); }
            List<UUID> everyone = new ArrayList<>();
            groups.forEach(everyone::addAll);
            ring(at, everyone, r);
            return r;
        }
        if (mode.equals("points")) {
            List<Location> pts = StartPoints.list(plugin.getConfig(), world);
            if (pts.isEmpty()) {
                for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission("yellowability.admin")) Msg.send(p, "§e이 월드에 저장한 시작 위치가 없어서 무작위로 보냈어요. §7/ya startpos add");
            } else {
                Collections.shuffle(pts, rnd);
                Collections.shuffle(groups, rnd);
                boolean left = false;
                for (int i = 0; i < groups.size(); i++) {
                    if (i < pts.size()) ring(pts.get(i), groups.get(i), r);
                    else left = true;
                }
                if (left) { // 위치보다 사람(팀)이 많으면 남은 사람(팀)은 무작위
                    Map<UUID, Location> ts = teamMode ? teamSpots() : Map.of();
                    for (int i = pts.size(); i < groups.size(); i++) for (UUID id : groups.get(i)) r.put(id, teamMode ? ts.get(id) : randomSpot());
                }
                return r;
            }
        }
        return scatter && teamMode ? teamSpots() : Map.of();
    }

    /** at 에 한 무리를 세움. 여럿이면 둘레에 가까이 */
    private void ring(Location at, List<UUID> ids, Map<UUID, Location> r) {
        for (int i = 0; i < ids.size(); i++) {
            Location l = at.clone();
            if (ids.size() > 1) {
                double ang = Math.PI * 2 * i / ids.size(), d = ids.size() <= 6 ? 1.3 : 2.5;
                l.add(Math.cos(ang) * d, 0, Math.sin(ang) * d);
                l.setX(l.getBlockX() + 0.5); l.setZ(l.getBlockZ() + 0.5);
                int y = standY(l, at.getBlockY());
                if (Math.abs(y - at.getBlockY()) > 2) l = at.clone(); else l.setY(y);
            }
            r.put(ids.get(i), l);
        }
    }

    /** 팀전 시작 위치: 팀마다 한 곳(다른 팀과 되도록 멀리), 팀원은 그 둘레에 가까이 */
    private Map<UUID, Location> teamSpots() {
        Map<Integer, List<UUID>> teams = new TreeMap<>();
        for (Map.Entry<UUID, Integer> e : team.entrySet())
            if (alive.contains(e.getKey())) teams.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        Location c = plugin.arena().center();
        double half = plugin.arena().size() * 0.45;
        List<Location> used = new ArrayList<>();
        Map<UUID, Location> r = new HashMap<>();
        for (List<UUID> ids : teams.values()) {
            List<double[]> cand = new ArrayList<>(); // {x, z, 가장 가까운 다른 팀까지 거리}
            for (int tries = 0; cand.size() < 200 && tries < 5000; tries++) {
                double dx = (rnd.nextDouble() * 2 - 1) * half, dz = (rnd.nextDouble() * 2 - 1) * half;
                double x = c.getX() + dx, z = c.getZ() + dz, d = used.isEmpty() ? 0 : Double.MAX_VALUE;
                if (!plugin.arena().inZone(Math.floor(x) + 0.5, Math.floor(z) + 0.5)) continue;
                for (Location u : used) d = Math.min(d, Math.hypot(u.getX() - x, u.getZ() - z));
                cand.add(new double[]{x, z, d});
            }
            cand.sort((a, b) -> Double.compare(b[2], a[2]));
            Location at = null;
            for (int i = 0; i < Math.min(30, cand.size()) && at == null; i++) at = standable((int) Math.floor(cand.get(i)[0]), (int) Math.floor(cand.get(i)[1]));
            if (at == null) at = randomSpot();
            used.add(at);
            for (int i = 0; i < ids.size(); i++) {
                double ang = Math.PI * 2 * i / ids.size();
                Location l = at.clone();
                if (ids.size() > 1) {
                    double ring = ids.size() <= 6 ? 1.3 : 2.5;
                    l.add(Math.cos(ang) * ring, 0, Math.sin(ang) * ring);
                    l.setX(l.getBlockX() + 0.5); l.setZ(l.getBlockZ() + 0.5);
                    int y = standY(l, at.getBlockY());
                    if (Math.abs(y - at.getBlockY()) > 2) l = at.clone(); // 옆이 벽·낭떠러지면 가운데에
                    else l.setY(y);
                }
                r.put(ids.get(i), l);
            }
        }
        return r;
    }

    /** 그 자리의 맨 위. 물·용암·나뭇잎 등이면 null */
    private Location standable(int x, int z) {
        var top = world.getHighestBlockAt(x, z);
        Material m = top.getType();
        if (m == Material.WATER || m == Material.LAVA || m == Material.MAGMA_BLOCK || m == Material.CACTUS
                || m.name().contains("LEAVES")) return null;
        return top.getLocation().add(0.5, 1, 0.5);
    }

    private Location randomSpot() {
        Location c = plugin.arena().center();
        double half = plugin.arena().size() * 0.45;
        for (int i = 0; i < 300; i++) {
            double dx = (rnd.nextDouble() * 2 - 1) * half, dz = (rnd.nextDouble() * 2 - 1) * half;
            int x = (int) Math.floor(c.getX() + dx), z = (int) Math.floor(c.getZ() + dz);
            if (!plugin.arena().inZone(x + 0.5, z + 0.5)) continue; // 다각형 경기장이면 안쪽만
            Location l = standable(x, z);
            if (l != null) return l;
        }
        return c.clone().add(0, 1, 0);
    }

    /** "재료:개수" 목록을 줌. 한 칸에 못 겹치는 것(물 양동이 등)은 여러 칸으로 나눔 */
    private static void giveItems(PlayerInventory inv, List<String> list) {
        for (String s : list) {
            String[] parts = s.split(":");
            Material m = Material.matchMaterial(parts[0].trim());
            if (m == null || !m.isItem()) continue;
            int n = 1;
            try { if (parts.length > 1) n = Integer.parseInt(parts[1].trim()); } catch (NumberFormatException ignored) {}
            for (; n > 0; n -= m.getMaxStackSize()) inv.addItem(new ItemStack(m, Math.min(n, m.getMaxStackSize())));
        }
    }

    /** 능력 아이템 주기: 도구는 없을 때만 1개, 소모품은 이미 가진 수까지 합쳐 정한 수가 되게 채움 */
    public String giveAbilityItems(Player p) {
        var a = plugin.abilities().of(p);
        if (a == null) return "";
        StringBuilder got = new StringBuilder();
        var list = a.giveItems();
        for (int i = 0; i < list.size(); i++) {
            ItemStack it = list.get(i);
            boolean tool = i == 0 && it.getAmount() == 1 && a.usesItem(it.getType()); // 1.3.0: 발동 아이템일 때만 (소환술사 표지판은 철괴와 따로 셈) // 첫 칸은 도구 (검이면 어떤 검이든 있으면 됨)
            int have = 0;
            boolean bound = BoundItems.bound(it); // 1.2.1: 묶인 아이템은 같은 묶인 아이템만 셈 (보통 다이아는 따로)
            for (ItemStack x : p.getInventory().getContents()) if (x != null && (bound ? BoundItems.bound(x) && x.getType() == it.getType() : x.getType() == it.getType() || tool && a.usesItem(x.getType()))) have += x.getAmount();
            int need = it.getAmount() - have;
            if (need <= 0) continue;
            // 1.4.0: 눈 골렘 눈덩이처럼 한 묶음 크기를 바꾼 아이템도 그대로, 그 크기씩 나눠 넣음
            var im = it.getItemMeta();
            int stack = im != null && im.hasMaxStackSize() ? im.getMaxStackSize() : it.getMaxStackSize();
            for (int left = need; left > 0; left -= stack) {
                ItemStack add = it.clone(); add.setAmount(Math.min(stack, left));
                int empty = p.getInventory().firstEmpty(); // 합쳐 넣으면 묶음 크기를 넘어 쌓여서 빈칸에 따로
                if (stack != it.getType().getMaxStackSize() && empty >= 0) p.getInventory().setItem(empty, add); else p.getInventory().addItem(add);
            }
            got.append(got.length() > 0 ? ", " : "").append(kr.yellowbear.yellowability.ability.Ability.koName(it.getType())).append(" ").append(need).append("개");
        }
        return got.toString();
    }

    /** 활을 쏘면 발동하는 능력인지 */
    private boolean bowUser(Player p) {
        var a = plugin.abilities().skillOf(p);
        return a != null && a.bowUser();
    }

    private void giveKit(Player p) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        boolean kit = plugin.getConfig().getBoolean("기본무장지급", true), level = plugin.getConfig().getBoolean("레벨지급", false);
        if (kit) giveItems(inv, plugin.getConfig().getStringList("기본무장"));
        if (kit && fixedFood() == 0) inv.addItem(new ItemStack(Material.COOKED_BEEF, 32)); // 1.1.1: 배고픔 고정이 꺼져 있을 때만 스테이크 32
        p.setLevel(level ? Math.max(0, plugin.getConfig().getInt("시작레벨", 51)) : 0); // 경기가 끝나면 원래 레벨로
        p.setExp(0);
        if (level) giveItems(inv, plugin.getConfig().getStringList("레벨지급물품"));
        giveAbilityItems(p); // 철괴·금괴가 아닌 아이템으로 쓰는 능력: 그 아이템 (도구는 없을 때만, 소모품은 늘)
        if (!kit) return;
        List<String> armor = plugin.getConfig().getStringList("기본갑옷");
        ItemStack[] slots = new ItemStack[4]; // 부츠, 레깅스, 흉갑, 투구 순
        for (String a : armor) {
            Material m = Material.matchMaterial(a);
            if (m == null) continue;
            String n = m.name();
            if (n.endsWith("_HELMET")) slots[3] = new ItemStack(m);
            else if (n.endsWith("_CHESTPLATE")) slots[2] = new ItemStack(m);
            else if (n.endsWith("_LEGGINGS")) slots[1] = new ItemStack(m);
            else if (n.endsWith("_BOOTS")) slots[0] = new ItemStack(m);
        }
        inv.setArmorContents(slots);
    }

    private static void resetBody(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        var max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        p.setHealth(max != null ? max.getValue() : 20);
        p.setFoodLevel(20); p.setSaturation(10); p.setFireTicks(0); p.setFallDistance(0);
    }

    // ===================== 전투 =====================

    private void beginBattle() {
        if (state != State.PREP) return;
        cancelTasks();
        state = State.BATTLE;
        startMillis = System.currentTimeMillis();
        Msg.titleAll("§c§l전투 시작!", "§f철괴를 들고 능력을 사용하세요");
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        if (plugin.arena().active()) plugin.arena().scheduleShrink();
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L));
        long every = Math.max(10, plugin.getConfig().getInt("좌표알림간격", 60)) * 20L; // 무적이 끝나 전투가 시작된 때부터
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::coords, every, every));
        plugin.abilities().second(); // 상시 효과를 전투 시작과 함께 적용
        checkFinalZone();
    }

    /** 살아 있는 참가자 좌표를 모두에게 (/ya coords on|off) */
    private void coords() {
        if (state != State.BATTLE || !plugin.getConfig().getBoolean("좌표알림", true)) return;
        List<String> rows = new ArrayList<>();
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (alive.contains(id) && away.contains(id)) { rows.add("§f" + (rows.size() + 1) + ". " + (teamMode && team.get(id) != null ? TEAM_COLORS[team.get(id)] : ChatColor.GOLD) + names.get(id) + " §7| (접속 끊김)"); continue; }
            if (p == null || !alive.contains(id) || p.isDead()) continue;
            Location l = p.getLocation();
            rows.add("§f" + (rows.size() + 1) + ". " + (teamMode ? teamColor(p) : ChatColor.GOLD) + p.getName() + " §7| §fX " + l.getBlockX() + " Y " + l.getBlockY() + " Z " + l.getBlockZ());
        }
        if (rows.isEmpty()) return;
        // 한 번에 묶어서: 위·아래 줄, 빈 줄, 번호 (살아 있는 사람만)
        List<String> all = new ArrayList<>();
        all.add("§e----- 좌표 -----"); all.add(" "); all.addAll(rows); all.add(" "); all.add("§e--------------");
        for (Player q : Bukkit.getOnlinePlayers()) for (String r : all) q.sendMessage(r);
        for (String r : all) Bukkit.getConsoleSender().sendMessage(r);
    }

    private void tick() {
        if (state != State.BATTLE) return;
        checkFinalZone();
    }

    private boolean finalSkipSaid;

    private void checkFinalZone() {
        int need = plugin.getConfig().getInt("최종구역.발동인원", 2);
        if (need < 2 || practice || !plugin.arena().active() || plugin.arena().finalStarted() || initialCount <= need) return; // 0: 모으지 않음, 자기장 꺼짐도
        if (alive.size() > need || alive.size() < 2) return;
        // 자기장 레벨: 마지막 단계에서 이미 최종 구역 크기까지 다 줄었으면 모으지 않음 (이미 그 안에 있음)
        if (finalPending) return; // 1.6.2: 이미 이동 예약됨 → 10초 뒤 다시 확인 (예전에는 '이동하지 않아요' 라고 한 뒤에도 옮겼음)
        if (skipFinal()) return;
        // 1.2.1: 바로 옮기지 않고 10초 뒤 이동, 5초부터 카운트, 옮긴 뒤 3초 무적
        finalPending = true;
        int no = matchNo;
        Msg.all("§6" + FINAL_WAIT + "초 뒤 최종 장소로 이동됩니다.");
        for (int s = 5; s >= 1; s--) { final int left = s; later((FINAL_WAIT - s) * 20, () -> {
            if (no != matchNo || !running() || plugin.arena().finalStarted() || skipFinal()) return; // 1.6.2: 기다리는 사이 자기장이 최종 크기까지 다 줄면 세지 않고 알림
            Msg.all("§e" + left + "초 전");
            for (Player q : Bukkit.getOnlinePlayers()) q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f);
        }); }
        later(FINAL_WAIT * 20, () -> { finalPending = false; if (no == matchNo && running() && state == State.BATTLE && alive.size() >= 2 && !plugin.arena().finalStarted() && !skipFinal()) moveToFinal(); });
    }

    /** 자기장 레벨: 마지막 단계에서 이미 최종 구역 크기까지 다 줄었으면 모으지 않음 (이미 그 안에 있음). 처음 한 번만 알림 */
    private boolean skipFinal() {
        if (!(plugin.arena().levelOn() && plugin.arena().reachedFinal() && plugin.getConfig().getBoolean("자기장레벨.최종크기면이동생략", true))) return false;
        if (!finalSkipSaid) { finalSkipSaid = true; Msg.all("§6최종 인원 " + alive.size() + "명! §7자기장이 이미 최종 구역 크기라 이동하지 않아요."); }
        return true;
    }

    /** 1.2.1: 지금 살아 있는 사람을 최종 장소로 (기다리는 사이 죽은 사람은 빠짐) */
    private void moveToFinal() {
        Location at = plugin.arena().finalPoint(world);
        Msg.titleAll("§6§l최종 구역!", "§f생존자 " + alive.size() + "명을 최종 장소로 모읍니다");
        if (plugin.abilities().find("reaper") instanceof kr.yellowbear.yellowability.ability.Reaper r) r.endAll(); // 1.3.1
        kr.yellowbear.yellowability.ability.Anchor.untieAll(); // 1.6.1: 닻에 묶인 사람도 풀고 옮김
        plugin.arena().startFinal(at); // 1.6.2: 최종 자기장을 먼저 세움 → 옛 경계 밖에 있는 최종 장소라도 모두 한 칸에 겹쳐 끝에 몰리지 않음
        long until = System.currentTimeMillis() + FINAL_SAFE * 1000L;
        int i = 0;
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            double ang = Math.PI * 2 * i++ / alive.size();
            Location l = at.clone().add(Math.cos(ang) * 4, 0, Math.sin(ang) * 4);
            l.setY(standY(l, at.getBlockY()));
            l.setDirection(at.toVector().subtract(l.toVector()));
            kr.yellowbear.yellowability.ability.Fx.systemTeleport(p, l);
            finalSafe.put(id, until);
            p.setFireTicks(0);
        }
        Msg.all("§a최종 장소로 이동했습니다. §f" + FINAL_SAFE + "초 동안 무적이에요.");
    }

    /** 지정한 높이에서 가장 가까운, 설 수 있는 높이 (지붕·나무 위로 올라가지 않게) */
    private int standY(Location l, int y0) {
        for (int d = 0; d <= 12; d++) for (int y : new int[]{y0 + d, y0 - d}) {
            if (y <= world.getMinHeight() || y + 1 >= world.getMaxHeight()) continue;
            var feet = world.getBlockAt(l.getBlockX(), y, l.getBlockZ());
            if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                    && feet.getRelative(0, -1, 0).getType().isSolid()) return y;
        }
        return world.getHighestBlockYAt(l) + 1;
    }

    /** 사망·퇴장 처리 */
    public void eliminate(Player p, Player killer, boolean quit) {
        if (!alive.contains(p.getUniqueId())) return;
        rememberAbility(p);
        alive.remove(p.getUniqueId());
        diedAt.put(p.getUniqueId(), System.currentTimeMillis()); // 1.6.4: 순위·생존 시간
        attackDelay(p);
        kr.yellowbear.yellowability.ability.TimeLock.free(p);
        if (killer != null && killer != p && participants.contains(killer.getUniqueId()))
            kills.merge(killer.getUniqueId(), 1, Integer::sum);
        String ab = plugin.abilities().of(p) != null ? plugin.abilities().of(p).name() : "?";
        // 처치 메시지 둘째 줄 (처치자 없는 죽음은 먼저 자연사 줄)
        if (!quit && (killer == null || killer == p)) Bukkit.broadcastMessage(deathLine(p));
        abilityLine(p.getName(), plugin.abilities().of(p));
        Bukkit.broadcastMessage("§c" + p.getName() + "§f님이 탈락하였습니다." + (quit ? " (나감)" : "") + " §f(§a남은 인원수: §e" + alive.size() + "명§f)");
        plugin.abilities().clear(p);
        if (state == State.BATTLE || state == State.PREP || state == State.DRAW) checkWinSoon(); // 1.6.3: 같은 틱에 함께 죽는 사람까지 본 뒤 판정
        checkAllConfirmed(); // 확정 안 한 사람이 나가면 남은 사람끼리 바로 진행
    }

    /** 처치 메시지 가운데 줄: "닉님의 능력은 능력(L Rank) 이었습니다." (능력 없으면 생략) */
    private static void abilityLine(String name, kr.yellowbear.yellowability.ability.Ability a) {
        if (a != null) Bukkit.broadcastMessage("§c" + name + "§f님의 능력은 §b" + a.name() + "§f(" + a.rankText() + "§f) 이었습니다.");
    }

    /** 1.0.1: 탈락 시스템 (config 탈락사용). 끄면 죽어도 관전자가 되지 않고 부활, 승패 없이 /ya stop 으로만 끝남 */
    public boolean eliminationOn() { return plugin.getConfig().getBoolean("탈락사용", true); }

    /** 1.0.2: 플레이어와 상관없는 죽음 문구 (마지막 피해 원인별). 그 밖은 자연사 */
    public static String deathLine(Player p) {
        var ev = p.getLastDamageCause();
        String what = "자연사하였습니다.";
        if (ev != null) switch (ev.getCause()) {
            case FALL -> what = "낙사하였습니다.";
            case FIRE, FIRE_TICK -> what = "불타죽었습니다.";
            case DROWNING -> what = "익사하였습니다.";
            case SUFFOCATION -> what = "압사하였습니다.";
            case LIGHTNING -> what = "벼락에 맞아 죽었습니다.";
            case LAVA -> what = "용암에 빠져 죽었습니다.";
            default -> { }
        }
        // 번개는 원인이 다르게 잡히는 경우가 있어 피해 종류로도 확인
        if (ev != null && ev.getDamageSource().getDamageType() == org.bukkit.damage.DamageType.LIGHTNING_BOLT) what = "벼락에 맞아 죽었습니다.";
        // 몬스터(좀비·스켈레톤 화살·크리퍼 폭발 등)에게 죽음
        if (ev instanceof org.bukkit.event.entity.EntityDamageByEntityEvent be) {
            org.bukkit.entity.Entity d = be.getDamager();
            if (d instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity sh) d = sh;
            org.bukkit.entity.Entity ce = be.getDamageSource().getCausingEntity();
            if (ce != null) d = ce;
            if (d instanceof org.bukkit.entity.Enemy && !(d instanceof Player)) what = "몬스터에게 죽었습니다.";
        }
        // 1.4.1: 마지막 피해가 화살(일반·분광·물약 화살, 능력 화살 포함, 삼지창 제외)이면 몬스터·자연사 대신
        if (byArrow(p)) what = "화살에 맞아 죽었습니다.";
        // 폭발(TNT·크리퍼·엔드 크리스탈·침대 등)은 몬스터보다 먼저 폭사
        if (ev != null && (ev.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || ev.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)) what = "폭사하였습니다.";
        return "§c" + p.getName() + "§f님이 " + what;
    }

    /** 1.4.1: 마지막 피해가 화살에 맞은 것인지 (폭발·삼지창·눈덩이·포탑 탄환 등은 아님) */
    public static boolean byArrow(Player p) {
        var ev = p.getLastDamageCause();
        if (!(ev instanceof org.bukkit.event.entity.EntityDamageByEntityEvent be) || ev.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE) return false;
        return be.getDamager() instanceof org.bukkit.entity.AbstractArrow && !(be.getDamager() instanceof org.bukkit.entity.Trident);
    }

    /** 1.4.1: "닉님이 화살에 맞아 죽었습니다." */
    public static String arrowLine(Player p) { return "§c" + p.getName() + "§f님이 화살에 맞아 죽었습니다."; }

    /** 탈락 끔: 죽었을 때 (처치 수만 세고 탈락시키지 않음) */
    public void down(Player p, Player killer) {
        if (participants.contains(p.getUniqueId())) deaths.merge(p.getUniqueId(), 1, Integer::sum); // 1.6.6
        if (killer != null && killer != p && participants.contains(killer.getUniqueId())) kills.merge(killer.getUniqueId(), 1, Integer::sum);
        if (killer == null || killer == p) Bukkit.broadcastMessage(deathLine(p));
    }

    /** 탈락 끔 부활 위치: 평소 리스폰 장소. 자기장이 줄어들었거나 그 장소가 자기장 밖이면 지금 자기장 안 무작위 안전 위치 */
    public Location reviveSpot(Location normal) {
        var ar = plugin.arena();
        boolean ok = normal != null && normal.getWorld() == world && ar.insideNow(normal.getX(), normal.getZ(), 2);
        if (ok && !ar.shrunk()) return normal;
        double[] b = ar.liveBox();
        if (b == null) return normal;
        for (int i = 0; i < 400; i++) {
            double half = Math.max(1, b[2] - 3);
            int x = (int) Math.floor(b[0] + (rnd.nextDouble() * 2 - 1) * half), z = (int) Math.floor(b[1] + (rnd.nextDouble() * 2 - 1) * half);
            if (!ar.insideNow(x + 0.5, z + 0.5, 2)) continue;
            Location l = standable(x, z);
            if (l != null) return l;
        }
        return new Location(world, b[0], world.getHighestBlockYAt((int) Math.floor(b[0]), (int) Math.floor(b[1])) + 1, b[1]);
    }

    /** 탈락 끔 부활 직후: 서바이벌로, 인벤세이브가 아니면 능력 아이템만 다시 (능력은 그대로) */
    public void revived(Player p) {
        p.setGameMode(GameMode.SURVIVAL);
        attackDelay(p);
        if (plugin.getConfig().getBoolean("인벤세이브", false)) return;
        giveAbilityItems(p); // 1.0.3: 철괴·금괴가 아닌 아이템으로 쓰는 능력(활·곡괭이·철퇴 등)만. 철괴·금괴 능력은 따로 주지 않음
    }

    /** 1.3.1: 게임 중 탈락자 목록 (접속 중인 사람만) */
    public List<Player> eliminatedOnline() { List<Player> l = new ArrayList<>(); for (UUID id : participants) { Player q = Bukkit.getPlayer(id); if (q != null && !alive.contains(id)) l.add(q); } return l; }
    /** 1.3.1: 게임 중 참가하지 않은 접속자 목록 */
    public List<Player> outsidersOnline() { List<Player> l = new ArrayList<>(); for (Player q : Bukkit.getOnlinePlayers()) if (!participants.contains(q.getUniqueId())) l.add(q); return l; }

    /** 1.3.1: 자기장 안 안전한 곳 (자기장이 꺼져 있으면 무작위 위치) */
    private Location safeInside() { Location l = plugin.arena().zoneOn() ? reviveSpot(null) : null; return l != null ? l : randomSpot(); }

    /** 1.3.1 무장 다시 주기: 기본 무장이 켜져 있으면 무장 + 능력 아이템, 꺼져 있으면 능력 아이템만 */
    private void rearm(Player p) {
        giveKit(p); // 1.6.5: 무장이 꺼져 있어도 시작 때처럼 가방을 비우고 줌 (예전엔 나갔다 돌려받은 원래 물건을 경기에서 쓸 수 있었음)
    }

    /** 1.3.1 /ya revive <닉>: 탈락한 사람을 같은 능력으로 다시 살림 (무적 없음) */
    public void revive(CommandSender by, Player p) {
        if (state != State.PREP && state != State.BATTLE) { Msg.send(by, "§c게임(준비·전투) 중에만 부활시킬 수 있어요."); return; }
        UUID id = p.getUniqueId();
        if (!participants.contains(id)) { Msg.send(by, "§c" + p.getName() + "님은 이번 게임 참가자가 아니에요. §7(/ya join " + p.getName() + " 으로 중간 참가)"); return; }
        if (alive.contains(id)) { Msg.send(by, "§c" + p.getName() + "님은 아직 살아 있어요."); return; }
        Ability a = plugin.abilities().lastOf(p);
        if (a == null && lastAbility.containsKey(id)) a = plugin.abilities().find(org.bukkit.ChatColor.stripColor(lastAbility.get(id)));
        if (a == null) { Msg.send(by, "§c" + p.getName() + "님의 능력을 찾지 못했어요."); return; }
        if (p.isDead()) p.spigot().respawn();
        alive.add(id); away.remove(id); extraSpectators.remove(id); diedAt.remove(id);
        plugin.abilities().assign(p, a);
        plugin.abilities().refresh(p);
        resetBody(p);
        p.setGameMode(GameMode.SURVIVAL);
        rearm(p);
        plugin.axes().apply(p);
        attackDelay(p);
        if (fixedFood() > 0) p.setFoodLevel(fixedFood());
        kr.yellowbear.yellowability.ability.Fx.systemTeleport(p, safeInside());
        Msg.all("§a" + p.getName() + "§f님이 부활했어요! §7(능력: " + a.name() + ", 남은 인원수 " + alive.size() + "명)");
    }

    /** 1.3.1 /ya join <닉>: 참가하지 않은 접속자를 게임 중에 넣음 (무작위 능력 자동 확정, 팀전이면 가장 적은 팀, 3초 무적) */
    public void join(CommandSender by, Player p) {
        if (state != State.PREP && state != State.BATTLE) { Msg.send(by, "§c게임(준비·전투) 중에만 중간 참가시킬 수 있어요."); return; }
        UUID id = p.getUniqueId();
        if (participants.contains(id)) { Msg.send(by, "§c" + p.getName() + "님은 이미 이번 게임 참가자예요." + (alive.contains(id) ? "" : " §7(/ya revive " + p.getName() + " 로 부활)")); return; }
        Ability a = pick(null);
        if (a == null) { Msg.send(by, "§c줄 수 있는 능력이 없어요."); return; }
        excluded.remove(id); extraSpectators.remove(id);
        participants.add(id); alive.add(id); confirmed.add(id); names.put(id, p.getName());
        if (participants.size() > 1) practice = false; // 1.6.3: 혼자 연습하던 판에 들어오면 보통 판으로 (안 그러면 끝나지 않음)
        snapshots.put(id, new PlayerSnapshot(p, specModes.remove(id))); snapshots.get(id).keep(plugin.guard(), id); plugin.guard().save(); // 1.6.5: 관전자로 보던 사람은 들어오기 전 모드로 (예전엔 끝나도 관전자로 남았음)
        if (teamMode) {
            Map<Integer, Integer> size = new TreeMap<>();
            for (Integer t : team.values()) size.putIfAbsent(t, 0);
            for (UUID q : alive) if (team.get(q) != null) size.merge(team.get(q), 1, Integer::sum);
            int best = size.isEmpty() ? 0 : Collections.min(size.entrySet(), Map.Entry.comparingByValue()).getKey();
            team.put(id, best);
            Team t = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("ya_" + best);
            if (t != null) t.addEntry(p.getName());
        }
        if (p.isDead()) p.spigot().respawn();
        plugin.abilities().assign(p, a);
        plugin.abilities().refresh(p);
        resetBody(p);
        p.setGameMode(GameMode.SURVIVAL);
        giveKit(p);
        plugin.axes().apply(p);
        attackDelay(p);
        if (fixedFood() > 0) p.setFoodLevel(fixedFood());
        kr.yellowbear.yellowability.ability.Fx.systemTeleport(p, safeInside());
        if (state == State.BATTLE) finalSafe.put(id, System.currentTimeMillis() + FINAL_SAFE * 1000L);
        Msg.send(p, "§a게임에 중간 참가했어요! §f능력: §b" + a.name() + "§f(" + a.rankText() + "§f) §7(/ya help 로 설명)");
        Msg.all("§a" + p.getName() + "§f님이 게임에 중간 참가했어요!" + (teamMode ? " " + TEAM_COLORS[team.get(id)] + gameTeamNames[team.get(id)] + "팀" : "") + " §7(" + FINAL_SAFE + "초 무적, 남은 인원수 " + alive.size() + "명)");
    }

    /** 길동무처럼 "곧 한 명 더 죽을" 때 우승 판정을 잠시 미룸 (1:1에서 처치자가 먼저 우승 처리되지 않게) */
    private final Set<UUID> winHold = new HashSet<>();
    public void holdWin(UUID why) { winHold.add(why); }
    public void releaseWin(UUID why) { if (winHold.remove(why) && winHold.isEmpty()) checkWin(); }

    /** 1.6.3: 우승 판정을 다음 틱에 한 번만 (마지막 둘이 같은 틱에 죽으면 처리 순서로 우승자가 갈리지 않게) */
    private boolean winQueued;
    private void checkWinSoon() {
        if (winQueued) return;
        winQueued = true;
        Bukkit.getScheduler().runTask(plugin, () -> { winQueued = false; checkWin(); });
    }

    private void checkWin() {
        if (state == State.ENDING || !running() || !winHold.isEmpty() || !eliminationOn()) return; // 1.0.1: 탈락 끔이면 승패 없음
        if (practice) { if (alive.isEmpty()) finish(Collections.emptyList()); return; }
        if (!away.isEmpty()) { // 접속 중인 생존자가 한 명(팀전은 한 팀)만 남고 나머지가 모두 끊겼으면, 끊긴 사람을 탈락시키고 끝냄
            Set<Object> on = new HashSet<>(), all = new HashSet<>();
            for (UUID id : alive) { Object side = teamMode ? team.get(id) : id; all.add(side); if (!away.contains(id) && Bukkit.getPlayer(id) != null) on.add(side); }
            if (on.size() == 1 && all.size() > 1) for (UUID id : new ArrayList<>(away)) {
                if (!alive.contains(id) || on.contains(teamMode ? team.get(id) : id)) continue;
                if (graceUntil.containsKey(id)) continue; // 1.6.6: 유예 중인 사람은 살아 있는 것으로 셈 (돌아오지 않으면 graceOver 에서 탈락)
                away.remove(id); alive.remove(id); diedAt.put(id, System.currentTimeMillis());
                plugin.abilities().clearOffline(id); // 1.3.1
                abilityLine(names.get(id), lastAbility.containsKey(id) ? plugin.abilities().find(org.bukkit.ChatColor.stripColor(lastAbility.get(id))) : null);
                Bukkit.broadcastMessage("§c" + names.get(id) + "§f님이 탈락하였습니다. (접속 끊김) §f(§a남은 인원수: §e" + alive.size() + "명§f)");
            }
        }
        if (teamMode) {
            Set<Integer> teams = new HashSet<>();
            for (UUID id : alive) teams.add(team.get(id));
            if (teams.size() <= 1 && allAwayInGrace()) return; // 1.6.9: 남은 팀이 모두 끊김 유예 중이면 돌아오거나 시간이 다 될 때까지 판정을 미룸
            if (teams.size() <= 1) { // 1.6.3: 이긴 팀은 먼저 탈락한 팀원까지 우승으로
                List<UUID> win = new ArrayList<>();
                Integer wt = alive.isEmpty() ? null : team.get(alive.iterator().next());
                if (wt != null) for (UUID id : participants) if (wt.equals(team.get(id))) win.add(id);
                finish(win);
            }
        } else if (alive.size() <= 1 && !allAwayInGrace()) finish(new ArrayList<>(alive)); // 1.6.9: 남은 한 명이 끊김 유예 중이면 판정을 미룸 (돌아오면 우승, 안 돌아오면 우승자 없음)
    }

    /** 1.6.9: 살아 있는 사람이 모두 끊김 유예 중인지 (접속 중인 생존자가 없음) */
    private boolean allAwayInGrace() {
        if (alive.isEmpty()) return false;
        for (UUID id : alive) if (!away.contains(id) || !graceUntil.containsKey(id)) return false;
        return true;
    }

    // ===================== 종료 =====================

    private void finish(List<UUID> winners) {
        winHold.clear();
        cancelTasks();
        boolean drawn = state == State.PREP || state == State.BATTLE; // 1.6.5: 능력 추첨이 끝나기 전에 끝난 판은 기록하지 않음
        state = State.ENDING;
        long sec = state == State.ENDING && startMillis > 0 ? (System.currentTimeMillis() - startMillis) / 1000 : 0;
        String teamSum = teamMode ? teamTotals() : null; // 1.6.4: 팀별 킬·어시스트 합계
        if (winners.isEmpty()) {
            Msg.all("§e게임이 끝났어요. 우승자 없음.");
            if (teamSum != null) Bukkit.broadcastMessage(teamSum);
        } else {
            List<String> wn = new ArrayList<>();
            for (UUID w : winners) wn.add(names.get(w));
            String who = String.join(", ", wn);
            Integer t = teamMode ? team.get(winners.get(0)) : null;
            String title = t != null ? TEAM_COLORS[t] + gameTeamNames[t] + "팀 우승!" : "§6" + who + " 우승!";
            Msg.titleAll("§l" + title, "§f축하합니다!");
            Bukkit.broadcastMessage("§6━━━━━━━━━━━━━━━━━━━━━━━━");
            // 1.0.3: 개인전 "축하합니다! N님! 최후의 승리! 능력: 능력(등급 Rank)" + "N님 전적: N 킬 · N 어시스트". 팀전은 팀 줄 다음에 팀원마다 두 줄
            if (t != null) Bukkit.broadcastMessage("  §e§l축하합니다! " + TEAM_COLORS[t] + "§l" + gameTeamNames[t] + "팀§e! 최후의 승리!");
            for (UUID w : winners) {
                Player p = Bukkit.getPlayer(w);
                Ability a = p != null ? plugin.abilities().of(p) : null;
                String ab = a != null ? "능력: §b" + a.name() + "§e(" + a.rankText() + "§e)" : "능력: §7?";
                if (t != null && !alive.contains(w)) { // 1.6.3: 팀전은 먼저 탈락한 팀원도 함께 보여 줌
                    String ln = lastAbility.get(w);
                    Bukkit.broadcastMessage("  §7" + names.get(w) + "님 (탈락) 능력: " + (ln != null ? ln : "?") + " · " + kills.getOrDefault(w, 0) + " 킬 · " + assists.getOrDefault(w, 0) + " 어시스트");
                    continue;
                }
                if (t == null) Bukkit.broadcastMessage("  §e§l축하합니다! §a" + names.get(w) + "§e님! 최후의 승리! " + ab);
                else Bukkit.broadcastMessage("  §a" + names.get(w) + "§e님! " + ab);
                Bukkit.broadcastMessage("  §a" + names.get(w) + "§e님 전적: " + kills.getOrDefault(w, 0) + " 킬 · " + assists.getOrDefault(w, 0) + " 어시스트");
            }
            if (teamSum != null) Bukkit.broadcastMessage(teamSum);
            Bukkit.broadcastMessage("§6━━━━━━━━━━━━━━━━━━━━━━━━");
            for (UUID w : winners) {
                Player p = Bukkit.getPlayer(w);
                if (p != null && alive.contains(w)) firework(p.getLocation());
            }
        }
        if (!practice && !drawn) Msg.all("§7능력 추첨이 끝나기 전에 끝난 게임이라 기록은 남기지 않아요.");
        if (!practice && drawn) {
            Map<UUID, String> abNames = new HashMap<>();
            for (UUID id : participants) {
                Player p = Bukkit.getPlayer(id);
                Ability a = p != null ? plugin.abilities().of(p) : null;
                if (a != null) abNames.put(id, a.name());
            }
            abNames.putAll(lastAbility);
            plugin.records().saveMatch(teamMode ? "팀전" : "개인전", names, kills, abNames, winners, sec);
            plugin.records().addAssists(assists);
            plugin.records().saveMatchFile(teamMode ? "팀전" : "개인전", matchRows(winners, abNames), sec); // 1.6.4: 판마다 파일
        }
        Msg.all("§e5초 뒤 맵과 플레이어를 원래대로 되돌립니다.");
        tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> cleanup(false), 100L));
    }

    /** 1.6.4: 팀전 결과의 팀별 킬·어시스트 합계 한 줄 */
    private String teamTotals() {
        Map<Integer, int[]> sum = new TreeMap<>();
        for (UUID id : participants) {
            Integer t = team.get(id);
            if (t == null) continue;
            int[] v = sum.computeIfAbsent(t, k -> new int[2]);
            v[0] += kills.getOrDefault(id, 0); v[1] += assists.getOrDefault(id, 0);
        }
        if (sum.isEmpty()) return null;
        List<String> parts = new ArrayList<>();
        for (Map.Entry<Integer, int[]> e : sum.entrySet())
            parts.add(TEAM_COLORS[e.getKey()] + gameTeamNames[e.getKey()] + "팀 §f" + e.getValue()[0] + " 킬 · " + e.getValue()[1] + " 어시스트");
        return "  §e팀별 합계: " + String.join(" §7| ", parts);
    }

    /** 1.6.4: 경기 파일 줄. 순위 = 1 + 나보다 오래 버틴 사람 수 (우승자는 1, 팀전은 먼저 탈락한 팀원도 1) */
    private List<RecordManager.Row> matchRows(List<UUID> winners, Map<UUID, String> abNames) {
        long end = System.currentTimeMillis();
        Map<UUID, Long> lasted = new HashMap<>();
        for (UUID id : participants) lasted.put(id, winners.contains(id) || alive.contains(id) ? Long.MAX_VALUE : diedAt.getOrDefault(id, startMillis));
        List<RecordManager.Row> rows = new ArrayList<>();
        for (UUID id : participants) {
            long mine = lasted.get(id);
            int rank = 1;
            for (long o : lasted.values()) if (o > mine) rank++;
            long until = mine == Long.MAX_VALUE ? end : mine;
            long sec = startMillis > 0 ? Math.max(0, (until - startMillis) / 1000) : 0;
            String an = abNames.get(id);
            Ability a = an == null ? null : plugin.abilities().find(org.bukkit.ChatColor.stripColor(an));
            Integer t = teamMode ? team.get(id) : null;
            rows.add(new RecordManager.Row(names.getOrDefault(id, "?"), a == null ? null : a.id, a == null ? (an == null ? "?" : org.bukkit.ChatColor.stripColor(an)) : org.bukkit.ChatColor.stripColor(a.name()),
                    a == null ? "?" : a.grade.name(), t == null ? null : gameTeamNames[t], kills.getOrDefault(id, 0), assists.getOrDefault(id, 0), rank, sec, winners.contains(id)));
        }
        return rows;
    }

    /** 1.6.4: 게임이 끝나고 맵·플레이어를 되돌리는 중 */
    public boolean restoring() { return cleaning && state != State.IDLE; }

    /** 탈락자 능력 이름 기록용 (탈락 시 능력이 회수되므로 미리 기억) */
    private final Map<UUID, String> lastAbility = new HashMap<>();
    public void rememberAbility(Player p) {
        Ability a = plugin.abilities().of(p);
        if (a != null) lastAbility.put(p.getUniqueId(), a.name());
    }

    /** 관리자용: "플레이어 - 능력 이름" 줄. 게임 중이면 참가자 전원(탈락 표시), 게임 밖에서 받은 사람도 포함 */
    public List<String> abilityOwners() {
        List<String> lines = new ArrayList<>();
        Map<UUID, Ability> owners = plugin.abilities().owners();
        Set<UUID> shown = new HashSet<>();
        if (running()) for (Map.Entry<UUID, String> e : names.entrySet()) {
            UUID id = e.getKey();
            shown.add(id);
            Ability a = owners.get(id);
            String ability = a != null ? a.name() : lastAbility.getOrDefault(id, "추첨 전");
            if (!alive.contains(id) && plugin.getConfig().getBoolean("탈락자숨김", true)) continue; // /ya alisthide
            Ability shown2 = a != null ? a : plugin.abilities().find(org.bukkit.ChatColor.stripColor(ability)); // 탈락하면 능력이 없어져 이름으로 찾음
            lines.add("§e" + e.getValue() + " §7- §b" + ability + (shown2 != null ? " §7| " + shown2.rankText() : "") + (alive.contains(id) ? "" : " §c(탈락)"));
        }
        for (Map.Entry<UUID, Ability> e : owners.entrySet()) {
            if (shown.contains(e.getKey())) continue;
            String n = Bukkit.getOfflinePlayer(e.getKey()).getName();
            lines.add("§e" + (n != null ? n : "?") + " §7- §b" + e.getValue().name() + " §7| " + e.getValue().rankText());
        }
        for (int i = 0; i < lines.size(); i++) lines.set(i, "§f" + (i + 1) + ". " + lines.get(i));
        return lines;
    }

    /** 강제 종료 */
    public void stop(CommandSender sender) {
        if (!running()) { Msg.send(sender, "§7진행 중인 게임이 없어요."); return; }
        if (cleaning) { Msg.send(sender, "§7이미 맵과 플레이어를 되돌리는 중이에요."); return; } // 1.6.3: 되돌리는 중에 또 멈추면 두 번 되돌리던 문제
        Msg.all((sender instanceof Player sp ? "§7" + sp.getName() + "§c" : "§c관리자") + "가 게임을 종료했어요. 맵과 플레이어를 되돌립니다."); // 1.1.1: 입력한 플레이어 닉네임(회색), 콘솔은 관리자
        if (!eliminationOn() && !practice && (state == State.PREP || state == State.BATTLE)) saveNoOutcome(); // 1.6.6: 탈락을 끈 판은 끝낼 때 킬 순으로 기록
        cancelTasks();
        state = State.ENDING;
        cleanup();
    }

    /** 1.6.6: 탈락을 끈 판의 기록. 우승은 없음 (승패 없음), 순위 = 킬 많은 순 → 어시스트 많은 순 → 죽은 횟수 적은 순 */
    private void saveNoOutcome() {
        long sec = startMillis > 0 ? (System.currentTimeMillis() - startMillis) / 1000 : 0;
        Map<UUID, String> abNames = new HashMap<>();
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            Ability a = p != null ? plugin.abilities().of(p) : null;
            if (a != null) abNames.put(id, a.name());
        }
        for (Map.Entry<UUID, String> e : lastAbility.entrySet()) abNames.putIfAbsent(e.getKey(), e.getValue());
        String mode = (teamMode ? "팀전" : "개인전") + " (탈락 끔)";
        Comparator<UUID> order = Comparator.<UUID>comparingInt(id -> -kills.getOrDefault(id, 0))
                .thenComparingInt(id -> -assists.getOrDefault(id, 0)).thenComparingInt(id -> deaths.getOrDefault(id, 0));
        List<RecordManager.Row> rows = new ArrayList<>();
        for (UUID id : participants) {
            int rank = 1;
            for (UUID o : participants) if (order.compare(o, id) < 0) rank++;
            String an = abNames.get(id);
            Ability a = an == null ? null : plugin.abilities().find(org.bukkit.ChatColor.stripColor(an));
            Integer t = teamMode ? team.get(id) : null;
            rows.add(new RecordManager.Row(names.getOrDefault(id, "?"), a == null ? null : a.id, a == null ? (an == null ? "?" : org.bukkit.ChatColor.stripColor(an)) : org.bukkit.ChatColor.stripColor(a.name()),
                    a == null ? "?" : a.grade.name(), t == null ? null : gameTeamNames[t], kills.getOrDefault(id, 0), assists.getOrDefault(id, 0), rank, sec, false, deaths.getOrDefault(id, 0)));
        }
        plugin.records().saveMatch(mode, names, kills, abNames, List.of(), sec, true);
        plugin.records().addAssists(assists);
        plugin.records().saveMatchFile(mode, rows, sec, true);
        Msg.all("§7탈락을 끈 판이라 우승 없이 참가·킬·어시스트만 기록했어요. §8(경기 파일 순위 = 킬 순)");
    }

    /** 서버 종료 중 게임이 진행 중일 때 */
    public void shutdown() {
        if (!running()) return;
        cleanup(true);
    }

    private void cleanup() { cleanup(false); }

    /** 1.6.3: 되돌리기를 시작했는지 */
    private boolean cleaning;
    private void cleanup(boolean now) {
        cleaning = true;
        cancelTasks();
        finalPending = false; finalSafe.clear();
        plugin.rules().deathText(true); // 1.0.1: 게임이 끝나면 마크 기본 사망 문구 다시 보임
        plugin.arena().restoreBorder();
        clearEntities();
        plugin.abilities().clearAll();
        Location spawn = ArenaManager.safeSpawn(world);
        boolean giveBack = plugin.getConfig().getBoolean("경기후.원래인벤토리돌려주기", true), endTp = plugin.getConfig().getBoolean("종료이동", true);
        for (UUID id : participants) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            restorePlayer(p, giveBack);
            if (endTp) p.teleport(ArenaManager.facing(spawn, p));
        }
        for (UUID id : extraSpectators) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.setGameMode(specModes.getOrDefault(id, GameMode.SURVIVAL)); // 1.6.4: 들어오기 전 게임 모드로
            if (endTp) p.teleport(ArenaManager.facing(spawn, p));
        }
        for (Player o : Bukkit.getOnlinePlayers()) for (Player q : Bukkit.getOnlinePlayers()) o.showPlayer(plugin, q);
        removeTeams();
        for (UUID id : participants) if (Bukkit.getPlayer(id) != null) plugin.guard().removePlayer(id); // 끝까지 안 들어온 사람은 다음 접속 때 인벤토리 되돌리고 스폰으로
        for (UUID id : extraSpectators) plugin.guard().removePlayer(id);
        plugin.guard().save();
        participants.clear(); alive.clear(); team.clear(); extraSpectators.clear(); snapshots.clear(); lastAbility.clear(); away.clear(); specModes.clear(); graceUntil.clear();
        startMillis = 0;
        if (now) { plugin.restore().restoreNow(); state = State.IDLE; return; }
        plugin.restore().restore(() -> { // 맵 복원이 끝나야 다음 게임을 시작할 수 있음
            state = State.IDLE;
            Msg.all("§a모두 원래대로 돌아왔어요. 다음 게임은 /ya start");
        });
    }

    /** 이 플러그인이 만든 팀 지우기. 서버가 갑자기 꺼진 뒤 남은 팀은 다음에 켤 때 지움 */
    public void removeTeams() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : new ArrayList<>(sb.getTeams())) if (t.getName().matches("ya_h?\\d+|ya_hide")) t.unregister();
    }

    private void restorePlayer(Player p, boolean giveBack) {
        plugin.shield().end(p);
        kr.yellowbear.yellowability.ability.Attrs.strip(p); // 1.6.8: 능력이 남긴 속성이 있으면 경기 뒤에 모두 지움 (공격 딜레이 없음은 바로 아래에서 다시 걺)
        PlayerSnapshot s = snapshots.get(p.getUniqueId());
        p.setGameMode(s != null && s.mode != null ? s.mode : GameMode.SURVIVAL); // 1.6.4: 경기 전 게임 모드로 (크리에이티브로 들어왔으면 크리에이티브)
        attackDelay(p);
        resetBody(p);
        if (giveBack && s != null) s.apply(p);
        else p.getInventory().clear();
    }

    /** 1.6.6: 경기 중에 새로 생긴 보트·광산 수레·갑옷 거치대·엔드 수정 (끝날 때 지움. 경기 전부터 있던 것은 그대로) */
    private final Set<UUID> spawnedDuring = new HashSet<>();
    public void noteSpawned(Entity e) {
        if (!running() || cleaning || world == null || e.getWorld() != world) return;
        if (e instanceof Boat || e instanceof Minecart || e instanceof ArmorStand || e instanceof EnderCrystal) spawnedDuring.add(e.getUniqueId());
    }

    private void clearEntities() {
        int gone = 0;
        for (UUID id : spawnedDuring) { Entity e = Bukkit.getEntity(id); if (e != null && e.isValid()) { e.eject(); e.remove(); gone++; } }
        spawnedDuring.clear();
        if (gone > 0) plugin.getLogger().info("경기 중에 생긴 보트·수레·거치대·엔드 수정 " + gone + "개를 치웠어요.");
        for (Entity e : world.getEntities()) {
            if (!(e instanceof Item || e instanceof AbstractArrow || e instanceof Fireball || e instanceof ExperienceOrb
                    || e instanceof TNTPrimed || e instanceof FallingBlock || e instanceof ThrownPotion
                    || e instanceof Snowball || e instanceof Egg || e instanceof EnderPearl)) continue;
            if (plugin.arena().inside(e.getLocation())) e.remove();
        }
    }

    private void firework(Location l) {
        Firework fw = l.getWorld().spawn(l, Firework.class);
        FireworkMeta m = fw.getFireworkMeta();
        m.addEffect(FireworkEffect.builder().withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE)
                .with(FireworkEffect.Type.BALL_LARGE).trail(true).build());
        m.setPower(1);
        fw.setFireworkMeta(m);
        fw.setMetadata("ya_safe", new org.bukkit.metadata.FixedMetadataValue(plugin, true));
    }

    // ===================== 접속·퇴장 =====================

    /** 접속이 끊겼지만 살아 있는 것으로 치는 참가자 (무적 시간 중이거나 /ya quitsafe on) */
    private final Set<UUID> away = new HashSet<>();
    public boolean isAway(UUID id) { return away.contains(id); }
    /** 1.6.6: 끊김 유예 중인 사람 → 끝 시각 */
    private final Map<UUID, Long> graceUntil = new HashMap<>();
    public int graceSeconds() { return Math.max(0, Math.min(600, plugin.getConfig().getInt("나가기보호시간", 60))); }
    /** 1.6.6: 끊김 유예 중이면 남은 초, 아니면 -1 */
    public long graceLeft(UUID id) { Long u = graceUntil.get(id); return u == null || !away.contains(id) ? -1 : Math.max(0, (u - System.currentTimeMillis() + 999) / 1000); }
    /** 1.6.6: 스코어보드 팀 줄 조각. 팀마다 "색 이름 생존/전체" (팀전이 아니면 비어 있음) */
    public List<String> teamSummary() {
        if (!teamMode) return List.of();
        TreeMap<Integer, int[]> m = new TreeMap<>();
        for (UUID id : participants) {
            Integer t = team.get(id);
            if (t == null) continue;
            int[] v = m.computeIfAbsent(t, k -> new int[2]);
            v[1]++;
            if (alive.contains(id)) v[0]++;
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<Integer, int[]> e : m.entrySet())
            out.add(TEAM_COLORS[e.getKey()] + gameTeamNames[e.getKey()] + " " + (e.getValue()[0] > 0 ? "§f" : "§8") + e.getValue()[0] + "/" + e.getValue()[1]);
        return out;
    }

    /** 1.6.6: 접속이 끊긴 생존자 수 */
    public int awayCount() { int n = 0; for (UUID id : away) if (alive.contains(id)) n++; return n; }

    /** 1.6.6: 유예 시간이 지나도 돌아오지 않으면 탈락 */
    private void graceOver(UUID id, int no) {
        if (no != matchNo || state != State.BATTLE || !away.contains(id) || !alive.contains(id) || !graceUntil.containsKey(id)) return;
        if (graceUntil.get(id) > System.currentTimeMillis() + 500) return; // 1.6.8: 돌아왔다 다시 나간 사람은 앞 타이머로 일찍 탈락하지 않음 (새 타이머가 따로 있음)
        away.remove(id); graceUntil.remove(id);
        alive.remove(id); diedAt.put(id, System.currentTimeMillis());
        plugin.abilities().clearOffline(id);
        abilityLine(names.get(id), lastAbility.containsKey(id) ? plugin.abilities().find(org.bukkit.ChatColor.stripColor(lastAbility.get(id))) : null);
        Bukkit.broadcastMessage("§c" + names.get(id) + "§f님이 돌아오지 않아 탈락하였습니다. §f(§a남은 인원수: §e" + alive.size() + "명§f)");
        checkWinSoon();
    }

    public void onQuit(Player p) {
        if (!running()) return;
        if (isAlive(p) && (state == State.PREP || (state == State.BATTLE && plugin.getConfig().getBoolean("나가기보호", false)))) {
            away.add(p.getUniqueId());
            rememberAbility(p);
            Msg.all("§7" + p.getName() + " 접속 끊김 §8(탈락 아님, 다시 들어오면 그 자리에서 이어서) §7| 남은 인원 " + alive.size() + "명");
            Bukkit.getScheduler().runTask(plugin, this::checkWin); // 나간 뒤에 접속 중인 사람으로 판정
            return;
        }
        // 1.6.6: 끊김 유예. 전투 중 나가도 정한 초 안에 돌아오면 이어서 (10초 안에 플레이어에게 맞고 나가면 바로 탈락 + 때린 사람 처치)
        Player hitBy = isAlive(p) && state == State.BATTLE ? GameListener.recentHitter(p) : null;
        if (hitBy != null && !isParticipant(hitBy)) hitBy = null;
        int grace = graceSeconds();
        if (isAlive(p) && state == State.BATTLE && grace > 0 && hitBy == null && !practice) {
            UUID id = p.getUniqueId();
            away.add(id);
            graceUntil.put(id, System.currentTimeMillis() + grace * 1000L);
            rememberAbility(p);
            Msg.all("§7" + p.getName() + "님이 나갔습니다. §f" + grace + "초 §7안에 돌아오면 이어서 합니다. §7| 남은 인원 " + alive.size() + "명");
            int no = matchNo;
            tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> graceOver(id, no), grace * 20L));
            return;
        }
        List<Player> help = hitBy != null && isAlive(p) && state != State.ENDING ? GameListener.quitAssists(p, hitBy) : List.of(); // 1.6.8: 싸우다 나감도 어시스트를 셈 (죽었을 때와 같게)
        for (Player q : help) addAssist(q.getUniqueId());
        if (hitBy != null && plugin.getConfig().getBoolean("킬로그", true))
            Bukkit.broadcastMessage("§a" + hitBy.getName() + "§f님이 §c" + p.getName() + "§f님과의 전투에서 승리하였습니다. §7(싸우다 나감)" + (help.isEmpty() ? "" : " §f(어시스트: " + String.join(", ", help.stream().map(Player::getName).toList()) + ")"));
        boolean fell = isAlive(p) && state != State.ENDING;
        if (fell && hitBy != null) kr.yellowbear.yellowability.ability.Fx.noteDeath(p); // 1.6.9: 구울·시체 폭발 등은 나간 자리를 죽은 자리로
        if (fell) eliminate(p, hitBy, true); // 1.6.3: 끝난 뒤 5초 사이에 나간 우승자를 탈락이라고 알리지 않음
        if (fell && hitBy != null) { // 1.6.9: 싸우다 나감도 평소 처치처럼 처치 효과 (현상금 사냥꾼·대장장이·흡수 등). 나간 사람의 죽을 때 능력은 발동하지 않음
            if (plugin.abilities().find("freyja") instanceof kr.yellowbear.yellowability.ability.Freyja fr) fr.died(p);
            if (AbilityListener.get() != null) AbilityListener.get().killed(hitBy, p);
        }
        if (isParticipant(p)) {
            restorePlayer(p, plugin.getConfig().getBoolean("경기후.원래인벤토리돌려주기", true));
            p.teleport(ArenaManager.safeSpawn(world));
        } else if (extraSpectators.remove(p.getUniqueId())) { // 관전하다 나가면 들어오기 전 게임 모드로
            p.setGameMode(specModes.getOrDefault(p.getUniqueId(), GameMode.SURVIVAL));
            specModes.remove(p.getUniqueId());
            p.teleport(ArenaManager.safeSpawn(world));
            plugin.guard().removePlayer(p.getUniqueId());
            plugin.guard().save();
        }
    }

    public void onJoin(Player p) {
        if (p.getScoreboardTags().contains(kr.yellowbear.yellowability.ability.Freezer.ICE_TAG) && !kr.yellowbear.yellowability.ability.Freezer.iced(p.getUniqueId())) { // 1.3.1: 빙결 무중력이 남은 채 나갔던 사람
            p.removeScoreboardTag(kr.yellowbear.yellowability.ability.Freezer.ICE_TAG);
            p.setGravity(true);
        }
        graceUntil.remove(p.getUniqueId()); // 1.6.6
        if (away.remove(p.getUniqueId()) && running() && isAlive(p)) { // 나갔던 자리·인벤토리·능력·쿨타임 그대로
            p.setGameMode(GameMode.SURVIVAL);
            p.setFlying(false); p.setAllowFlight(false); // 1.3.1: 헤르메스 비행 중 나갔다 오면 비행이 남던 것
            for (Player q : Bukkit.getOnlinePlayers()) if (q != p) { q.showPlayer(plugin, p); p.showPlayer(plugin, q); } // 1.3.1: 허수아비 숨김이 남던 것
            Msg.all("§a" + p.getName() + " 다시 접속 §7- 이어서 게임해요.");
            checkWinSoon(); // 1.6.9: 끊김 유예 중이라 미뤄 둔 승패 판정
            return;
        }
        boolean wasTrial = plugin.guard().isTrial(p.getUniqueId()); // 1.6.8
        if (!isParticipant(p) && plugin.guard().giveBack(p))
            Msg.send(p, wasTrial ? "§a능력을 써 보던 중에 서버가 꺼져서, 써 보기 전 인벤토리·레벨·게임 모드를 돌려줬어요." : "§a지난 경기가 갑자기 끊겨서, 경기 전 인벤토리를 돌려줬어요.");
        if (!running() || state == State.ENDING) return;
        if (isAlive(p)) return;
        if (excluded.contains(p.getUniqueId()) && !isParticipant(p)) return;
        if (!isParticipant(p)) {
            extraSpectators.add(p.getUniqueId());
            specModes.put(p.getUniqueId(), p.getGameMode()); // 1.6.4
            new PlayerSnapshot(p).keep(plugin.guard(), p.getUniqueId());
            plugin.guard().save();
        }
        p.setGameMode(GameMode.SPECTATOR);
        if (plugin.arena().center() != null) p.teleport(plugin.arena().center());
        Msg.send(p, "§7게임이 진행 중이라 관전 모드로 들어왔어요.");
    }

    // ===================== 기타 =====================

    public boolean isOb(Player p) { return excluded.contains(p.getUniqueId()); }
    /** 추첨 중이고 아직 확정하지 않았는지 */
    public boolean undecided(Player p) { return state == State.DRAW && isParticipant(p) && !confirmed.contains(p.getUniqueId()); }
    public int rerollsLeft(Player p) { return rerolls.getOrDefault(p.getUniqueId(), 0); }

    /** 관전 켜기/끄기. 켜졌으면 true */
    public boolean toggleOb(Player p) {
        if (excluded.remove(p.getUniqueId())) return false;
        excluded.add(p.getUniqueId());
        return true;
    }

    public void info(CommandSender s) {
        if (!running()) { Msg.send(s, "§7진행 중인 게임이 없어요."); return; }
        if (restoring()) { Msg.send(s, "§f단계: §e되돌리는 중 " + Math.max(0, plugin.restore().progress()) + "% §7(게임이 끝나 맵과 플레이어를 원래대로 되돌리고 있어요. 끝나면 /ya start)"); return; } // 1.6.4
        StringBuilder sb = new StringBuilder();
        for (UUID id : alive) sb.append(names.get(id)).append(away.contains(id) ? "(접속 끊김)" : "").append(" ");
        Msg.send(s, "§f단계: §e" + MenuGui.stateKo(state) + " §f모드: §e" + (teamMode ? "팀전" : "개인전") + " §f생존: §e" + alive.size()
                + "명 §7" + sb.toString().trim());
        Msg.send(s, "§f자기장 기준: §e" + plugin.arena().baseText(world));
    }

    public Collection<UUID> teammates(Player p) {
        List<UUID> l = new ArrayList<>();
        Integer t = team.get(p.getUniqueId());
        if (t == null) return l;
        for (Map.Entry<UUID, Integer> e : team.entrySet()) if (e.getValue().equals(t)) l.add(e.getKey());
        return l;
    }

    public ChatColor teamColor(Player p) {
        Integer t = team.get(p.getUniqueId());
        return t == null ? ChatColor.WHITE : TEAM_COLORS[t];
    }

    private void cancelTasks() { tasks.forEach(BukkitTask::cancel); tasks.clear(); }

    /** 경기 전 플레이어 상태 (경기 후 되돌리기) */
    private static final class PlayerSnapshot {
        final ItemStack[] contents, armor; final ItemStack offhand;
        final int level; final float exp; final GameMode mode;
        PlayerSnapshot(Player p) { this(p, null); }
        /** 1.6.5: mode 가 있으면 지금 모드 대신 그 모드를 경기 전 모드로 (관전자로 있다가 /ya join 된 사람) */
        PlayerSnapshot(Player p, GameMode was) {
            YellowAbility.get().shield().end(p); // 잠깐 생긴 방패가 아니라 원래 물건을 적음
            PlayerInventory i = p.getInventory();
            contents = clone(i.getStorageContents()); armor = clone(i.getArmorContents());
            offhand = i.getItemInOffHand() == null ? null : i.getItemInOffHand().clone();
            level = p.getLevel(); exp = p.getExp(); mode = was != null ? was : p.getGameMode();
        }
        void keep(CrashGuard g, UUID id) { g.putPlayer(id, contents, armor, offhand, level, exp, mode); }
        void apply(Player p) {
            PlayerInventory i = p.getInventory();
            i.clear();
            i.setStorageContents(clone(contents)); i.setArmorContents(clone(armor)); i.setItemInOffHand(offhand);
            p.setLevel(level); p.setExp(exp);
        }
        static ItemStack[] clone(ItemStack[] a) {
            ItemStack[] r = new ItemStack[a.length];
            for (int k = 0; k < a.length; k++) r[k] = a[k] == null ? null : a[k].clone();
            return r;
        }
    }
}
