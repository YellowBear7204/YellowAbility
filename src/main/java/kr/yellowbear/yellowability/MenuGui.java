package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import kr.yellowbear.yellowability.ability.Grade;
import kr.yellowbear.yellowability.ability.Kind;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.function.Consumer;

/**
 * /ya menu: 모든 명령어를 누를 수 있는 상자 화면.
 * 버튼은 기존 명령어를 그대로 실행함(performCommand). 새 명령어를 만들면 여기에도 버튼을 하나 추가하면 됨
 */
public class MenuGui implements Listener {
    private static final int PER_PAGE = 45; // 목록 화면: 위 5줄이 내용, 맨 아랫줄이 쪽 넘기기
    private final YellowAbility plugin;
    public MenuGui(YellowAbility plugin) { this.plugin = plugin; }

    /** 우리 화면이라는 표시 + 칸마다 할 일 */
    private static final class Screen implements InventoryHolder {
        Inventory inv;
        boolean admin; // 1.6.1: 관리자 화면 (누를 때마다 권한을 다시 확인)
        final Map<Integer, Consumer<ClickType>> act = new HashMap<>();
        @Override public Inventory getInventory() { return inv; }
    }

    private static boolean admin(Player p) { return p.hasPermission("yellowability.admin"); }

    /** 1.6.1: 관리자가 아니면 막고 창을 닫음 */
    private static void deny(Player p) { p.closeInventory(); Msg.send(p, "§c관리자(OP)만 쓸 수 있어요."); }

    /** 1.6.1: 관리자 화면. 관리자가 아니면 null (화면을 열지 않음) */
    private Screen adm(Player p, String title) {
        if (!admin(p)) { deny(p); return null; }
        Screen s = screen(title); s.admin = true; return s;
    }

    /** 1.6.1: 게임 단계 한글 */
    static String stateKo(GameManager.State st) {
        return switch (st) {
            case IDLE -> "대기 중";
            case LOADING -> "준비 중";
            case DRAW -> "추첨 중";
            case PREP -> "준비(무적) 중";
            case BATTLE -> "전투 중";
            case ENDING -> "종료";
        };
    }

    /** 1.6.4: 되돌리는 중까지 구분 */
    static String stateKo(GameManager g) { if (!g.restoring()) return stateKo(g.state()); int pc = YellowAbility.get().restore().progress(); return "되돌리는 중 " + Math.max(0, pc) + "%"; } // 1.6.6: 진행률

    /** 쪽이 2개 이상일 때만 " (1/3)" */
    private static String pageText(int now, int pages) { return pages > 1 ? " (" + (now + 1) + "/" + pages + ")" : ""; }

    // ---------- 화면들 ----------
    public void openMain(Player p) {
        if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) { specChat(p); return; } // 1.2.1: 관전자는 창 클릭이 서버에 오지 않아서 채팅 버튼으로
        GameManager g = plugin.game();
        Screen s = screen("YellowAbility 메뉴");
        Ability mine = plugin.abilities().of(p);
        // 1.0.3: 줄마다 주제 (맨 왼쪽 색 유리 = 줄 이름). 모두가 쓰는 버튼은 위, 관리자 설정은 아래
        // 1.4.0: 맨 윗줄 가운데에 지금 상황 요약
        put(s, 4, Material.NAME_TAG, "§6§lYellowAbility §7" + plugin.getDescription().getVersion(), null, "§f게임: " + (g.running() ? "§a진행 중 §7(" + stateKo(g) + ")" : "§7쉬는 중"), "§f접속: §e" + Bukkit.getOnlinePlayers().size() + "명", "§f능력: §e" + plugin.abilities().all().size() + "개 §7(금지 " + plugin.abilities().banned().size() + "개)");
        label(s, 9, "내 능력");
        put(s, 10, Material.NETHER_STAR, "§e내 능력" + (mine != null ? " §f: " + mine.name() : ""), c -> say(p, "ya help"), "지금 내 능력 설명을 다시 봐요.", mine == null ? "§7지금은 가진 능력이 없어요." : null, "§8명령어: /ya help · /ya 도움말");
        if (mine instanceof kr.yellowbear.yellowability.ability.Absorber) put(s, 11, Material.DRAGON_BREATH, "§d흡수한 능력", c -> say(p, "ya absorb"), "처치해서 흡수한 액티브 1개와 패시브 목록을 봐요.", "§8명령어: /ya absorb · /ya 흡수");
        if (g.undecided(p)) {
            put(s, 12, Material.LIME_CONCRETE, "§a능력 확정", c -> say(p, "ya yes"), "추첨된 능력으로 정해요.", "§8명령어: /ya yes");
            put(s, 13, Material.RED_CONCRETE, "§c재추첨", c -> say(p, "ya no"), "능력을 다시 뽑아요. 결과는 자동으로 확정돼요.", "§7남은 기회 " + g.rerollsLeft(p) + "회", "§8명령어: /ya no");
        }
        if (plugin.tryMode().trying(p)) put(s, 12, Material.BARRIER, "§c써 보기 끝", c -> { run(p, "ya try off"); openMain(p); }, // 1.6.6: 써 보는 중일 때만
                "능력 써 보기를 끝내고 원래 능력·인벤토리·게임 모드로 돌아가요.", "§7써 보는 동안 바뀐 블록도 되돌려요.", "§e클릭: 끝내기", "§8명령어: /ya try off · /ya 써보기 끄기");
        boolean ob = g.isOb(p);
        if (admin(p)) put(s, 14, ob ? Material.ENDER_EYE : Material.ENDER_PEARL, "§e다음 게임 불참: " + (ob ? "§a[켜짐]" : "§c[꺼짐]"), c -> { run(p, "ya ob"); openMain(p); },
                ob ? "다음 게임 추첨에서 빠져요." : "다음 게임에 참가해요.", "§e클릭: 바꾸기", "§8명령어: /ya ob · /ya 불참");
        label(s, 18, "정보");
        put(s, 19, Material.CLOCK, "§f게임 상태", c -> say(p, "ya status"), "지금 단계와 생존자를 봐요.", "§8명령어: /ya status · /ya 상태");
        put(s, 20, Material.PAPER, "§f내 기록", c -> say(p, "ya stats"), "참가·우승·킬·어시스트, 많이 쓴 능력을 봐요.", "§8명령어: /ya stats · /ya 기록");
        put(s, 25, Material.KNOWLEDGE_BOOK, "§f능력 통계", c -> openAbilityStats(p, 0), "능력별 판 수·우승·우승률·평균 킬·평균 순위·평균 상위 %를 봐요.", "§7기본은 우승률 높은 순 (안에서 정렬을 바꿀 수 있어요). 우승·킬은 1.3.1부터 쌓여요.", "§e클릭: 통계 열기", "§8명령어: /ya stats ability · /ya 능력통계");
        put(s, 21, Material.GOLD_INGOT, "§f우승 순위", c -> say(p, "ya top"), "우승을 많이 한 10명을 봐요.", "§8명령어: /ya top · /ya 순위");
        put(s, 22, Material.DIAMOND_SWORD, "§f킬 순위", c -> say(p, "ya killtop"), "킬을 많이 한 10명과 내 순위를 봐요.", "§7킬이 같으면 어시스트 많은 순", "§8명령어: /ya killtop · /ya 킬순위");
        put(s, 23, Material.ENCHANTED_BOOK, "§f능력 목록 (" + plugin.abilities().all().size() + "개)", c -> openList(p, View.of(Mode.LIST, null)), "모든 능력을 등급별로 봐요.", "등급·종류로 고르고 이름으로 찾을 수 있어요.", "§e클릭: 목록 열기", "§8명령어: /ya info · /ya 정보");
        put(s, 24, Material.BOOK, "§f명령어 도움말", c -> openHelp(p), "쪽을 골라 모든 명령어를 봐요.", "§e클릭: 쪽 고르기", "§8명령어: /ya commands · /ya 명령어");
        if (admin(p)) { // 관리자 설정은 주제별 화면으로
            // 1.3.1: 첫 화면에서 바로 시작·종료 (상황에 따라 바뀜)
            label(s, 27, "§c게임");
            if (g.restoring()) put(s, 28, Material.GRAY_DYE, "§7되돌리는 중", null, "게임이 끝나 맵과 플레이어를 되돌리고 있어요.", "§7끝나면 시작할 수 있어요."); // 1.6.5
            else if (g.running()) put(s, 28, Material.RED_CONCRETE, "§c게임 종료", c -> confirm(p, "게임 종료", "진행 중인 게임을 멈추고 맵과 플레이어를 되돌려요.", "ya stop", this::openMain), "진행 중인 게임을 멈춰요.", "§7한 번 더 물어봐요.", "§8명령어: /ya stop · /ya 종료");
            else put(s, 28, Material.IRON_SWORD, "§a게임 시작", c -> say(p, c.isRightClick() ? "ya start team" : "ya start solo"), "§e좌클릭: 개인전 시작", "§e우클릭: 팀전 시작 §7(3명부터)", "§8명령어: /ya start solo|team · /ya 시작 개인전|팀전");
            boolean draw = g.state() == GameManager.State.DRAW, prep = g.state() == GameManager.State.PREP;
            if (draw || prep) put(s, 29, draw ? Material.LIME_CONCRETE : Material.FEATHER, "§a스킵 " + (draw ? "(모두 능력 확정)" : "(무적 끝내기)"), c -> { say(p, "ya skip"); }, draw ? "아직 확정하지 않은 사람의 능력을 모두 확정해요." : "남은 무적 시간을 바로 끝내고 전투를 시작해요.", "§8명령어: /ya skip · /ya 스킵");
            label(s, 36, "§c관리자 설정");
            put(s, 37, Material.IRON_SWORD, "§a게임 진행", c -> openGame(p), "시작·종료, 스킵, 티피올, 탈락·무적·확정 시간·무장 규칙,", "팀 인원·팀 지정, 능력 주기, 참가 제외");
            put(s, 38, Material.GOLDEN_SWORD, "§a전투", c -> openCombat(p), "Minecraft 1.8 방식, 내구도 무한, 우클릭 방패");
            put(s, 39, Material.GRASS_BLOCK, "§a경기장·위치", c -> openArena(p), "경기장 범위·꼭짓점·저장, 시작 위치, 스폰");
            put(s, 40, Material.BLAZE_POWDER, "§a자기장·최종 장소", c -> openZone(p), "자기장 켜기/끄기, 자기장 레벨,", "최종 장소·모이는 인원·최종 구역 크기");
            put(s, 41, Material.COMPASS, "§a표시·알림", c -> openShow(p), "좌표 알림, 탈락자 숨김, 스코어보드, 킬 로그");
            put(s, 42, Material.SUNFLOWER, "§a월드·기타", c -> openWorld(p), "몹 막기, 배고픔 고정, 자연 회복, 인벤토리 세이브,", "시간·날씨 고정, 설정 다시 읽기");
            put(s, 46, Material.STRUCTURE_VOID, "§c능력 금지 관리", c -> openList(p, View.of(Mode.BAN, null)), "추첨에 나오지 않게 할 능력을 골라요.", "§7금지 " + plugin.abilities().banned().size() + "개 / 추첨에 쓰는 능력 " + plugin.abilities().enabled().size() + "개", "§8명령어: /ya ban <능력> · /ya unban <능력> · /ya banlist");
            put(s, 47, Material.WRITABLE_BOOK, "§a규칙 묶음", c -> openPresets(p), "지금 게임 규칙을 이름으로 저장하고 불러와요.", "§7경기장·위치·금지 목록·기록은 빼요.", "§8명령어: /ya preset save|load|delete <이름> · /ya 규칙 …");
            put(s, 51, Material.TNT, "§c기록 초기화", c -> openRecords(p, 0), "한 사람 기록 또는 모든 기록(우승·킬 순위)을 지워요.", "§7지우기 전에 한 번 더 묻고, backups 폴더에 백업해요.", "§8명령어: /ya stats reset <닉>|all");
            label(s, 45, "§c관리 도구"); // 1.4.0: 금지·규칙 묶음·NPC·기록은 맨 아랫줄
            boolean mf = plugin.getConfig().getBoolean("경기파일.사용", true);
            sw(s, p, 52, "경기 파일 기록", "stats file", mf, true, "판마다 능력·등급·킬·어시스트·순위·생존 시간을 파일로 남겨요 (밸런스를 볼 근거). plugins/YellowAbility/경기기록, 최대 " + plugin.records().matchFileMax() + "개", this::openMain); // 1.6.5: 48 은 다른 화면에서 뒤로라 52 로, 켜기/끄기 버튼 모양으로
            int npcs = plugin.npc() == null ? 0 : plugin.npc().list().size();
            put(s, 50, Material.ARMOR_STAND, "§a시험용 NPC", c -> openNpc(p), "능력을 시험할 움직이지 않는 NPC 를", "소환하고 갑옷을 입히거나 지워요.", "§7지금 " + npcs + "개 · 게임을 시작하면 모두 사라져요.", "§e클릭: 열기", "§8명령어: /ya npc · /ya 엔피시");
        }
        put(s, 49, Material.BARRIER, "§f닫기", c -> p.closeInventory());
        show(p, s);
    }

    private void openGame(Player p) {
        GameManager g = plugin.game();
        Screen s = adm(p, "관리자 - 게임 진행"); if (s == null) return;
        // 1줄: 진행 (상황에 따라 누를 수 없는 버튼은 회색)
        label(s, 9, "진행");
        String busy = g.restoring() ? "§7맵과 플레이어를 되돌리는 중이에요. 끝나면 시작할 수 있어요." : g.running() ? "§c지금 게임 중이라 시작할 수 없어요. (먼저 게임 종료)" : null; // 1.6.5: 되돌리는 중 안내
        // 1.3.1: 회색(지금 쓸 수 없음) 버튼은 눌러도 아무 일도 안 함
        boolean run = g.running();
        put(s, 10, run ? Material.GRAY_DYE : Material.IRON_SWORD, (run ? "§7" : "§a") + "개인전 시작", run ? null : c -> say(p, "ya start solo"), "모두가 서로 싸우는 게임을 시작해요.", busy, "§8명령어: /ya start solo · /ya 시작 개인전");
        put(s, 11, run ? Material.GRAY_DYE : Material.DIAMOND_SWORD, (run ? "§7" : "§a") + "팀전 시작", run ? null : c -> say(p, "ya start team"), "3명부터 할 수 있어요.", busy, "§8명령어: /ya start team · /ya 시작 팀전");
        boolean draw = g.state() == GameManager.State.DRAW, prep = g.state() == GameManager.State.PREP;
        put(s, 12, draw ? Material.LIME_CONCRETE : prep ? Material.FEATHER : Material.GRAY_DYE, (draw || prep ? "§a" : "§7") + "스킵" + (draw ? " (모두 능력 확정)" : prep ? " (무적 끝내기)" : ""), draw || prep ? c -> { run(p, "ya skip"); openGame(p); } : null,
                "추첨 중이면 아직 확정하지 않은 사람의 능력을 모두 확정하고, 무적 시간이면 무적을 끝내고 전투를 시작해요.", draw || prep ? null : "§7지금은 추첨·무적 시간이 아니에요.", "§8명령어: /ya skip · /ya 스킵");
        put(s, 14, Material.ENDER_PEARL, "§a티피올", c -> { if (g.running()) confirm(p, "티피올", "게임 중이에요. 접속한 모두를 내 위치로 옮겨요.", "ya tpall confirm", this::openGame); else say(p, "ya tpall"); }, "접속한 모두(관전자 포함)를 내 위치로 옮겨요.", "§7게임 중이면 한 번 더 물어봐요.", "§8명령어: /ya tpall");
        boolean stopOk = run && !g.restoring(); // 1.6.5: 되돌리는 중에는 종료 버튼 회색
        put(s, 16, stopOk ? Material.RED_CONCRETE : Material.GRAY_DYE, (stopOk ? "§c" : "§7") + "게임 종료", stopOk ? c -> confirm(p, "게임 종료", "진행 중인 게임을 멈추고 맵과 플레이어를 되돌려요.", "ya stop", this::openGame) : null, "진행 중인 게임을 멈춰요.", stopOk ? "§7한 번 더 물어봐요." : run ? "§7이미 맵과 플레이어를 되돌리는 중이에요." : "§7지금은 진행 중인 게임이 없어요.", "§8명령어: /ya stop · /ya 종료");
        // 2줄: 규칙·시간 (다음 게임부터). 1.2.1: 능력 확정 대기 시간 추가, 시작·종료 때 줄을 따로 나눔
        label(s, 18, "규칙·시간");
        sw(s, p, 19, "탈락 시스템", "elimination", g.eliminationOn(), true, "끄면 죽어도 관전자가 되지 않고 부활해요 (자기장이 줄었으면 자기장 안 무작위). 인벤세이브가 아니면 능력 아이템만 다시 받아요. 승패 없이 게임 종료로만 끝나요.", this::openGame);
        // 1.3.1: 켜기/끄기와 초를 버튼 하나로 (0 = 끔)
        int safe = plugin.getConfig().getBoolean("무적사용", true) ? GameManager.safeSeconds(plugin.getConfig()) : 0;
        secs(s, 20, Material.CLOCK, "무적 시간", safe, v -> run(p, "ya safe " + v), () -> openGame(p), "시작 뒤 이 시간 동안 피해를 받지 않아요. 0 이면 준비 시간 없이 바로 싸워요.", "다음 게임부터 적용돼요.", "§8명령어: /ya safe <초|0> · /ya 무적 <초|0>");
        int cw = GameManager.confirmWait(plugin);
        int rr = plugin.getConfig().getInt("추첨.재추첨횟수", 1);
        num(s, 22, Material.RED_CONCRETE, "재추첨 횟수", rr, "번", 1, 1, 0, v -> run(p, "ya reroll " + Math.min(10, v)), () -> openGame(p), "한 사람이 재추첨할 수 있는 횟수예요. 0 이면 재추첨 없음. 0~10, 기본 1.", "§8명령어: /ya reroll <수> · /ya 재추첨횟수 <수>");
        sw(s, p, 23, "능력 중복 허용", "duplicate", plugin.getConfig().getBoolean("추첨.중복허용", false), false, "켜면 여러 사람이 같은 능력을 받을 수 있어요. 꺼져 있어도 능력 수보다 인원이 많으면 겹쳐요.", this::openGame);
        num(s, 21, Material.PAPER, "능력 확정 대기 시간", cw, "초", 10, 60, GameManager.CONFIRM_MIN, v -> run(p, "ya confirmtime " + Math.min(GameManager.CONFIRM_MAX, v)), () -> openGame(p),
                "추첨 뒤 이 시간 안에 /ya yes·/ya no 를 안 누르면 자동 확정돼요.", "§f안내는 " + GameManager.remindEvery(cw) + "초마다 (대기 시간 ÷ 6, 최소 5초)", "30~600, 기본 180. 다음 추첨부터 적용돼요.", "§8명령어: /ya confirmtime <초> · /ya 확정시간 <초>");
        // 3줄: 시작·종료 때
        label(s, 27, "시작·종료 때");
        sw(s, p, 28, "기본 무장 주기", "kit", plugin.getConfig().getBoolean("기본무장지급", true), true, "시작할 때 무기와 갑옷을 줘요.", this::openGame);
        sw(s, p, 29, "레벨 주기", "level", plugin.getConfig().getBoolean("레벨지급", false), false, "시작할 때 레벨 " + plugin.getConfig().getInt("시작레벨", 51) + "과 마법 부여 재료를 줘요.", this::openGame);
        quitSafe(s, p, 30); // 1.6.6: 켜기·끄기 + 끊김 유예 시간
        sw(s, p, 31, "종료 때 스폰 이동", "endtp", plugin.getConfig().getBoolean("종료이동", true), true, "게임이 끝나면 모두 스폰으로 옮겨요.", this::openGame);
        // 4줄: 팀·플레이어
        label(s, 36, "팀·플레이어");
        int n = plugin.getConfig().getInt("팀전.팀당최대인원", 2);
        num(s, 37, Material.LEATHER_CHESTPLATE, "팀당 최대 인원", n, "명", 1, 1, 1, v -> run(p, "ya team size " + v), () -> openGame(p), "다음 게임부터 적용돼요.", "§8명령어: /ya team size <수> · /ya 팀 인원 <수>");
        int tc = plugin.getConfig().getInt("팀전.팀개수", 0);
        num(s, 38, Material.WHITE_BANNER, "팀 개수 (0 = 자동)", tc, tc == 0 ? " (자동)" : "개", 1, 1, 0, v -> run(p, "ya team count " + (v < 2 ? (v > tc ? 2 : 0) : Math.min(v, GameManager.maxTeams()))), () -> openGame(p), "0 은 자동: 인원 ÷ 팀당 최대 인원으로 정하고 혼자인 팀이 없게 고르게 나눠요.", "§8명령어: /ya team count <수|auto> · /ya 팀 개수 <수|자동>");
        put(s, 39, Material.RED_BANNER, "§a팀 지정", c -> openTeamPick(p, 0), "팀전에서 플레이어의 팀을 미리 정해요. 정하지 않은 사람은 무작위예요.", "§7팀 " + g.presets().size() + "명 지정됨", "§e클릭: 플레이어 고르기", "§8명령어: /ya team set <닉> <팀> · /ya 팀 설정 <닉> <팀>");
        sw(s, p, 40, "팀전 기본 사용", "team default", plugin.getConfig().getBoolean("팀전.기본사용", false), false, "켜면 /ya start 만 써도 팀전으로 시작해요.", this::openGame);
        // 1.3.1: 게임 중 부활·중간 참가
        boolean fight = g.state() == GameManager.State.PREP || g.state() == GameManager.State.BATTLE;
        int dn = fight ? g.eliminatedOnline().size() : 0, on = fight ? g.outsidersOnline().size() : 0;
        put(s, 32, dn > 0 ? Material.TOTEM_OF_UNDYING : Material.GRAY_DYE, (dn > 0 ? "§a" : "§7") + "탈락자 부활 (" + dn + "명)", dn > 0 ? c -> openPick(p, true) : null, "탈락한 사람을 같은 능력으로 다시 살려요.", "§7자기장 안 안전한 곳으로, 무적 없음", fight ? (dn > 0 ? "§e클릭: 탈락자 고르기" : "§7지금 탈락한 사람이 없어요.") : "§7게임(준비·전투) 중에만 돼요.", "§8명령어: /ya revive <닉> · /ya 부활 <닉>");
        put(s, 33, on > 0 ? Material.EMERALD : Material.GRAY_DYE, (on > 0 ? "§a" : "§7") + "중간 참가 (" + on + "명)", on > 0 ? c -> openPick(p, false) : null, "이번 게임에 참가하지 않은 사람을 넣어요.", "§7무작위 능력 자동 확정, 팀전이면 가장 적은 팀, 3초 무적", fight ? (on > 0 ? "§e클릭: 플레이어 고르기" : "§7참가하지 않은 접속자가 없어요.") : "§7게임(준비·전투) 중에만 돼요.", "§8명령어: /ya join <닉> · /ya 참가 <닉>");
        put(s, 41, Material.BLAZE_ROD, "§a능력 주기", c -> openPlayers(p, 0, true), "플레이어를 고르고 능력을 골라요. (시험용)", "§e클릭: 플레이어 고르기", "§8명령어: /ya give <닉> <능력> · /ya 부여 <닉> <능력>");
        put(s, 42, Material.OAK_SIGN, "§a참가 제외·포함", c -> openPlayers(p, 0, false), "다른 사람을 다음 게임에서 빼거나 넣어요.", "§e클릭: 플레이어 고르기", "§8명령어: /ya ob <닉> · /ya 관전 <닉>");
        put(s, 43, Material.WRITABLE_BOOK, "§f플레이어별 능력", c -> say(p, "ya alist"), "누가 어떤 능력을 가졌는지 채팅으로 봐요.", "§8명령어: /ya alist · /ya 능력자목록");
        nav(s, p, this::openMain);
        show(p, s);
    }

    private void openCombat(Player p) {
        Screen s = adm(p, "관리자 - 전투"); if (s == null) return;
        // 1.3.1: 줄 이름표 + 버튼마다 명령어 줄
        put(s, 4, Material.PAPER, "§f모두 게임과 상관없이 바로 적용돼요.", null, "서버가 켜진 동안 늘 적용돼요.");
        label(s, 9, "Minecraft 1.8 방식");
        String[][] V = YaCommand.v18(); int[] at = {10, 11, 12, 13, 14};
        for (int i = 0; i < V.length && i < at.length; i++) { // 1.6.1: '없음: [켜짐]' 같은 두 번 부정 대신 '공격 딜레이: [없음]'
            String[] w = v18Words(V[i][0], V[i][3]);
            sw(s, p, at[i], w[0], "version " + V[i][0], plugin.getConfig().getBoolean(V[i][2], true), true, V[i][4] + " (켜면 Minecraft 1.8 방식)", w[1], w[2], this::openCombat);
        }
        label(s, 18, "1.8 한 번에");
        put(s, 19, Material.LIME_DYE, "§aMinecraft 1.8 전체 켜기", c -> { run(p, "ya version all on"); openCombat(p); }, "위 다섯 가지를 한 번에 켜요.", "§8명령어: /ya version all on · /ya 버전 전체 켜기");
        put(s, 20, Material.RED_DYE, "§cMinecraft 1.8 전체 끄기", c -> { run(p, "ya version all off"); openCombat(p); }, "위 다섯 가지를 한 번에 꺼요. (지금 마크 방식)", "§8명령어: /ya version all off · /ya 버전 전체 끄기");
        label(s, 27, "아이템");
        sw(s, p, 28, "내구도 무한", "durability", plugin.getConfig().getBoolean("내구도무한", true), true, "무기·갑옷·도구·활·방패 등 모든 아이템의 내구도가 닳지 않아요.", this::openCombat);
        sw(s, p, 29, "우클릭 방패", "shield", plugin.shield().on(), false, "검을 들고 우클릭하는 동안 방패로 막아요.", this::openCombat);
        nav(s, p, this::openMain);
        show(p, s);
    }

    private void openShow(Player p) {
        Screen s = adm(p, "관리자 - 표시·알림"); if (s == null) return;
        label(s, 9, "좌표 알림");
        int every = plugin.getConfig().getBoolean("좌표알림", true) ? Math.max(10, plugin.getConfig().getInt("좌표알림간격", 60)) : 0; // 1.3.1: 0 = 끔
        secs(s, 10, Material.COMPASS, "좌표 알림 간격", every, v -> run(p, "ya coords " + v), () -> openShow(p), "전투 중 이 간격마다 살아 있는 사람의 좌표를 알려요. 0 이면 알리지 않아요.", "첫 알림은 전투 시작(무적이 끝난 때) 뒤 이 시간이 지나서예요.", "§8명령어: /ya coords <초|0> · /ya 좌표 <초|0>");
        label(s, 18, "스코어보드");
        sw(s, p, 19, "스코어보드", "scoreboard", plugin.side().on(), true, "게임 중 오른쪽에 능력·쿨타임·지속시간·킬·어시스트·내 좌표를 보여요.", this::openShow);
        String addr = plugin.side().address();
        put(s, 20, Material.NAME_TAG, "§e서버 주소 줄: " + (addr == null || addr.isBlank() ? "§7없음" : "§f" + addr), c -> {
            if (c.isRightClick()) { run(p, "ya scoreboard address clear"); openShow(p); return; }
            askChat(p, "스코어보드 맨 아래에 보일 서버 주소", v -> run(p, "ya scoreboard address " + v));
        }, "스코어보드 맨 아래 줄에 보일 글이에요.", "§e좌클릭: 채팅으로 쓰기 §7/ §e우클릭: 줄 빼기", "§8명령어: /ya scoreboard address <글>|clear · /ya 스코어보드 주소 <글>|지우기");
        label(s, 27, "채팅·목록");
        sw(s, p, 28, "킬 로그", "killlog", plugin.getConfig().getBoolean("킬로그", true), true, "처치하면 승리 문구, 끄면 승리 줄 없이 능력·탈락 줄만 나와요. 마크 기본 사망 문구는 늘 숨겨요.", this::openShow);
        sw(s, p, 29, "탈락자 숨김", "alist hide", plugin.getConfig().getBoolean("탈락자숨김", true), true, "능력자 목록에서 탈락한 사람을 빼요.", this::openShow);
        nav(s, p, this::openMain);
        show(p, s);
    }

    private void openWorld(Player p) {
        Screen s = adm(p, "관리자 - 월드·기타"); if (s == null) return;
        label(s, 9, "월드");
        sw(s, p, 10, "몹 막기", "mob", plugin.mobs().on(), true, "저절로 나오는 몹을 게임 전에도 막아요.", this::openWorld);
        sw(s, p, 11, "배고픔 고정", "hunger", plugin.game().fixedFood() > 0, true, "배고픔이 게임 전에도 줄지 않아요.", this::openWorld);
        sw(s, p, 12, "인벤토리 세이브", "keepinv", plugin.getConfig().getBoolean("인벤세이브", false), false, "죽어도 아이템과 경험치가 그대로예요. 게임 중에도 적용돼요.", this::openWorld);
        { Regen r = plugin.regen(); // 1.4.1 자연 회복
            sw(s, p, 15, "자연 회복", "regen", r.on(), true, r.time() + "초마다 체력 " + r.amount() + "씩 차요. 켜져 있으면 마크 기본 자연 회복은 막아요.", this::openWorld);
            num(s, 16, Material.GLISTERING_MELON_SLICE, "자연 회복량", r.amount(), " (체력)", 1, 4, Regen.MIN_AMOUNT, v -> run(p, "ya regen amount " + Math.min(Regen.MAX_AMOUNT, v)), () -> openWorld(p), "한 번에 차는 체력 (1 = 하트 반 칸)", "§8명령어: /ya regen amount <1~20>");
            { double g = r.time(); put(s, 17, Material.CLOCK, "§e자연 회복 간격: §f" + ArenaManager.gapText(g) + "초", c -> {
                double d = c.isShiftClick() ? 2 : 0.5, v = Math.max(Regen.MIN_TIME, Math.min(Regen.MAX_TIME, c.isRightClick() ? g - d : g + d));
                if (v != g) run(p, "ya regen time " + ArenaManager.gapText(v));
                openWorld(p);
            }, "§7몇 초마다 찰지. 0.5~60초, 기본 2.5초.", "§f현재: §a" + ArenaManager.gapText(g) + "초", "§e좌클릭 +0.5, 우클릭 -0.5 §7(Shift 는 2씩)", "§8명령어: /ya regen time <0.5~60>"); } }
        cycle(s, p, 13, Material.SUNFLOWER, "시간 고정", "time", plugin.rules().time(), List.of("off", "day", "night"), List.of("꺼짐", "낮", "밤"), List.of("끄기", "낮", "밤"), this::openWorld);
        cycle(s, p, 14, Material.WATER_BUCKET, "날씨 고정", "weather", plugin.rules().weather(), List.of("off", "clear", "rain"), List.of("꺼짐", "맑음", "비"), List.of("끄기", "맑음", "비"), this::openWorld);
        label(s, 18, "기타");
        put(s, 19, Material.COMPARATOR, "§c설정 다시 읽기", c -> confirm(p, "설정 다시 읽기", "config.yml 을 다시 읽어요.", "ya reload", this::openWorld), "config.yml 을 다시 읽어요.", "§7한 번 더 물어봐요.", "§8명령어: /ya reload · /ya 리로드");
        nav(s, p, this::openMain);
        show(p, s);
    }

    /** 켜기/끄기 버튼: 켜짐 연두 염료, 꺼짐 회색 염료. 누르면 그 화면을 다시 그림 */
    private void sw(Screen s, Player p, int slot, String name, String cmd, boolean on, boolean def, String why, Consumer<Player> again) {
        sw(s, p, slot, name, cmd, on, def, why, "켜짐", "꺼짐", again);
    }

    /** 1.6.1: yes/no = 켜졌을 때·꺼졌을 때 보일 말 (예: 공격 딜레이 → 없음/있음) */
    private void sw(Screen s, Player p, int slot, String name, String cmd, boolean on, boolean def, String why, String yes, String no, Consumer<Player> again) {
        List<String> lore = new ArrayList<>(wrap(why, "§7"));
        lore.add("§f현재: " + (on ? "§a" + yes : "§c" + no) + " §7/ 기본: " + (def ? yes : no));
        lore.add("§e클릭: " + (on ? no : yes) + "으로 바꾸기");
        String k = koCmd(cmd);
        lore.add("§8명령어: /ya " + cmd + " on|off" + (k != null ? " · /ya " + k + " 켜기|끄기" : ""));
        put(s, slot, on ? Material.LIME_DYE : Material.RED_DYE, "§e" + name + ": " + (on ? "§a[" + yes + "]" : "§c[" + no + "]"), c -> { run(p, "ya " + cmd + " " + (on ? "off" : "on")); again.accept(p); }, lore.toArray(new String[0]));
    }

    /** 1.6.6: 나가기 보호 버튼. 좌클릭 = 켜기·끄기, 우클릭 = 끊김 유예 +30초, Shift+우클릭 = -30초 */
    private void quitSafe(Screen s, Player p, int slot) {
        boolean on = plugin.getConfig().getBoolean("나가기보호", false);
        int g = plugin.game().graceSeconds();
        List<String> lore = new ArrayList<>(wrap("켜면 게임 중에 언제 나가도 탈락하지 않고, 다시 들어오면 그 자리에서 이어서 해요. 꺼져 있어도 무적 시간 중엔 이어서 해요.", "§7"));
        lore.addAll(wrap("꺼져 있을 때 끊김 유예: 전투 중에 나가도 정한 초 안에 돌아오면 이어서 해요. 10초 안에 플레이어에게 맞고 나가면 바로 탈락해요. 0 = 바로 탈락.", "§7"));
        lore.add("§f현재: " + (on ? "§a켜짐" : "§c꺼짐") + " §7/ 기본: 꺼짐");
        lore.add("§f끊김 유예: " + (g == 0 ? "§c0초 (바로 탈락)" : "§a" + g + "초") + " §7/ 기본: 60초" + (on ? " §8(켜져 있는 동안은 쓰지 않음)" : ""));
        lore.add("§e좌클릭: " + (on ? "꺼짐" : "켜짐") + "으로 바꾸기");
        lore.add("§e우클릭: 유예 +30초 §7(최대 600) §e· Shift+우클릭: -30초");
        lore.add("§8명령어: /ya quitsafe on|off · /ya 나가기보호 켜기|끄기");
        lore.add("§8/ya quitsafe time <초> · /ya 나가기보호 시간 <초>");
        put(s, slot, on ? Material.LIME_DYE : Material.RED_DYE, "§e나가기 보호: " + (on ? "§a[켜짐]" : "§c[꺼짐]") + " §7(유예 " + g + "초)", c -> {
            if (c.isRightClick()) run(p, "ya quitsafe time " + Math.max(0, Math.min(600, c.isShiftClick() ? g - 30 : g + 30)));
            else run(p, "ya quitsafe " + (on ? "off" : "on"));
            openGame(p);
        }, lore.toArray(new String[0]));
    }

    /** 1.6.1: 1.8 항목 이름과 켜짐·꺼짐 말 {이름, 켜졌을 때, 꺼졌을 때}. 설정 값 true = 1.8 방식 */
    private static String[] v18Words(String key, String fallback) {
        return switch (key) {
            case "delay" -> new String[]{"공격 딜레이", "없음", "있음"};
            case "sweep" -> new String[]{"검 휩쓸기", "없음", "있음"};
            case "snowball" -> new String[]{"눈덩이·계란 넉백", "있음", "없음"};
            case "weapon" -> new String[]{"무기 피해", "1.8 값", "지금 값"};
            case "armor" -> new String[]{"갑옷 방어력", "1.8 값", "지금 값"};
            default -> new String[]{fallback, "켜짐", "꺼짐"};
        };
    }

    /** 1.6.1: 영어 명령어를 낱말마다 한글로 (하나라도 한글이 없으면 null → 영어·한글을 섞지 않음) */
    private static String koCmd(String cmd) {
        StringBuilder b = new StringBuilder();
        for (String w : cmd.split(" ")) {
            String k = w.equals("team") ? "팀" : YaCommand.ko(w);
            if (k == null) return null;
            b.append(b.isEmpty() ? "" : " ").append(k);
        }
        return b.toString();
    }

    /** 숫자 설정: 좌클릭 +, 우클릭 -, Shift 를 누르면 크게 */
    private void num(Screen s, int slot, Material m, String name, int now, String unit, int step, int big, int min, Consumer<Integer> set, Runnable again, String... why) {
        put(s, slot, m, "§e" + name + ": §f" + now + unit, c -> {
            int d = c.isShiftClick() ? big : step;
            int v = Math.max(min, c.isRightClick() ? now - d : now + d);
            if (v != now) set.accept(v);
            again.run();
        }, lines(why, "§f현재: §a" + now + unit, "§e좌클릭 +" + step + ", 우클릭 -" + step, "§eShift 를 누르면 " + big + "씩", "§7가장 작게: " + min + unit));
    }

    /** 1.3.1: 초 설정 (0 = 끔). 좌클릭 +10, 우클릭 -10, Shift 는 60씩. 0 에서 올리면 10, 10 에서 내리면 0 */
    private void secs(Screen s, int slot, Material m, String name, int now, Consumer<Integer> set, Runnable again, String... why) {
        put(s, slot, now == 0 ? Material.RED_DYE : m, "§e" + name + ": " + (now == 0 ? "§c[끔]" : "§a" + now + "초"), c -> {
            int d = c.isShiftClick() ? 60 : 10;
            int v = c.isRightClick() ? (now - d < 10 ? 0 : now - d) : Math.max(10, now + d);
            if (v != now) set.accept(v);
            again.run();
        }, lines(why, "§f현재: " + (now == 0 ? "§c끔" : "§a" + now + "초"), "§e좌클릭 +10, 우클릭 -10 §7(Shift 는 60씩)", "§710초에서 더 내리면 0 = 끔"));
    }

    /** 1.3.1: 채팅으로 글을 받음 ('취소' 로 그만, 60초가 지나거나 나가면 없던 일) */
    /** 1.6.5: 이름 끝이 confirm·확인이면 명령어가 덮어쓰기 확인을 건너뛰어서 받지 않음 */
    private static boolean badTail(Player p, String name) {
        String last = name.trim().substring(name.trim().lastIndexOf(' ') + 1).toLowerCase();
        if (!last.equals("confirm") && !last.equals("확인")) return false;
        Msg.send(p, "§c이름 끝에 confirm·확인은 쓸 수 없어요. 다른 이름으로 해 주세요."); return true;
    }

    private void askChat(Player p, String what, Consumer<String> then) { askChat(p, what, then, null); }

    /** 1.6.1: cancel = '취소'를 쓰거나 60초가 지났을 때 할 일 (예: 앞 화면 다시 열기) */
    private void askChat(Player p, String what, Consumer<String> then, Runnable cancel) {
        p.closeInventory();
        Msg.send(p, "§e" + what + "을(를) 채팅에 써 주세요. §7(60초 안에, '취소' 를 쓰면 그만둬요)");
        Ask k = new Ask(name -> {
            if (!name.equals("취소")) then.accept(name);
            else { Msg.send(p, "§7그만뒀어요."); if (cancel != null) cancel.run(); }
        }, System.currentTimeMillis() + 60000);
        asking.put(p.getUniqueId(), k);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { // 60초가 지나면 없던 일
            if (asking.remove(p.getUniqueId(), k) && p.isOnline()) { Msg.send(p, "§760초가 지나서 그만뒀어요."); if (cancel != null) cancel.run(); }
        }, 20L * 60);
    }

    // ---------- 1.6.2: 모루 창으로 글자 받기 (Spigot·Paper 공통 API) ----------
    private record AnvilAsk(Consumer<String> then, Runnable cancel) {}
    private final Map<UUID, AnvilAsk> anvils = new HashMap<>();

    /** 모루 창을 열어 이름 칸에 쓴 글자를 받음. 오른쪽 결과 칸을 누르면 then, 닫으면 cancel */
    private void askAnvil(Player p, String now, Consumer<String> then, Runnable cancel) {
        p.closeInventory();
        org.bukkit.inventory.InventoryView v = null;
        try { v = org.bukkit.inventory.MenuType.ANVIL.create(p, "능력 이름 검색"); p.openInventory(v); } catch (Throwable ex) { v = null; } // 1.21.1 Spigot·Paper 공통 (안 되면 채팅으로)
        if (v == null || !(v.getTopInventory() instanceof org.bukkit.inventory.AnvilInventory inv)) { askChat(p, "찾을 능력 이름(일부만 써도 돼요)", then, cancel); return; }
        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta m = paper.getItemMeta();
        m.setDisplayName(now == null || now.isBlank() ? "능력 이름" : now);
        m.setLore(List.of("§7이 이름을 지우고 찾을 능력 이름을 쓴 뒤", "§7오른쪽 칸을 누르세요. §8(닫으면 그만둬요)"));
        paper.setItemMeta(m);
        inv.setItem(0, paper);
        anvils.put(p.getUniqueId(), new AnvilAsk(then, cancel));
    }

    /** 이름을 쓸 때마다 오른쪽 칸에 결과를 보여 줌 (경험치는 들지 않음) */
    @EventHandler
    public void onAnvilType(org.bukkit.event.inventory.PrepareAnvilEvent e) {
        if (!anvils.containsKey(e.getView().getPlayer().getUniqueId())) return;
        String t = e.getInventory().getRenameText();
        ItemStack r = new ItemStack(Material.NAME_TAG);
        ItemMeta m = r.getItemMeta();
        m.setDisplayName("§e찾기: §f" + (t == null || t.isBlank() ? "(전체)" : t.trim()));
        m.setLore(List.of("§7누르면 이 이름으로 찾아요."));
        r.setItemMeta(m);
        e.setResult(r);
        Bukkit.getScheduler().runTask(plugin, () -> { if (e.getInventory().getViewers().contains(e.getView().getPlayer())) e.getInventory().setRepairCost(0); });
    }

    @EventHandler
    public void onAnvilClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !anvils.containsKey(p.getUniqueId()) || !(e.getView().getTopInventory() instanceof org.bukkit.inventory.AnvilInventory inv)) return;
        e.setCancelled(true);
        if (e.getRawSlot() != 2) return;
        String t = inv.getRenameText();
        AnvilAsk k = anvils.remove(p.getUniqueId());
        inv.clear();
        Bukkit.getScheduler().runTask(plugin, () -> { if (!p.isOnline()) return; p.closeInventory(); String q = t == null ? "" : t.trim(); k.then().accept(q.equals("능력 이름") ? "" : q); });
    }

    @EventHandler
    public void onAnvilDrag(InventoryDragEvent e) { if (anvils.containsKey(e.getWhoClicked().getUniqueId()) && e.getView().getTopInventory() instanceof org.bukkit.inventory.AnvilInventory) e.setCancelled(true); }

    @EventHandler
    public void onAnvilClose(org.bukkit.event.inventory.InventoryCloseEvent e) {
        if (!(e.getInventory() instanceof org.bukkit.inventory.AnvilInventory inv) || !(e.getPlayer() instanceof Player p)) return;
        AnvilAsk k = anvils.remove(p.getUniqueId());
        if (k == null) return;
        inv.clear(); // 종이가 플레이어에게 돌아가지 않게
        if (k.cancel() != null) Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) k.cancel().run(); });
    }

    @EventHandler
    public void onAnvilQuit(org.bukkit.event.player.PlayerQuitEvent e) { anvils.remove(e.getPlayer().getUniqueId()); }

    /** 누를 때마다 다음 값으로 */
    private void cycle(Screen s, Player p, int slot, Material m, String name, String cmd, String now, List<String> en, List<String> ko, List<String> koArg, Consumer<Player> again) {
        int i = Math.max(0, en.indexOf(now));
        put(s, slot, m, "§e" + name + ": " + (i == 0 ? "§c" : "§a") + ko.get(i), c -> { run(p, "ya " + cmd + " " + en.get((i + 1) % en.size())); again.accept(p); },
                "§f현재: " + (i == 0 ? "§c" : "§a") + ko.get(i) + " §7/ 기본: 꺼짐", "누르면 " + String.join(" → ", ko) + " 순서로 바뀌어요.", "§7게임과 상관없이 바로 적용돼요.", "§e클릭: 바꾸기", "§8명령어: /ya " + cmd + " " + String.join("|", en) + (YaCommand.ko(cmd) != null ? " · /ya " + YaCommand.ko(cmd) + " " + String.join("|", koArg) : ""));
    }

    /** 경기장 꼭짓점 목록: 누르면 지울지 물어봄 */
    private void openVertices(Player p) { openVertices(p, 0); }
    /** 1.6.1: 45개가 넘으면 쪽으로 나눔 */
    private void openVertices(Player p, int page) {
        List<String> list = plugin.arena().vertexList();
        int pages = pages(list.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "경기장 꼭짓점" + pageText(now, pages)); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < list.size(); i++) {
            int n = now * PER_PAGE + i + 1;
            String[] v = list.get(n - 1).split(";");
            String where = v[0] + " X " + (int) Math.floor(Double.parseDouble(v[1])) + " Z " + (int) Math.floor(Double.parseDouble(v[2]));
            put(s, i, Material.YELLOW_BANNER, "§f" + n + ". " + where, c -> confirm(p, n + "번 꼭짓점 지우기", where, "ya arena pos remove " + n, q -> openVertices(q, now), true), "§c누르면 이 꼭짓점을 지워요. (한 번 더 물어봐요)", "§7뒤 번호는 하나씩 당겨져요.", "§8명령어: /ya arena pos remove " + n);
        }
        if (list.isEmpty()) put(s, 22, Material.PAPER, "§7찍은 꼭짓점이 없어요.", null, "경기장 화면에서 '지금 위치를 꼭짓점으로'를 눌러요.");
        else put(s, 50, Material.TNT, "§c모두 지우기", c -> confirm(p, "꼭짓점 모두 지우기", "찍은 꼭짓점 " + list.size() + "개를 모두 지워요.", "ya arena pos clear confirm", q -> openVertices(q, 0), true), "§7한 번 더 물어봐요.", "§8명령어: /ya arena pos clear · /ya 경기장 모서리 초기화");
        arrows(s, now, pages, n -> openVertices(p, n));
        nav(s, p, this::openArena);
        show(p, s);
    }

    /** 시작 위치 목록: 누르면 지울지 물어봄 */
    private void openPoints(Player p) { openPoints(p, 0); }
    private void openPoints(Player p, int page) {
        if (!admin(p)) { deny(p); return; }
        if (StartPoints.migrate(plugin.getConfig())) plugin.saveConfig();
        List<String> list = StartPoints.raw(plugin.getConfig());
        int pages = pages(list.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "시작 위치 목록" + pageText(now, pages)); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < list.size(); i++) {
            String raw = list.get(now * PER_PAGE + i);
            String n = StartPoints.name(raw);
            String[] v = raw.split(";");
            String where = v.length >= 4 ? v[0] + " X " + (int) Math.floor(Double.parseDouble(v[1])) + " Y " + (int) Math.floor(Double.parseDouble(v[2])) + " Z " + (int) Math.floor(Double.parseDouble(v[3])) : raw;
            put(s, i, Material.PAPER, "§a" + n + " §f" + where, c -> confirm(p, "시작 위치 '" + n + "' 지우기", where, "ya startpos remove " + n, q -> openPoints(q, now), true), "§c누르면 이 위치를 지워요. (한 번 더 물어봐요)", "§8명령어: /ya startpos remove " + n);
        }
        if (list.isEmpty()) put(s, 22, Material.PAPER, "§7저장한 시작 위치가 없어요.", null, "경기장 화면에서 '지금 위치를 시작 위치로 추가'를 눌러요.");
        if (!list.isEmpty()) put(s, 50, Material.TNT, "§c모두 지우기", c -> confirm(p, "시작 위치 모두 지우기", "저장한 시작 위치 " + list.size() + "개를 모두 지워요.", "ya startpos clear confirm", q -> openPoints(q, 0), true), "§7한 번 더 물어봐요.", "§8명령어: /ya startpos clear · /ya 시작위치 초기화");
        arrows(s, now, pages, n -> openPoints(p, n));
        nav(s, p, this::openArena);
        show(p, s);
    }

    /** 명령어 도움말: 1.6.1 창 안에서 쪽을 넘겨 봄 (누르면 창이 닫히지 않음) */
    private void openHelp(Player p) { openHelp(p, 0); }
    private void openHelp(Player p, int page) {
        String[][] all = helpRows();
        if (all == null) { // 도움말 목록을 못 읽으면 예전처럼 채팅으로
            Screen s = screen("명령어 도움말");
            int pages = YaCommand.helpPages(p);
            for (int i = 1; i <= Math.min(9, pages); i++) { int n = i; put(s, 9 + i, Material.BOOK, "§f" + i + "쪽", c -> say(p, "ya commands " + n), "§8명령어: /ya commands " + n); }
            nav(s, p, this::openMain);
            show(p, s);
            return;
        }
        boolean adm = admin(p);
        List<String[]> rows = new ArrayList<>();
        for (String[] r : all) if (r.length >= 3 && (r[2].isEmpty() || adm)) rows.add(r);
        int per = 10, pages = Math.max(1, (rows.size() + per - 1) / per), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = screen("명령어 도움말 " + (now + 1) + "/" + pages);
        int first = Math.max(0, Math.min(now - 4, pages - 9)); // 1.6.5: 10쪽이 넘으면 지금 쪽 둘레 9쪽만 (예전엔 10쪽 단추가 없었음)
        for (int i = 0; i < Math.min(9, pages); i++) { int n = first + i; // 맨 윗줄: 쪽 고르기
            put(s, i, n == now ? Material.ENCHANTED_BOOK : Material.BOOK, (n == now ? "§a" : "§f") + (n + 1) + "쪽" + (n == now ? " §7(지금)" : ""), n == now ? null : c -> openHelp(p, n), "§e클릭: " + (n + 1) + "쪽 보기"); }
        int[] at = {19, 20, 21, 22, 23, 28, 29, 30, 31, 32};
        for (int i = 0; i < per && now * per + i < rows.size(); i++) {
            String[] r = rows.get(now * per + i);
            boolean red = !r[2].isEmpty();
            String[] forms = r[0].split(" · ");
            List<String> lore = new ArrayList<>();
            lore.add("§f" + r[1]);
            if (forms.length > 1) lore.add("§7같은 명령어: " + String.join(", ", Arrays.copyOfRange(forms, 1, forms.length)));
            if (red) lore.add("§c관리자 명령어");
            put(s, at[i], red ? Material.RED_DYE : Material.PAPER, (red ? "§c" : "§e") + forms[0], null, lore.toArray(new String[0]));
        }
        put(s, 50, Material.OAK_SIGN, "§f도움말 보는 법", null, "§e노란색§7은 모두, §c빨간색§7은 관리자 명령어예요.", "§7명령어를 채팅에 그대로 쓰면 돼요.", "§8명령어: /ya commands [쪽] · /ya 명령어 [쪽]");
        arrows(s, now, pages, n -> openHelp(p, n));
        nav(s, p, this::openMain);
        show(p, s);
    }

    /** YaCommand 의 도움말 목록 (private 라서 읽기만 함). 못 읽으면 null */
    private static String[][] helpRows() {
        return YaCommand.help();
    }

    private void openArena(Player p) {
        Screen s = adm(p, "관리자 - 경기장·위치"); if (s == null) return;
        ArenaManager ar = plugin.arena();
        // 1줄: 경기장 범위
        label(s, 9, "경기장 범위");
        List<String> now = new ArrayList<>(List.of(ar.describe(p.getWorld()).split("\n")));
        now.add("§e클릭: 채팅에도 보여 주기");
        now.add("§8명령어: /ya arena");
        put(s, 10, Material.MAP, "§f지금 설정", c -> say(p, "ya arena"), now.toArray(new String[0]));
        put(s, 11, Material.SPYGLASS, "§a자동 탐색", c -> confirm(p, "자동 탐색", "직접 정한 경기장 설정을 지우고 건축물 구역을 찾아요.", "ya arena auto confirm", this::openArena), "건축물이 모인 구역을 찾아요.", "§c직접 정한 설정은 지워져요. (한 번 더 물어봐요)", "§8명령어: /ya arena auto");
        put(s, 12, Material.LODESTONE, "§a여기를 중심으로", c -> { run(p, "ya arena center"); openArena(p); }, "서 있는 곳이 경기장 중심이 돼요.", "§8명령어: /ya arena center");
        int size = ar.wantedSize();
        num(s, 13, Material.STRUCTURE_VOID, "한 변 길이", size, "칸", 10, 50, 10, v -> run(p, "ya arena size " + v), () -> openArena(p), "경기장 한 변의 길이예요.", "§8명령어: /ya arena size <칸>");
        // 1.3.1: '모서리 1·2' 버튼은 아래 '지금 위치를 꼭짓점 N(으)로'와 같아서 하나로 합침
        put(s, 16, Material.TNT, "§c경기장 설정 초기화", c -> confirm(p, "경기장 설정 초기화", "직접 정한 경기장을 지우고 자동 탐색으로 돌아가요.", "ya arena reset confirm", this::openArena), "직접 정한 경기장을 지워요.", "§7한 번 더 물어봐요.", "§8명령어: /ya arena reset");
        // 2줄: 꼭짓점·저장
        label(s, 18, "꼭짓점·저장");
        int vn = ar.vertexList().size();
        put(s, 19, Material.YELLOW_BANNER, "§a지금 위치를 꼭짓점 " + (vn + 1) + ro(vn + 1), c -> { run(p, "ya arena pos" + (vn + 1)); openArena(p); }, "서 있는 곳을 다음 꼭짓점으로 찍어요.", "§72개면 사각형, 4개 이상이면 다각형 (가로·세로 변만)", "§8명령어: /ya arena pos<번호>");
        put(s, 20, Material.FILLED_MAP, "§f경기장 꼭짓점 목록 (" + vn + "개)", c -> openVertices(p), "찍은 꼭짓점을 보고 지울 수 있어요.", "§e클릭: 목록 열기", "§8명령어: /ya arena pos list · /ya 경기장 모서리 목록");
        String cur = ar.current();
        put(s, 21, Material.MAP, "§f저장한 경기장 (" + ar.savedNames().size() + "개)", c -> openSaved(p), "§f지금 쓰는 경기장: §e" + (cur != null ? cur : "저장 안 한 설정"), "누르면 불러오고, Shift+누르면 지워요.", "지금 꼭짓점을 이름으로 저장할 수도 있어요.", "§e클릭: 목록 열기", "§8명령어: /ya arena list · /ya 경기장 목록");
        // 3줄: 시작 위치·스폰
        label(s, 27, "시작 위치·스폰");
        String sp = plugin.getConfig().getString("시작위치방식", "random");
        List<String> spEn = List.of("random", "spawn", "points"), spKo = List.of("무작위", "스폰", "지정");
        int spI = Math.max(0, spEn.indexOf(sp)), spN = plugin.getConfig().getStringList("시작위치목록").size();
        put(s, 28, Material.COMPASS, "§e시작 위치: §a" + spKo.get(spI), c -> { run(p, "ya startpos " + spEn.get((spI + 1) % 3)); openArena(p); }, "누르면 무작위 → 스폰 → 지정 순서로 바뀌어요.", "§7지정: 저장한 위치에 한 사람(팀)씩, 남으면 무작위", "§e클릭: 바꾸기", "§8명령어: /ya startpos random|spawn|points · /ya 시작위치 무작위|스폰|지정");
        put(s, 29, Material.LIME_BANNER, "§a지금 위치를 시작 위치로 추가", c -> {
            if (c.isRightClick()) askChat(p, "시작 위치 이름(20글자까지)", name -> run(p, "ya startpos add " + name)); // 1.3.1: 이름 붙이기
            else { run(p, "ya startpos add"); openArena(p); }
        }, "서 있는 곳과 바라보는 방향을 저장해요.", "§7저장한 위치 " + spN + "개", "§e좌클릭: 번호 이름으로 바로 §7/ §e우클릭: 이름을 채팅으로", "§8명령어: /ya startpos add [이름] · /ya 시작위치 추가 [이름]");
        put(s, 30, Material.PAPER, "§f시작 위치 목록 (" + spN + "개)", c -> openPoints(p), "저장한 위치를 보고 지울 수 있어요.", "§e클릭: 목록 열기", "§8명령어: /ya startpos list · /ya 시작위치 목록");
        put(s, 32, Material.RED_BED, "§a여기를 스폰으로", c -> { run(p, "ya setspawn"); openArena(p); }, "지금 서 있는 자리 그대로(방향 빼고) 월드 스폰으로 정해요.", "처음 접속·리스폰·종료 이동·최종 구역 기본값이 여기를 써요.", "§8명령어: /ya setspawn · /ya 스폰설정");
        nav(s, p, this::openMain);
        show(p, s);
    }

    /** 1.0.3: 자기장·최종 장소는 따로 한 화면 */
    private void openZone(Player p) {
        Screen s = adm(p, "관리자 - 자기장·최종 장소"); if (s == null) return;
        ArenaManager ar = plugin.arena();
        // 1.2.0: 자기장(켜기·표시) / 자기장 레벨·시간 / 최종 장소 세 줄로 나눔
        label(s, 9, "자기장");
        sw(s, p, 10, "자기장", "border", ar.zoneOn(), true, "끄면 경기장 벽·자기장 축소·최종 장소 모으기 없이 진행해요. 다음 게임부터 적용돼요.", this::openZone);
        sw(s, p, 11, "자기장 보스바", "border bar", ar.barOn(), true, "켜면 화면 위 보스바에 자기장 단계와 줄어들기까지·줄어드는 남은 초가 나와요. 채팅 알림은 그대로. 다음 게임부터.", this::openZone);
        double hurt = plugin.getConfig().getDouble("경기장.자기장피해", 2.0);
        num(s, 13, Material.MAGMA_CREAM, "자기장 밖 피해", (int) Math.round(hurt), "", 1, 4, 0, v -> run(p, "ya border damage " + Math.min(20, v)), () -> openZone(p), "자기장 밖(벽에 닿아도)에 있으면 피해 간격마다 받는 피해예요. 0~20, 기본 2. 바로 적용돼요.", "§8명령어: /ya border damage <피해> · /ya 자기장 밖피해 <피해>");
        { double g = ar.hurtGap(); // 1.4.1 자기장 피해 간격 (0.5초 단위)
            put(s, 14, Material.CLOCK, "§e자기장 피해 간격: §f" + ArenaManager.gapText(g) + "초", c -> {
                double d = c.isShiftClick() ? 2 : 0.5, v = Math.max(ArenaManager.HURT_GAP_MIN, Math.min(ArenaManager.HURT_GAP_MAX, c.isRightClick() ? g - d : g + d));
                if (v != g) run(p, "ya border damagetime " + ArenaManager.gapText(v));
                openZone(p);
            }, "§7자기장 밖에 있으면 몇 초마다 피해를 받을지.", "§70.5~10초, 기본 1.5초. 바로 적용돼요.", "§f현재: §a" + ArenaManager.gapText(g) + "초", "§e좌클릭 +0.5, 우클릭 -0.5 §7(Shift 는 2씩)", "§8명령어: /ya border damagetime <0.5~10> · /ya 자기장 피해간격 <0.5~10>"); }
        sw(s, p, 12, "최종 크기면 이동 생략", "border skiptp", plugin.getConfig().getBoolean("자기장레벨.최종크기면이동생략", true), true, "최종 인원이 되기 전에 자기장이 최종 구역 크기까지 다 줄었으면 최종 장소로 옮기지 않아요.", this::openZone);
        label(s, 18, "자기장 레벨·시간");
        sw(s, p, 19, "자기장 레벨", "border level", ar.levelOn(), true, "켜면 레벨 수만큼 줄어들고 마지막에는 최종 구역 크기까지 줄어요. 끄면 config 축소단계대로.", this::openZone);
        num(s, 20, Material.BLAZE_POWDER, "자기장 레벨 (줄어드는 횟수)", ar.level(), "", 1, 3, 1, v -> run(p, "ya border level " + Math.min(10, v)), () -> openZone(p), "1~10, 기본 3", "§8명령어: /ya border level <1~10>");
        num(s, 21, Material.CLOCK, "단계 대기 시간", (int) ar.stageWait(), "초", 10, 60, (int) ArenaManager.TIME_MIN, v -> run(p, "ya border wait " + Math.min(ArenaManager.TIME_MAX, v)), () -> openZone(p),
                "단계마다 줄어들기 전에 기다리는 시간. 10~3600, 기본 240.", "자기장 레벨이 켜져 있을 때 쓰여요. 게임 중에 바꾸면 다음 단계부터.", "§8명령어: /ya border wait <초>");
        num(s, 22, Material.HOPPER, "단계 축소 시간", (int) ar.stageShrink(), "초", 10, 60, (int) ArenaManager.TIME_MIN, v -> run(p, "ya border time " + Math.min(ArenaManager.TIME_MAX, v)), () -> openZone(p),
                "단계마다 자기장이 줄어드는 시간. 10~3600, 기본 60.", "자기장 레벨이 켜져 있을 때 쓰여요. 게임 중에 바꾸면 다음 단계부터.", "§8명령어: /ya border time <초>");
        { long w = ar.stageWait(), t = ar.stageShrink(); int lv = ar.level(); long all = lv * (w + t);
          put(s, 24, Material.MAP, "§e지금 자기장 계획", null, ar.levelOn()
                  ? new String[]{"§f레벨 §a" + lv + "§f번 줄어듦", "§f단계마다 §a" + w + "초§f 기다림 → §a" + t + "초§f 동안 줄어듦", "§f마지막 단계 끝까지 약 §a" + (all / 60) + "분 " + (all % 60) + "초", "§7마지막 단계는 최종 구역 크기까지 줄어요.", "§7게임 중에 바꾸면 다음 단계부터 적용돼요."}
                  : new String[]{"§c자기장 레벨이 꺼져 있어요.", "§7config 의 경기장.축소단계 목록(단계마다 대기·축소 시간)을 그대로 써요.", "§7단계 대기·축소 시간 버튼은 레벨을 켜야 적용돼요."}); }
        label(s, 27, "최종 장소");
        put(s, 28, Material.BEACON, "§a최종 장소를 여기로", c -> { run(p, "ya final"); openZone(p); }, "서 있는 곳이 마지막 싸움터가 돼요.", "§7지금 자기장 기준: §f" + ar.baseText(p.getWorld()), "§8(최종 장소 → 경기장 중심 → 스폰 순서)", "§8명령어: /ya final set · /ya 최종장소 설정");
        int need = plugin.getConfig().getInt("최종구역.발동인원", 2);
        put(s, 29, Material.PLAYER_HEAD, "§e최종 장소로 모이는 인원: " + (need < 2 ? "§c끔" : "§a" + need + "명"), c -> {
            run(p, "ya final count " + (!c.isRightClick() ? Math.max(2, need + 1) : need <= 2 ? 0 : need - 1));
            openZone(p);
        }, "생존자가 이 수 이하가 되면 모여요.", "§f현재: §a" + (need < 2 ? "끔" : need + "명"), "§e좌클릭 +1, 우클릭 -1", "§72명에서 더 줄이면 꺼져요.", "§8명령어: /ya final count <수> · /ya 최종장소 인원 <수>");
        num(s, 30, Material.TARGET, "최종 구역 한 변", plugin.getConfig().getInt("최종구역.크기", 40), "칸", 5, 20, 10, v -> run(p, "ya final size " + Math.min(500, v)), () -> openZone(p), "10~500, 기본 40.", "§8명령어: /ya final size <칸> · /ya 최종장소 크기 <칸>");
        put(s, 32, Material.TNT, "§c최종 장소 초기화", c -> confirm(p, "최종 장소 초기화", "최종 장소를 경기장 중심(없으면 월드 스폰)으로 되돌려요.", "ya final reset confirm", this::openZone), "경기장 중심(없으면 월드 스폰)으로 되돌려요.", "§7한 번 더 물어봐요.", "§8명령어: /ya final reset · /ya 최종장소 초기화");
        nav(s, p, this::openMain);
        show(p, s);
    }

    // ---------- 1.6.1 능력 목록 (보기·주기·금지 같은 화면) ----------
    /** LIST = 보기, GIVE = to 에게 주기, BAN = 금지 관리 */
    enum Mode { LIST, GIVE, BAN }

    /** 목록 상태: 뒤로 가면 같은 쪽·등급·종류·검색으로 돌아옴 */
    record View(Mode mode, String to, Grade grade, Kind kind, String search, int page) {
        static View of(Mode mode, String to) { return new View(mode, to, null, null, null, 0); }
        View page(int n) { return new View(mode, to, grade, kind, search, n); }
        View grade(Grade g) { return new View(mode, to, g, kind, search, 0); }
        View kind(Kind k) { return new View(mode, to, grade, k, search, 0); }
        View search(String q) { return new View(mode, to, grade, kind, q == null || q.isBlank() ? null : q, 0); }
    }

    /** 검색용: 색·띄어쓰기를 빼고 소문자로 */
    private static String norm(String s) { return s == null ? "" : org.bukkit.ChatColor.stripColor(s).replaceAll("\\s+", "").toLowerCase(java.util.Locale.ROOT); }

    private List<Ability> filtered(View v) {
        String q = norm(v.search());
        List<Ability> out = new ArrayList<>();
        for (Ability a : plugin.abilities().byGrade()) {
            if (v.grade() != null && a.grade != v.grade()) continue;
            if (v.kind() != null && a.kind != v.kind()) continue;
            if (!q.isEmpty() && !norm(a.name()).contains(q) && !norm(a.name).contains(q) && !a.id.contains(q)) continue;
            out.add(a);
        }
        return out;
    }

    /** 등급 색 (이름 색). 예: GOD §6, A §c */
    static String gradeColor(Grade g) { return g.label.length() >= 2 && g.label.charAt(0) == '§' ? g.label.substring(0, 2) : "§f"; }

    private static String filterText(View v) {
        List<String> f = new ArrayList<>();
        if (v.grade() != null) f.add(v.grade().name());
        if (v.kind() != null) f.add(v.kind().label);
        if (v.search() != null) f.add("검색");
        return String.join("·", f);
    }

    private void openList(Player p, View v) {
        if (v.mode() != Mode.LIST && !admin(p)) { deny(p); return; } // 주기·금지는 관리자만
        AbilityManager am = plugin.abilities();
        List<Ability> all = filtered(v);
        int pages = pages(all.size()), now = Math.max(0, Math.min(v.page(), pages - 1));
        View cur = v.page(now);
        String base = switch (v.mode()) { case LIST -> "능력 목록"; case GIVE -> "능력 주기"; case BAN -> "능력 금지"; };
        String ft = filterText(v);
        Screen s = new Screen(); s.admin = v.mode() != Mode.LIST;
        s.inv = Bukkit.createInventory(s, 54, title(base + (ft.isEmpty() ? "" : " " + ft) + " " + (now + 1) + "/" + pages));
        Set<Material> used = new HashSet<>();
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            Ability a = all.get(now * PER_PAGE + i);
            boolean off = am.isOff(a);
            Material icon = AbilityIcons.of(a.id, used);
            String nm = (am.isNew(a) ? "§e(New) " : "") + gradeColor(a.grade) + org.bukkit.ChatColor.stripColor(a.name()); // 1.6.0: 최근 버전 능력 (New)
            List<String> lore = new ArrayList<>();
            lore.add(gradeColor(a.grade) + a.grade.name() + " 등급");
            lore.add(a.tag());
            lore.add("§f능력 사용: §7" + a.usage());
            lore.add("§c쿨타임: §f" + a.cooldownText());
            lore.add("§c지속시간: §f" + a.durationText());
            { String[] parts = a.skill.split("\n"); for (int k = 0; k < parts.length && k < 3; k++) lore.add((k == 0 ? "§f능력 설명: " : "§f") + parts[k]); if (parts.length > 3) lore.add("§7… (자세히 보기에서 전부)"); }
            if (off) lore.add("§c금지됨: 추첨에 안 나와요.");
            switch (v.mode()) {
                case LIST -> {
                    lore.add("§e클릭: 자세히 보기");
                    put(s, i, icon, nm + (off ? " §c[금지]" : ""), c -> openDetail(p, a, cur), lore.toArray(new String[0]));
                }
                case GIVE -> {
                    lore.add("§e좌클릭: " + v.to() + "에게 주기");
                    lore.add("§e우클릭: 자세히 보기");
                    lore.add("§8명령어: /ya give " + v.to() + " " + a.id);
                    put(s, i, icon, nm + (off ? " §c[금지]" : ""), c -> {
                        if (c.isRightClick()) { openDetail(p, a, cur); return; }
                        if (!admin(p)) { deny(p); return; }
                        say(p, "ya give " + v.to() + " " + a.id);
                    }, lore.toArray(new String[0]));
                }
                case BAN -> {
                    lore.add(off ? "§e좌클릭: 허용" : "§e좌클릭: 금지");
                    lore.add("§e우클릭: 자세히 보기");
                    lore.add("§7지금 판에 이미 받은 사람은 그대로, 다음 추첨부터");
                    lore.add("§8명령어: /ya " + (off ? "unban " : "ban ") + a.id);
                    put(s, i, off ? Material.RED_STAINED_GLASS_PANE : icon, off ? "§7" + org.bukkit.ChatColor.stripColor(nm) + " §c금지됨" : nm, c -> {
                        if (c.isRightClick()) { openDetail(p, a, cur); return; }
                        if (!admin(p)) { deny(p); return; }
                        run(p, "ya " + (off ? "unban " : "ban ") + a.id); openList(p, cur);
                    }, lore.toArray(new String[0]));
                }
            }
        }
        if (all.isEmpty()) put(s, 22, Material.BARRIER, "§7조건에 맞는 능력이 없어요.", null, "등급·종류·검색을 바꿔 보세요.");
        // 맨 아랫줄: 45 이전 쪽, 46 등급, 47 종류, 48 뒤로, 49 닫기, 50 검색, 51·52 모드별, 53 다음 쪽
        gradeButton(s, v.grade(), g -> openList(p, cur.grade(g)));
        Kind nextK = v.kind() == null ? Kind.ACTIVE : v.kind() == Kind.ACTIVE ? Kind.PASSIVE : null;
        Kind prevK = v.kind() == null ? Kind.PASSIVE : v.kind() == Kind.PASSIVE ? Kind.ACTIVE : null;
        put(s, 47, v.kind() == null ? Material.COMPASS : v.kind() == Kind.ACTIVE ? Material.IRON_INGOT : Material.SHIELD, "§e종류: " + (v.kind() == null ? "§f전체" : (v.kind() == Kind.ACTIVE ? "§c" : "§a") + v.kind().label),
                c -> openList(p, cur.kind(c.isRightClick() ? prevK : nextK)), "전체 → 액티브 → 패시브 → 전체",
                "§e좌클릭: 다음 (" + (nextK == null ? "전체" : nextK.label) + ")", "§e우클릭: 이전 (" + (prevK == null ? "전체" : prevK.label) + ")");
        List<String> st = new ArrayList<>();
        st.add("§f등급: §e" + (v.grade() == null ? "전체" : v.grade().name()));
        st.add("§f종류: §e" + (v.kind() == null ? "전체" : v.kind().label));
        st.add("§f검색: §e" + (v.search() == null ? "없음" : v.search()));
        st.add("§f찾은 능력: §e" + all.size() + "개");
        List<String> sl = new ArrayList<>(st);
        sl.add("§e좌클릭: 이름으로 찾기 (모루 창)");
        sl.add("§eShift+클릭: 채팅으로 찾기");
        if (v.search() != null) sl.add("§e우클릭: 검색 지우기");
        sl.add("§7띄어쓰기는 상관없고, 이름 일부만 써도 돼요.");
        put(s, 50, Material.NAME_TAG, "§e이름 검색: " + (v.search() == null ? "§7없음" : "§f" + v.search()), c -> {
            if (c == ClickType.RIGHT) { openList(p, cur.search(null)); return; }
            if (!c.isShiftClick()) { askAnvil(p, cur.search(), q -> openList(p, cur.search(q)), () -> openList(p, cur)); return; } // 1.6.2
            askChat(p, "찾을 능력 이름(일부만 써도 돼요)", q -> openList(p, cur.search(q)), () -> openList(p, cur));
        }, sl.toArray(new String[0]));
        if (v.mode() == Mode.BAN) {
            int bans = am.banned().size();
            put(s, 51, bans > 0 ? Material.LIME_CONCRETE : Material.GRAY_DYE, (bans > 0 ? "§a" : "§7") + "전체 허용", bans > 0 ? c -> confirm(p, "전체 허용", "금지한 능력 " + bans + "개를 모두 허용해요.", "ya unban all confirm", q -> openList(q, cur), true) : null,
                    "§f금지 " + bans + "개 / 추첨에 쓰는 능력 " + am.enabled().size() + "개", bans > 0 ? "금지한 능력을 모두 풀어요." : "§7금지한 능력이 없어요.", "§7한 번 더 물어봐요.", "§8명령어: /ya unban all · /ya 허용 전체");
            if (v.grade() != null) { Grade only = v.grade(); // 1.3.1: 이 등급 한 번에
                put(s, 52, Material.HOPPER_MINECART, "§e" + only.name() + " 등급 한 번에", c -> {
                    if (!admin(p)) { deny(p); return; }
                    run(p, "ya " + (c.isRightClick() ? "unban" : "ban") + " grade " + only.name()); openList(p, cur);
                }, "§c좌클릭: 이 등급 모두 금지", "§a우클릭: 이 등급 모두 허용", "§8명령어: /ya ban|unban grade " + only.name() + " · /ya 금지|허용 등급 " + only.name());
            } else put(s, 52, Material.PAPER, "§f금지 " + bans + "개 / 추첨에 쓰는 능력 " + am.enabled().size() + "개", c -> say(p, "ya banlist"), "남은 능력이 참가자보다 적으면 추첨 때 같은 능력이 겹쳐 나와요.", "§7등급을 고르면 이 칸이 '등급 한 번에'가 돼요.", "§e클릭: 금지 목록 채팅으로", "§8명령어: /ya banlist · /ya 금지목록");
        } else {
            List<String> rl = new ArrayList<>();
            if (v.mode() == Mode.GIVE) rl.add("§f받을 사람: §e" + v.to());
            rl.addAll(st);
            rl.add("§e클릭: 조건 모두 지우기");
            put(s, 51, Material.PAPER, v.mode() == Mode.GIVE ? "§f받을 사람: §e" + v.to() : "§f지금 조건", c -> openList(p, View.of(v.mode(), v.to())), rl.toArray(new String[0]));
        }
        arrows(s, now, pages, n -> openList(p, cur.page(n)));
        nav(s, p, v.mode() == Mode.GIVE ? q -> openPlayers(q, 0, true) : this::openMain);
        show(p, s);
    }

    /** 1.6.1: 능력 자세히 보기 (창 안). 관리자는 금지·허용, 나에게 주기 */
    private void openDetail(Player p, Ability a, View back) {
        AbilityManager am = plugin.abilities();
        boolean off = am.isOff(a), adm = admin(p);
        Screen s = screen("능력 정보");
        String nm = gradeColor(a.grade) + org.bukkit.ChatColor.stripColor(a.name());
        put(s, 4, AbilityIcons.of(a.id), (am.isNew(a) ? "§e(New) " : "") + nm, null, gradeColor(a.grade) + a.grade.name() + " 등급", a.tag(), a.rankText(), "§8id: " + a.id + (a.since.isEmpty() ? "" : " · " + a.since + "에 추가"));
        put(s, 20, Material.CLOCK, "§f쓰는 법", null, "§f능력 사용: §7" + a.usage(), "§c쿨타임: §f" + a.cooldownText(), "§c지속시간: §f" + a.durationText());
        List<String> sk = new ArrayList<>();
        String[] parts = a.skill.split("\n");
        for (String part : parts) sk.add("§f" + part); // 1.4.1: 기술마다 새 줄 (put 이 30글자쯤에서 접음)
        put(s, 22, Material.BOOK, "§e능력 설명", null, sk.toArray(new String[0]));
        String pl = a.passiveLine();
        if (pl != null) { List<String> pp = new ArrayList<>(); for (String x : pl.split("\n")) pp.add("§7" + x); put(s, 24, Material.KNOWLEDGE_BOOK, "§a패시브", null, pp.toArray(new String[0])); }
        put(s, 31, off ? Material.RED_STAINED_GLASS_PANE : Material.LIME_STAINED_GLASS_PANE, off ? "§c금지됨: 추첨에 안 나와요." : "§a추첨에 나와요.", null, "§8명령어: /ya info " + a.id);
        if (adm) {
            put(s, 38, off ? Material.LIME_CONCRETE : Material.RED_CONCRETE, off ? "§a허용하기" : "§c금지하기", c -> {
                if (!admin(p)) { deny(p); return; }
                run(p, "ya " + (off ? "unban " : "ban ") + a.id); openDetail(p, a, back);
            }, off ? "다시 추첨에 나오게 해요." : "추첨·재추첨에 안 나오게 해요.", "§7지금 판에 이미 받은 사람은 그대로, 다음 추첨부터", "§8명령어: /ya " + (off ? "unban " : "ban ") + a.id);
            put(s, 40, Material.BLAZE_ROD, "§a나에게 주기", c -> {
                if (!admin(p)) { deny(p); return; }
                run(p, "ya give " + p.getName() + " " + a.id); openDetail(p, a, back);
            }, "이 능력을 내가 받아요. (시험용)", "§8명령어: /ya give " + p.getName() + " " + a.id);
            boolean trying = plugin.tryMode().trying(p); // 1.6.4: 혼자 써 보기
            put(s, 39, Material.TARGET, "§a써 보기", c -> {
                if (!admin(p)) { deny(p); return; }
                p.closeInventory(); run(p, "ya try " + a.id);
            }, "이 능력을 혼자 써 봐요. 쿨타임은 바로 풀려요.", "§7철괴·금괴·철 검·능력 아이템을 줘요.", "§7끝내면 원래 능력·인벤토리·게임 모드로", "§7게임 중에는 못 써요.", "§8명령어: /ya try " + a.id + " · /ya 써보기 " + a.id);
            if (trying) put(s, 41, Material.BARRIER, "§c써 보기 끝", c -> { run(p, "ya try off"); openDetail(p, a, back); }, "원래 능력·인벤토리·게임 모드로 돌아가요.", "§8명령어: /ya try off · /ya 써보기 끄기");
            if (back.mode() == Mode.GIVE && back.to() != null && !back.to().equalsIgnoreCase(p.getName()))
                put(s, 42, Material.NETHER_STAR, "§a" + back.to() + "에게 주기", c -> {
                    if (!admin(p)) { deny(p); return; }
                    run(p, "ya give " + back.to() + " " + a.id); openDetail(p, a, back);
                }, "고른 사람에게 이 능력을 줘요.", "§8명령어: /ya give " + back.to() + " " + a.id);
        }
        put(s, 48, Material.OAK_DOOR, "§f뒤로", c -> openList(p, back), "목록의 같은 쪽으로 돌아가요.");
        put(s, 49, Material.BARRIER, "§f닫기", c -> p.closeInventory());
        show(p, s);
    }

    /** 플레이어 고르기. give 면 능력 주기, 아니면 참가 제외·포함 */
    /** 1.0.1 팀 지정: 머리를 누를 때마다 RED → BLUE → … → 지정 없음 */
    private void openTeamPick(Player p, int page) {
        GameManager g = plugin.game();
        List<Player> all = new ArrayList<>(Bukkit.getOnlinePlayers());
        int per = Math.max(1, plugin.getConfig().getInt("팀전.팀당최대인원", 2)), fixed = plugin.getConfig().getInt("팀전.팀개수", 0);
        int k = Math.min(GameManager.maxTeams(), Math.max(2, fixed > 0 ? fixed : (int) Math.ceil(all.size() / (double) per)));
        List<String> cyc = new ArrayList<>(GameManager.defaultTeamNames().subList(0, k));
        var pre = g.presets();
        for (String v : pre.values()) if (cyc.stream().noneMatch(v::equalsIgnoreCase)) cyc.add(v); // 직접 정한 이름도 순서에 넣음
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "팀 지정 (" + (now + 1) + "/" + pages + ")"); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            Player t = all.get(now * PER_PAGE + i);
            String name = t.getName(), cur = pre.get(t.getUniqueId());
            int at = -1; for (int j = 0; j < cyc.size(); j++) if (cyc.get(j).equalsIgnoreCase(cur == null ? "" : cur)) at = j;
            String next = at + 1 < cyc.size() ? cyc.get(at + 1) : null;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta m = (SkullMeta) head.getItemMeta(); m.setOwningPlayer(t); head.setItemMeta(m);
            put(s, i, head, "§e" + name + " §f: " + (cur == null ? "§7무작위" : "§a" + cur + "팀"), c -> {
                if (c.isShiftClick()) { askChat(p, name + "님의 팀 이름(1~16글자)", tn -> run(p, "ya team set " + name + " " + tn)); return; } // 1.3.1: 직접 정한 팀 이름
                run(p, next == null ? "ya team clear " + name : "ya team set " + name + " " + next); openTeamPick(p, now); },
                    "§e클릭: " + (next == null ? "지정 없음(무작위)" : next + "팀") + "으로", "§eShift+클릭: 팀 이름을 채팅으로", "§7팀당 최대 " + per + "명, 넘으면 지정되지 않아요.", "§8명령어: /ya team set " + name + " <팀> · /ya 팀 설정 " + name + " <팀>");
        }
        // 1.3.1: 지금 접속하지 않은 사람의 지정도 보이고 하나씩 지울 수 있음 (맨 아랫줄 왼쪽부터)
        int slot = 0;
        for (var en : pre.entrySet()) {
            if (Bukkit.getPlayer(en.getKey()) != null) continue;
            if (all.size() + slot >= PER_PAGE && slot >= 3) break;
            String nm = Bukkit.getOfflinePlayer(en.getKey()).getName(); String shown = nm != null ? nm : en.getKey().toString().substring(0, 8);
            int at = Math.min(PER_PAGE - 1, all.size() - now * PER_PAGE + slot);
            if (now == pages - 1 && at >= 0 && at < PER_PAGE && s.inv.getItem(at) == null) {
                put(s, at, Material.SKELETON_SKULL, "§7" + shown + " §f: §a" + en.getValue() + "팀 §7(접속 안 함)", c -> { run(p, "ya team clear " + shown); openTeamPick(p, now); }, "§e클릭: 이 지정 지우기", "§8명령어: /ya team clear " + shown + " · /ya 팀 초기화 " + shown);
            }
            slot++;
        }
        if (!pre.isEmpty()) put(s, 50, Material.TNT, "§c팀 지정 모두 지우기", c -> confirm(p, "팀 지정 모두 지우기", "팀 지정 " + pre.size() + "개를 모두 지워요. 모두 무작위가 돼요.", "ya team clear confirm", q -> openTeamPick(q, 0), true), "모두 무작위로 돌아가요.", "§7한 번 더 물어봐요.", "§8명령어: /ya team clear · /ya 팀 초기화");
        arrows(s, now, pages, n -> openTeamPick(p, n));
        nav(s, p, this::openGame);
        show(p, s);
    }

    /** 1.3.1: 부활(탈락자) / 중간 참가(미참가자) 고르기 */
    private void openPick(Player p, boolean revive) { openPick(p, revive, 0); }
    private void openPick(Player p, boolean revive, int page) {
        List<Player> all = revive ? plugin.game().eliminatedOnline() : plugin.game().outsidersOnline();
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, (revive ? "탈락자 부활" : "중간 참가") + pageText(now, pages)); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            Player t = all.get(now * PER_PAGE + i); String name = t.getName();
            ItemStack head = new ItemStack(Material.PLAYER_HEAD); SkullMeta m = (SkullMeta) head.getItemMeta(); m.setOwningPlayer(t); head.setItemMeta(m);
            Ability a = plugin.abilities().lastOf(t);
            put(s, i, head, "§e" + name, c -> { run(p, (revive ? "ya revive " : "ya join ") + name); openGame(p); },
                    revive ? "§7능력: " + (a == null ? "?" : a.name()) : "§7무작위 능력을 받아요.", revive ? "§e클릭: 부활" : "§e클릭: 참가", "§8명령어: /ya " + (revive ? "revive " : "join ") + name);
        }
        if (all.isEmpty()) put(s, 22, Material.BARRIER, "§7고를 사람이 없어요.", null);
        arrows(s, now, pages, n -> openPick(p, revive, n));
        nav(s, p, this::openGame);
        show(p, s);
    }

    /** 1.3.1: 능력 통계 (우승률 순) */
    private void openAbilityStats(Player p, int page) { openAbilityStats(p, page, null); }
    /** 1.6.6: 사람마다 고른 능력 통계 정렬 */
    private final Map<UUID, RecordManager.Sort> statSort = new HashMap<>();
    private void openAbilityStats(Player p, int page, Grade only) {
        RecordManager.Sort sort = statSort.getOrDefault(p.getUniqueId(), RecordManager.Sort.RATE);
        var all = new ArrayList<>(plugin.records().abilityStats(sort));
        if (only != null) all.removeIf(st -> st.ability().grade != only); // 1.6.0: 등급 고르기
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = screen("능력 통계 (" + (only == null ? "" : only.name() + " ") + (now + 1) + "/" + pages + ")");
        Set<Material> statIcons = new HashSet<>();
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            var st = all.get(now * PER_PAGE + i); int rank = now * PER_PAGE + i + 1;
            put(s, i, AbilityIcons.of(st.ability().id, statIcons), "§e" + rank + ". " + gradeColor(st.ability().grade) + org.bukkit.ChatColor.stripColor(st.ability().name()), null, st.ability().rankText(),
                    "§f" + st.games() + "판 · 우승 " + st.wins(), "§f우승률 §a" + String.format("%.1f", st.rate()) + "%", "§f평균 킬 §e" + String.format("%.2f", st.avgKills()), st.rankGames() > 0 ? "§f평균 순위 §e" + String.format("%.1f", st.avgRank()) + "위 §7(" + st.rankGames() + "판)" : "§7평균 순위: 1.6.4부터 쌓여요",
                    st.topGames() > 0 ? "§f평균 상위 §e" + String.format("%.0f", st.avgTop()) + "% §7(" + st.topGames() + "판, 낮을수록 좋음)" : "§7평균 상위 %: 1.6.6부터 쌓여요");
        }
        if (all.isEmpty()) put(s, 22, Material.BARRIER, only == null ? "§7아직 능력 기록이 없어요." : "§7" + only.name() + " 등급 능력의 기록이 아직 없어요.", null); // 1.6.5
        List<String> sl = new ArrayList<>();
        for (RecordManager.Sort x : RecordManager.Sort.values()) sl.add((x == sort ? "§a▶ " : "§7  ") + x.ko + (x == RecordManager.Sort.RANK || x == RecordManager.Sort.TOP ? " (낮은 순)" : " (높은 순)"));
        sl.add("§7판 수는 예전 기록까지 세요. 우승·킬은 1.3.1부터, 평균 순위는 1.6.4부터, 상위 % 는 1.6.6부터 쌓여요.");
        sl.add("§7탈락을 끈 판은 판 수·킬에만 들어가고 우승률에서는 빠져요.");
        sl.add("§e좌클릭: 다음 기준 · 우클릭: 앞 기준");
        sl.add("§8명령어: /ya stats ability [쪽] [rate|games|kills|rank|top] · /ya 기록 능력 [쪽] [우승률|판수|평균킬|평균순위|상위]");
        put(s, 50, Material.COMPARATOR, "§e정렬: §a" + sort.ko, c -> { // 1.6.6: 누를 때마다 정렬 기준이 바뀜
            RecordManager.Sort[] v = RecordManager.Sort.values();
            statSort.put(p.getUniqueId(), c.isRightClick() ? v[(sort.ordinal() + v.length - 1) % v.length] : sort.next());
            openAbilityStats(p, 0, only);
        }, sl.toArray(new String[0]));
        gradeButton(s, only, g -> openAbilityStats(p, 0, g));
        arrows(s, now, pages, n -> openAbilityStats(p, n, only));
        nav(s, p, this::openMain);
        show(p, s);
    }

    /** 1.3.1: 규칙 묶음 (클릭 = 불러오기, Shift+클릭 = 지우기, 아래 = 지금 규칙 저장) */
    private void openPresets(Player p) { openPresets(p, 0); }
    private void openPresets(Player p, int page) {
        List<String> all = plugin.presets().names();
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "관리자 - 규칙 묶음" + pageText(now, pages)); if (s == null) return;
        boolean run = plugin.game().running();
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            String name = all.get(now * PER_PAGE + i);
            put(s, i, Material.BOOK, "§e" + name, c -> {
                if (c.isShiftClick()) { confirm(p, "규칙 묶음 지우기", "'" + name + "' 규칙 묶음을 지워요.", "ya preset delete " + name + " confirm", q -> openPresets(q, now), true); return; }
                if (run) { Msg.send(p, "§c게임 중에는 규칙 묶음을 불러올 수 없어요."); return; }
                confirm(p, "규칙 묶음 불러오기", "지금 게임 규칙을 '" + name + "' 규칙 묶음으로 바꿔요.", "ya preset load " + name, q -> openPresets(q, now), true);
            }, run ? "§7게임 중에는 불러올 수 없어요." : "§e클릭: 불러오기", "§eShift+클릭: 지우기", "§8명령어: /ya preset load " + name + " · /ya 규칙 불러오기 " + name);
        }
        if (all.isEmpty()) put(s, 22, Material.BARRIER, "§7저장한 규칙 묶음이 없어요.", null);
        put(s, 47, Material.WRITABLE_BOOK, "§a지금 규칙 저장", c -> askChat(p, "규칙 묶음 이름(1~24글자, 같은 이름이면 덮어써요)", name -> { if (badTail(p, name)) { openPresets(p, now); return; } run(p, "ya preset save " + name); openPresets(p, now); }, () -> openPresets(p, now)),
                "무적·자기장·최종 구역·1.8 전투·배고픔·몹·탈락·팀·확정 시간·좌표 알림 등", "§7경기장·위치·금지 목록·기록은 빼요.", "§e클릭: 이름을 채팅으로", "§8명령어: /ya preset save <이름> · /ya 규칙 저장 <이름>");
        arrows(s, now, pages, n -> openPresets(p, n));
        nav(s, p, this::openMain);
        show(p, s);
    }

    private void openPlayers(Player p, int page, boolean give) {
        List<Player> all = new ArrayList<>(Bukkit.getOnlinePlayers());
        all.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, (give ? "능력을 줄 플레이어" : "참가 제외·포함") + " (" + (now + 1) + "/" + pages + ")"); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            Player t = all.get(now * PER_PAGE + i);
            String name = t.getName();
            Ability a = plugin.abilities().of(t);
            boolean ob = plugin.game().isOb(t);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta m = (SkullMeta) head.getItemMeta();
            m.setOwningPlayer(t);
            head.setItemMeta(m);
            if (give) put(s, i, head, "§e" + name, c -> openList(p, View.of(Mode.GIVE, name)), "§7지금 능력: " + (a == null ? "없음" : a.name()), "§e클릭: 줄 능력 고르기");
            else put(s, i, head, "§e" + name, c -> { run(p, "ya ob " + name); openPlayers(p, now, false); }, ob ? "§c다음 게임에서 빠져요." : "§a다음 게임에 참가해요.", "§e클릭: 바꾸기");
        }
        arrows(s, now, pages, n -> openPlayers(p, n, give));
        nav(s, p, this::openGame);
        show(p, s);
    }

    /** 1.2.1: 능력 금지 관리. 위 5줄 = 능력(등급 순), 누르면 금지↔허용. 아래 줄 = 쪽, 등급 고르기, 전체 허용 */
    private static final List<kr.yellowbear.yellowability.ability.Grade> GRADES = List.of(kr.yellowbear.yellowability.ability.Grade.values());
    /** 1.2.1: 기록 초기화 (위 5줄: 기록이 있는 플레이어, 맨 아랫줄: 모든 기록 초기화). 누르면 확인 화면 */
    private void openRecords(Player p, int page) {
        List<String> all = plugin.records().names();
        int pages = pages(all.size()), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "관리자 - 기록 초기화 (" + (now + 1) + "/" + pages + ")"); if (s == null) return;
        for (int i = 0; i < PER_PAGE && now * PER_PAGE + i < all.size(); i++) {
            String name = all.get(now * PER_PAGE + i);
            ItemStack head = head(name); // 1.6.5: 접속한 사람만 얼굴 (이름으로 찾으면 Mojang 조회로 서버가 멈출 수 있음)
            put(s, i, head, "§e" + name, c -> confirm(p, name + " 기록 초기화", "§f" + name + "님의 참가·우승·킬·어시스트·능력 기록을 지워요. 우승·킬 순위에서도 빠져요. §7(먼저 backups 폴더에 백업)", "ya stats reset " + name + " confirm", q -> openRecords(q, now)), "§e클릭: 이 사람 기록 초기화", "§7한 번 더 물어봐요.", "§8명령어: /ya stats reset " + name + " · /ya 기록 초기화 " + name);
        }
        if (all.isEmpty()) put(s, 22, Material.BARRIER, "§7기록이 있는 플레이어가 없어요.", null);
        put(s, 50, Material.TNT, "§c모든 기록 초기화", c -> confirm(p, "모든 기록 초기화", "§f모든 플레이어 기록과 경기 기록을 지워요. 우승 순위·킬 순위도 비워져요. 경기 파일(경기기록 폴더)은 남아요. §7(먼저 backups 폴더에 백업)", "ya stats reset all confirm", q -> openRecords(q, 0)), "우승 순위·킬 순위·내 기록·경기 기록 모두", "§7한 번 더 물어봐요.", "§8명령어: /ya stats reset all · /ya 기록 초기화 전체");
        arrows(s, now, pages, n -> openRecords(p, n));
        nav(s, p, this::openMain);
        show(p, s);
    }

    // ---------- 1.4.0 시험용 NPC ----------
    private static final int NPC_PER = 16;
    private String npcFreeName() { for (int k = 1; ; k++) if (plugin.npc().get("NPC" + k) == null) return "NPC" + k; }

    private void openNpc(Player p) { openNpc(p, 0); }
    /** 1.6.1: NPC 목록은 쪽마다 16개 (28~35, 37~44칸). 45칸(이전 쪽)과 겹치지 않음 */
    private void openNpc(Player p, int page) {
        var nm = plugin.npc();
        int total = nm == null || !nm.ready() ? 0 : nm.list().size();
        int pages = Math.max(1, (total + NPC_PER - 1) / NPC_PER), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "관리자 - 시험용 NPC" + pageText(now, pages)); if (s == null) return;
        if (nm == null || !nm.ready()) {
            put(s, 22, Material.BARRIER, "§c시험용 NPC 를 쓸 수 없어요", null, "이 서버 버전에서는 꺼져 있어요.", "§7" + (nm == null ? "" : nm.why()));
            nav(s, p, this::openMain); show(p, s); return;
        }
        label(s, 9, "소환");
        put(s, 10, Material.PLAYER_HEAD, "§a스티브로 소환", c -> { run(p, "ya npc spawn " + npcFreeName()); later(p, 10, this::openNpc); }, "내 자리에 NPC 를 불러요 (이름 자동).", "§7스스로 움직이거나 공격하지 않고, 피해·넉백·효과는 받아요.", "§8명령어: /ya npc spawn <이름>");
        put(s, 11, head(p.getName()), "§a내 스킨으로 소환", c -> { run(p, "ya npc spawn " + npcFreeName() + " " + p.getName()); later(p, 40, this::openNpc); }, "내 닉네임의 스킨을 입힌 NPC 를 불러요.", "§7스킨을 못 찾으면 스티브", "§8명령어: /ya npc spawn <이름> <닉네임>");
        put(s, 12, Material.WRITABLE_BOOK, "§a다른 닉네임 스킨으로 소환", c -> { p.closeInventory(); Msg.send(p, "§e채팅에 §f/ya npc spawn <이름> <스킨 닉네임> §e을 써 주세요. §7(한글: /ya 엔피시 소환 <이름> <닉네임>)"); }, "이름과 스킨 닉네임을 직접 정해요.", "§e클릭: 채팅 안내");
        label(s, 18, "전체 갑옷");
        int slot = 19;
        for (var e : YaCommand.NPC_ARMOR.entrySet()) {
            Material m = e.getKey().equals("none") ? Material.BARRIER : Material.valueOf(e.getKey().toUpperCase(java.util.Locale.ROOT) + "_CHESTPLATE");
            String key = e.getKey(), ko = e.getValue();
            put(s, slot++, m, "§f모두 " + (key.equals("none") ? "갑옷 벗기기" : ko + " 갑옷"), c -> { run(p, "ya npc armor all " + key); openNpc(p, now); }, "모든 NPC 에게 한 번에 입혀요.", "§8명령어: /ya npc armor all " + key);
        }
        label(s, 27, "NPC 목록");
        var list = nm.list();
        for (int i = 0; i < NPC_PER && now * NPC_PER + i < list.size(); i++) {
            var n = list.get(now * NPC_PER + i);
            var v = nm.body(n);
            String hp = v == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", v.getHealth());
            put(s, 28 + i + (i >= 8 ? 1 : 0), /* i 0~7 → 28~35, 8~15 → 37~44 */ n.skinFound() ? head(n.skinName()) : new ItemStack(Material.PLAYER_HEAD), "§e" + n.name(), c -> openNpcOne(p, n.name()),
                    "스킨: " + (n.skinFound() ? n.skinName() : "스티브"), "체력: §c" + hp, v == null ? "§7(없음)" : "위치: X " + v.getLocation().getBlockX() + " Y " + v.getLocation().getBlockY() + " Z " + v.getLocation().getBlockZ(), "§e클릭: 갑옷·이동·제거");
        }
        if (list.isEmpty()) put(s, 31, Material.GRAY_DYE, "§7NPC 가 없어요", null, "위의 소환 버튼으로 불러요.");
        if (!list.isEmpty()) put(s, 50, Material.TNT, "§c모두 제거", c -> confirm(p, "NPC 모두 제거", "시험용 NPC " + list.size() + "개를 모두 지워요.", "ya npc remove all", q -> openNpc(q, 0), true), "§8명령어: /ya npc remove all");
        arrows(s, now, pages, n -> openNpc(p, n));
        nav(s, p, this::openMain);
        show(p, s);
    }

    private void openNpcOne(Player p, String name) {
        var nm = plugin.npc();
        var n = nm.get(name);
        if (n == null) { openNpc(p); return; }
        Screen s = adm(p, "NPC - " + n.name()); if (s == null) return;
        var v = nm.body(n);
        put(s, 4, n.skinFound() ? head(n.skinName()) : new ItemStack(Material.PLAYER_HEAD), "§e" + n.name(), null, "스킨: " + (n.skinFound() ? n.skinName() : "스티브"), "체력: §c" + (v == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f", v.getHealth())));
        label(s, 18, "갑옷");
        int slot = 19;
        for (var e : YaCommand.NPC_ARMOR.entrySet()) {
            Material m = e.getKey().equals("none") ? Material.BARRIER : Material.valueOf(e.getKey().toUpperCase(java.util.Locale.ROOT) + "_CHESTPLATE");
            String key = e.getKey();
            put(s, slot++, m, "§f" + (key.equals("none") ? "갑옷 벗기기" : e.getValue() + " 갑옷"), c -> { run(p, "ya npc armor " + n.name() + " " + key); openNpcOne(p, name); }, "§8명령어: /ya npc armor " + n.name() + " " + key);
        }
        label(s, 27, "관리");
        put(s, 28, Material.ENDER_PEARL, "§a내 자리로 옮기기", c -> { if (v != null) { v.teleport(p.getLocation()); kr.yellowbear.yellowability.npc.NpcManager.face(v, p.getLocation().getYaw()); } openNpcOne(p, name); }, "NPC 를 지금 내 자리로 옮겨요.");
        put(s, 29, Material.COMPASS, "§aNPC 에게 가기", c -> { if (v != null) { p.closeInventory(); p.teleport(v.getLocation()); } }, "내가 NPC 자리로 가요.");
        put(s, 30, Material.GOLDEN_APPLE, "§a체력·효과 되돌리기", c -> { if (v != null) { v.setHealth(v.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue()); v.getActivePotionEffects().forEach(x -> v.removePotionEffect(x.getType())); v.setFireTicks(0); } openNpcOne(p, name); }, "체력을 가득 채우고 효과·불을 없애요.");
        put(s, 34, Material.TNT, "§c이 NPC 제거", c -> confirm(p, "NPC 제거", n.name() + " 을(를) 지워요.", "ya npc remove " + n.name(), this::openNpc, true), "§8명령어: /ya npc remove " + n.name());
        nav(s, p, this::openNpc);
        show(p, s);
    }

    private static ItemStack head(String owner) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        Player on = Bukkit.getPlayerExact(owner); // 접속한 사람만 (이름으로 찾으면 서버가 멈출 수 있어서)
        if (on != null && it.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta m) { m.setOwningPlayer(on); it.setItemMeta(m); }
        return it;
    }

    private void later(Player p, long ticks, Consumer<Player> open) { Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) open.accept(p); }, ticks); }

    /** 되돌리기 어려운 버튼은 한 번 더 물어봄 */
    private void confirm(Player p, String what, String why, String command, Consumer<Player> before) { confirm(p, what, why, command, before, false); }

    /** stay 면 한 뒤에 앞 화면으로 돌아감 (결과를 화면에서 바로 볼 수 있을 때) */
    private void confirm(Player p, String what, String why, String command, Consumer<Player> before, boolean stay) {
        Screen s = adm(p, visible(what) <= 14 ? what + " - 확인" : "정말 할까요?"); if (s == null) return; // 1.6.1: 제목은 짧게, 긴 이름은 아래 종이에
        put(s, 22, Material.PAPER, "§e" + what, null, why);
        put(s, 29, Material.LIME_CONCRETE, "§a네, 할게요", c -> { if (stay) { run(p, command); before.accept(p); } else say(p, command); }, why);
        put(s, 33, Material.RED_CONCRETE, "§c아니요", c -> before.accept(p), "앞 화면으로 돌아가요.");
        nav(s, p, before);
        show(p, s);
    }

    // ---------- 도우미 ----------
    /** 1.3.1: 숫자 뒤 (으)로 (3·6·10 → 으로) */
    static String ro(int n) { int d = n % 10; return d == 3 || d == 6 || d == 0 ? "으로" : "로"; }

    /** 1.0.3: 줄 이름표 (누를 수 없음). 노란 유리, 관리자 줄은 빨간 유리 */
    private void label(Screen s, int slot, String name) {
        boolean red = name.startsWith("§c");
        put(s, slot, red ? Material.RED_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE, (red ? "§c" : "§6") + "▶ " + name.replaceAll("§.", ""), null, "§7이 줄: " + name.replaceAll("§.", ""));
    }

    /** 설명(why) 다음에 고정 줄을 붙임. 설명 중 §8명령어 줄은 맨 끝으로 */
    private static String[] lines(String[] why, String... more) {
        List<String> l = new ArrayList<>(), c = new ArrayList<>();
        for (String w : why) (w != null && w.startsWith("§8명령어") ? c : l).add(w);
        l.addAll(List.of(more)); l.addAll(c);
        return l.toArray(new String[0]);
    }

    private static int pages(int n) { return Math.max(1, (n + PER_PAGE - 1) / PER_PAGE); }

    /** 관전자 이동: 살아 있는 참가자 머리, 누르면 그 자리로 (관전자 그대로). 45명씩 */
    private static final boolean PAPER = has("io.papermc.paper.event.player.AsyncChatEvent");
    private static boolean has(String c) { try { Class.forName(c); return true; } catch (Throwable t) { return false; } }

    /** 관전자 이동. 관전자 모드에서는 창을 눌러도 서버(Paper·Spigot 모두)에 전해지지 않아서, 누를 수 있는 채팅 목록으로 보여 줌 */
    public void openWatch(Player p, int page) {
        List<Player> list = plugin.game().alivePlayers();
        if (!PAPER || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) { watchChat(p, list, page); return; } // 관전자 창 클릭은 서버에 오지 않아서 누를 수 있는 채팅 목록
        int pages = Math.max(1, (list.size() + 44) / 45), now = Math.max(0, Math.min(page, pages - 1));
        Screen s = screen("관전 - 이동할 사람" + (pages > 1 ? " (" + (now + 1) + "/" + pages + ")" : ""));
        GameManager g = plugin.game();
        for (int i = now * 45, slot = 0; i < Math.min(list.size(), now * 45 + 45); i++, slot++) {
            Player t = list.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta sm) { sm.setOwningPlayer(t); head.setItemMeta(sm); }
            org.bukkit.Location l = t.getLocation();
            String name = (g.teamMode() ? g.teamColor(t).toString() : "§f") + t.getName();
            put(s, slot, head, name, c -> {
                if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) { p.closeInventory(); return; }
                if (!t.isOnline() || !g.isAlive(t)) { Msg.send(p, "§c그 사람은 이제 게임 중이 아니에요."); openWatch(p, now); return; }
                p.closeInventory(); p.teleport(t.getLocation()); Msg.bar(p, "§f" + t.getName() + " §7에게 이동했어요.");
            }, "§c체력: §f" + Math.round(t.getHealth() * 10) / 10.0 + " / " + Math.round(t.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue()),
                    "§f좌표: X " + l.getBlockX() + " Y " + l.getBlockY() + " Z " + l.getBlockZ(), "§8누르면 이 사람 자리로 가요.");
        }
        arrows(s, now, pages, n -> openWatch(p, n));
        put(s, 49, Material.BARRIER, "§f닫기", c -> p.closeInventory());
        show(p, s);
    }

    /**
     * 1.2.1 관전자 메뉴: 마인크래프트 서버는 관전자 모드의 창 클릭을 받지 않고 버림 (Paper·Spigot 모두, 클릭 이벤트가 안 옴).
     * 그래서 관전자가 /ya menu 를 열면 같은 버튼을 누를 수 있는 채팅 줄로 보여 줌. 게임 모드는 바꾸지 않음.
     */
    private void specChat(Player p) {
        GameManager g = plugin.game();
        p.sendMessage("§6━━━━━ §e관전자 메뉴 §7(눌러서 실행) §6━━━━━");
        p.sendMessage("§7관전자 모드에서는 창 버튼이 눌러지지 않아서 채팅 버튼으로 보여 줘요.");
        chatRow(p, "내 능력", "§e[내 능력]", "/ya help", "지금 내 능력 설명", g.undecided(p) ? "§a[확정]" : null, "/ya yes", "추첨된 능력으로 정해요", g.undecided(p) ? "§c[재추첨]" : null, "/ya no", "능력을 다시 뽑아요",
                plugin.abilities().of(p) instanceof kr.yellowbear.yellowability.ability.Absorber ? "§d[흡수한 능력]" : null, "/ya absorb", "흡수한 능력 목록");
        chatRow(p, "정보", "§f[게임 상태]", "/ya status", "지금 단계와 생존자", "§f[내 기록]", "/ya stats", "참가·우승·킬·어시스트·많이 쓴 능력", "§f[우승 순위]", "/ya top", "우승 TOP 10", "§f[킬 순위]", "/ya killtop", "킬 TOP 10 + 내 순위");
        chatRow(p, "", "§f[능력 목록]", "/ya info", "모든 능력 (쪽마다 10개)", "§f[명령어 도움말]", "/ya commands", "모든 명령어", g.running() && !g.isAlive(p) ? "§b[관전 이동]" : null, "/ya watch", "살아 있는 사람에게 이동");
        if (admin(p)) {
            boolean draw = g.state() == GameManager.State.DRAW, prep = g.state() == GameManager.State.PREP;
            chatRow(p, "§c관리자", g.running() ? null : "§a[개인전 시작]", "/ya start solo", "개인전 시작", g.running() ? null : "§a[팀전 시작]", "/ya start team", "팀전 시작 (3명부터)",
                    draw ? "§a[모두 확정]" : null, "/ya skip", "추첨 중 모두 능력 확정", prep ? "§a[무적 스킵]" : null, "/ya safe skip", "남은 무적 시간 끝내기", g.running() ? "§c[게임 종료]" : null, "/ya stop", "게임을 멈추고 맵·플레이어를 되돌려요");
            chatRow(p, "", "§e[불참 켜기/끄기]", "/ya ob", "다음 게임 추첨에서 빠지기·참가", "§e[플레이어별 능력]", "/ya alist", "누가 어떤 능력인지", "§e[금지 목록]", "/ya banlist", "금지한 능력");
            p.sendMessage("§7다른 관리자 설정 화면은 관전자가 아닐 때 /ya menu 로 열어요.");
        }
        p.sendMessage("§6━━━━━━━━━━━━━━━━━━━━━━━━");
    }

    /** 이름표 + (글, 명령어, 설명) 묶음들. 글이 null 이면 그 버튼은 뺌 */
    private static void chatRow(Player p, String label, String... t) {
        net.md_5.bungee.api.chat.TextComponent line = new net.md_5.bungee.api.chat.TextComponent(net.md_5.bungee.api.chat.TextComponent.fromLegacyText(label.isEmpty() ? "§6   " : "§6▶ " + (label.startsWith("§") ? label : "§6" + label) + " "));
        int n = 0;
        for (int i = 0; i + 2 < t.length; i += 3) {
            if (t[i] == null) continue;
            net.md_5.bungee.api.chat.TextComponent b = new net.md_5.bungee.api.chat.TextComponent(net.md_5.bungee.api.chat.TextComponent.fromLegacyText(t[i]));
            b.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND, t[i + 1]));
            b.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT, new net.md_5.bungee.api.chat.hover.content.Text("§f" + t[i + 2] + "\n§8명령어: " + t[i + 1])));
            line.addExtra(b); line.addExtra(" "); n++;
        }
        if (n > 0) p.spigot().sendMessage(line);
    }

    private static final int WATCH_PER = 10;
    /** 1.6.1: 관전 채팅 목록도 10명씩 쪽으로 ([이전 쪽]/[다음 쪽] 을 누르면 /ya watch <쪽>) */
    private void watchChat(Player p, List<Player> list, int page) {
        GameManager g = plugin.game();
        int pages = Math.max(1, (list.size() + WATCH_PER - 1) / WATCH_PER), now = Math.max(0, Math.min(page, pages - 1));
        p.sendMessage("§e----- 관전: 이름을 누르면 이동" + (pages > 1 ? " §7(" + (now + 1) + "/" + pages + "쪽)" : "") + " §e-----");
        if (list.isEmpty()) p.sendMessage("§7살아 있는 사람이 없어요.");
        int i = now * WATCH_PER;
        for (Player t : list.subList(now * WATCH_PER, Math.min(list.size(), now * WATCH_PER + WATCH_PER))) {
            org.bukkit.Location l = t.getLocation();
            String far = l.getWorld() == p.getWorld() ? " §7| §f" + (int) l.distance(p.getLocation()) + "칸" : ""; // 1.6.2: 나와의 거리
            net.md_5.bungee.api.chat.TextComponent c = new net.md_5.bungee.api.chat.TextComponent(net.md_5.bungee.api.chat.TextComponent.fromLegacyText("§f" + (++i) + ". " + (g.teamMode() ? g.teamColor(t).toString() : "§f") + t.getName()
                    + " §7| §c체력 §f" + Math.round(t.getHealth() * 10) / 10.0 + far + " §7| §fX " + l.getBlockX() + " Y " + l.getBlockY() + " Z " + l.getBlockZ() + " §a[이동]"));
            c.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND, "/ya watch " + t.getName()));
            c.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT, new net.md_5.bungee.api.chat.hover.content.Text("§7눌러서 " + t.getName() + "에게 이동")));
            p.spigot().sendMessage(c);
        }
        if (pages > 1) chatRow(p, "", now > 0 ? "§e[이전 쪽]" : null, "/ya watch " + now, (now) + "쪽 보기", now < pages - 1 ? "§e[다음 쪽]" : null, "/ya watch " + (now + 2), (now + 2) + "쪽 보기");
        if (!list.isEmpty()) chatRow(p, "", "§b[다음 사람]", "/ya watch next", "살아 있는 다음 사람에게 차례로 이동", "§7[새로 고침]", "/ya watch " + (now + 1), "체력·위치를 다시 보기"); // 1.6.2
        p.sendMessage("§7숫자 키 1(관전 메뉴)로도 사람에게 갈 수 있어요. Shift 두 번: 이 목록");
        p.sendMessage("§e-----------------");
    }

    private final Map<UUID, UUID> lastWatched = new HashMap<>();

    /** /ya watch <닉> */
    public void watchTo(Player p, String name) {
        if (plugin.game().isAlive(p)) { Msg.send(p, "§c살아 있는 동안에는 관전 이동을 쓸 수 없어요."); return; } // 1.6.3
        if (name.matches("\\d{1,2}")) { openWatch(p, Integer.parseInt(name) - 1); return; } // 1.6.1: /ya watch <쪽> (닉네임은 3글자 이상이라 겹치지 않음)
        Player t = Bukkit.getPlayerExact(name);
        if (name.equalsIgnoreCase("next") && (t == null || !plugin.game().isAlive(t))) { // 1.6.2: 살아 있는 다음 사람에게 차례로
            List<Player> list = plugin.game().alivePlayers();
            if (list.isEmpty()) { Msg.send(p, "§7살아 있는 사람이 없어요."); return; }
            UUID last = lastWatched.get(p.getUniqueId());
            int at = 0;
            for (int i = 0; i < list.size(); i++) if (list.get(i).getUniqueId().equals(last)) at = (i + 1) % list.size();
            t = list.get(at);
        }
        if (t == null || !plugin.game().isAlive(t)) { Msg.send(p, "§c그 사람은 지금 게임 중이 아니에요."); return; }
        lastWatched.put(p.getUniqueId(), t.getUniqueId());
        p.teleport(watchSpot(t)); Msg.bar(p, "§f" + t.getName() + " §7에게 이동했어요.");
    }

    /** 1.6.2: 그 사람 몸속(머리 안)이 아니라 조금 뒤·위에서 그 사람을 바라보는 자리. 막혀 있으면 더 가까이, 그래도 막히면 머리 위 */
    private static org.bukkit.Location watchSpot(Player t) {
        org.bukkit.Location base = t.getLocation();
        org.bukkit.util.Vector back = base.getDirection().setY(0);
        if (back.lengthSquared() < 1e-4) back = new org.bukkit.util.Vector(0, 0, 1); else back.normalize();
        org.bukkit.util.Vector eye = t.getEyeLocation().toVector();
        for (double d : new double[]{3.0, 2.0, 1.2}) {
            org.bukkit.Location c = base.clone().subtract(back.clone().multiply(d)).add(0, 0.6, 0);
            if (!c.getBlock().isPassable() || !c.clone().add(0, 1, 0).getBlock().isPassable() || !c.clone().add(0, 2, 0).getBlock().isPassable()) continue;
            c.setDirection(eye.clone().subtract(c.toVector().add(new org.bukkit.util.Vector(0, 1.62, 0))));
            return c;
        }
        org.bukkit.Location up = base.clone().add(0, 1.2, 0);
        if (up.clone().add(0, 1, 0).getBlock().isPassable() && up.clone().add(0, 2, 0).getBlock().isPassable()) { up.setPitch(60f); return up; }
        return base;
    }

    // ---------- 저장한 경기장 ----------
    /** 1.3.1: 채팅 입력 기다림 (60초 지나면 끝) */
    private record Ask(Consumer<String> then, long until) {}
    private final Map<java.util.UUID, Ask> asking = new java.util.concurrent.ConcurrentHashMap<>();

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) { asking.remove(e.getPlayer().getUniqueId()); }

    private void openSaved(Player p) { openSaved(p, 0); }
    private void openSaved(Player p, int page) {
        ArenaManager ar = plugin.arena();
        List<String> names = ar.savedNames();
        String cur = ar.current();
        int pages = pages(names.size()), pg = Math.max(0, Math.min(page, pages - 1));
        Screen s = adm(p, "저장한 경기장" + pageText(pg, pages)); if (s == null) return;
        for (int i = 0; i < PER_PAGE && pg * PER_PAGE + i < names.size(); i++) {
            String n = names.get(pg * PER_PAGE + i);
            List<String> v = ar.savedVertices(n);
            boolean now = n.equals(cur);
            put(s, i, now ? Material.FILLED_MAP : Material.MAP, (now ? "§a" : "§f") + n + (now ? " §a(지금)" : ""), c -> {
                if (c.isShiftClick()) confirm(p, "'" + n + "' 저장 지우기", "저장 목록에서만 지워요. 지금 꼭짓점은 그대로예요.", "ya arena delete confirm " + n, q -> openSaved(q, pg));
                else { run(p, "ya arena load " + n); openSaved(p, pg); }
            }, "§7꼭짓점 " + v.size() + "개 · " + ArenaManager.shape(v) + " · " + v.get(0).split(";")[0], "§8누르면 불러오기 (다음 게임부터)", "§8Shift+누르면 지우기");
        }
        put(s, 47, Material.WRITABLE_BOOK, "§a지금 경기장 저장", c -> askChat(p, "저장할 경기장 이름(한글·띄어쓰기 가능)", name -> { if (badTail(p, name)) { openSaved(p, pg); return; } run(p, "ya arena save " + name); openSaved(p, pg); }, () -> openSaved(p, pg)),
                "지금 꼭짓점을 이름으로 저장해요.", "§7이름은 채팅으로 받아요.", "§8명령어: /ya arena save <이름> · /ya 경기장 저장 <이름>");
        if (names.isEmpty()) put(s, 22, Material.BARRIER, "§7저장한 경기장이 없어요.", null);
        arrows(s, pg, pages, n -> openSaved(p, n));
        nav(s, p, this::openArena);
        show(p, s);
    }

    /** 이름을 기다리는 중이면 채팅을 가로채서 이름으로 씀 */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onAskChat(org.bukkit.event.player.AsyncPlayerChatEvent e) {
        Ask k = asking.remove(e.getPlayer().getUniqueId());
        if (k == null || k.until() < System.currentTimeMillis()) return; // 1.3.1: 60초가 지나면 보통 채팅
        e.setCancelled(true);
        String m = e.getMessage().trim();
        Bukkit.getScheduler().runTask(plugin, () -> { if (e.getPlayer().isOnline()) k.then().accept(m); });
    }

    private Screen screen(String title) {
        Screen s = new Screen();
        s.inv = Bukkit.createInventory(s, 54, title(title));
        return s;
    }

    /** 1.6.1: 창 제목은 보이는 글자 22자까지 (넘으면 … 로 줄임) */
    private static String title(String t) {
        if (visible(t) <= 22) return t;
        String plain = org.bukkit.ChatColor.stripColor(t);
        return plain.substring(0, 21) + "…";
    }

    /** 색 코드(§x)를 뺀 글자 수 */
    private static int visible(String s) { return org.bukkit.ChatColor.stripColor(s).length(); }

    private void put(Screen s, int slot, Material m, String name, Consumer<ClickType> act, String... lore) { put(s, slot, new ItemStack(m), name, act, lore); }

    private void put(Screen s, int slot, ItemStack it, String name, Consumer<ClickType> act, String... lore) {
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(name);
        List<String> l = new ArrayList<>();
        for (String x : lore) if (x != null) l.addAll(wrapLine(x.startsWith("§") ? x : "§7" + x, LORE_WIDTH)); // 1.6.1: 긴 줄은 30글자쯤에서 접음
        m.setLore(l);
        // 1.21 에서는 속성이 비어 있어야 '공격 피해' 같은 줄이 확실히 숨겨짐
        m.setAttributeModifiers(com.google.common.collect.ImmutableMultimap.of());
        m.addItemFlags(ItemFlag.values());
        it.setItemMeta(m);
        s.inv.setItem(slot, it);
        if (act != null) s.act.put(slot, act);
    }

    /** 모든 화면 같은 자리: 45 이전 쪽, 48 뒤로, 49 닫기, 53 다음 쪽 */
    private void nav(Screen s, Player p, Consumer<Player> to) {
        put(s, 48, Material.OAK_DOOR, "§f뒤로", c -> to.accept(p), "앞 화면으로 돌아가요.");
        put(s, 49, Material.BARRIER, "§f닫기", c -> p.closeInventory());
    }

    /** 1.6.0: 등급 고르기 단추 (46번 칸). 좌클릭 다음 등급, 우클릭 이전 등급, 전체 → GOD → … → F → 전체 */
    private void gradeButton(Screen s, Grade only, Consumer<Grade> go) {
        Grade next = only == null ? GRADES.get(0) : only.ordinal() + 1 < GRADES.size() ? GRADES.get(only.ordinal() + 1) : null;
        Grade prev = only == null ? GRADES.get(GRADES.size() - 1) : only.ordinal() > 0 ? GRADES.get(only.ordinal() - 1) : null;
        put(s, 46, Material.HOPPER, "§e등급: " + (only == null ? "§f전체" : only.label), c -> go.accept(c.isRightClick() ? prev : next), "전체 → GOD → L → … → F → 전체",
                "§e좌클릭: 다음 등급 (" + (next == null ? "전체" : next.name()) + ")", "§e우클릭: 이전 등급 (" + (prev == null ? "전체" : prev.name()) + ")");
    }

    private void arrows(Screen s, int now, int pages, Consumer<Integer> go) {
        if (now > 0) put(s, 45, Material.ARROW, "§f이전 쪽", c -> go.accept(now - 1));
        if (now < pages - 1) put(s, 53, Material.ARROW, "§f다음 쪽", c -> go.accept(now + 1));
    }

    private void show(Player p, Screen s) {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = pane.getItemMeta();
        m.setDisplayName(" ");
        pane.setItemMeta(m);
        for (int i = 0; i < s.inv.getSize(); i++) if (s.inv.getItem(i) == null) s.inv.setItem(i, pane);
        p.openInventory(s.inv);
    }

    /** 설명을 띄어쓰기에서 나눔 (한 줄 약 30글자) */
    private static List<String> wrap(String text, String color) { return wrapLine(color + text, LORE_WIDTH); }

    private static final int LORE_WIDTH = 30;

    /** 1.6.1: 한 줄이 max 글자(색 코드 빼고)를 넘으면 띄어쓰기에서 나눔. 띄어쓰기 없이 길면 글자에서 자름. 다음 줄은 앞 줄 끝 색을 이어 씀 */
    static List<String> wrapLine(String line, int max) {
        List<String> out = new ArrayList<>();
        if (visible(line) <= max) { out.add(line); return out; }
        StringBuilder cur = new StringBuilder(); int len = 0;
        for (String w : line.split(" ", -1)) {
            int wl = visible(w);
            if (len > 0 && len + 1 + wl > max) { String done = cur.toString(); out.add(done); cur = new StringBuilder(org.bukkit.ChatColor.getLastColors(done)); len = 0; }
            if (len > 0) { cur.append(' '); len++; }
            for (int i = 0; i < w.length(); i++) { // 너무 긴 낱말은 글자 단위로
                char ch = w.charAt(i);
                if (ch == '§' && i + 1 < w.length()) { cur.append(ch).append(w.charAt(++i)); continue; }
                if (len >= max) { String done = cur.toString(); out.add(done); cur = new StringBuilder(org.bukkit.ChatColor.getLastColors(done)); len = 0; }
                cur.append(ch); len++;
            }
        }
        if (len > 0 || out.isEmpty()) out.add(cur.toString());
        return out;
    }

    private void run(Player p, String command) { p.performCommand(command); }

    /** 결과가 채팅으로 나오는 버튼: 화면을 닫아 채팅이 보이게 함 */
    private void say(Player p, String command) { p.closeInventory(); run(p, command); }

    // ---------- 클릭 ----------
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Screen s)) return;
        boolean blocked = e.isCancelled(); // 시간 정지처럼 이미 막힌 상태
        e.setCancelled(true); // 꺼내기·넣기·Shift 옮기기 모두 막음
        if (blocked || !(e.getWhoClicked() instanceof Player p)) return;
        if (s.admin && !admin(p)) { Bukkit.getScheduler().runTask(plugin, () -> deny(p)); return; } // 1.6.1: 관리자 화면은 누를 때마다 권한 확인
        Consumer<ClickType> act = e.getRawSlot() < 0 || e.getRawSlot() >= s.inv.getSize() ? null : s.act.get(e.getRawSlot());
        ClickType c = e.getClick();
        if (act == null || !(c == ClickType.LEFT || c == ClickType.RIGHT || c.isShiftClick())) return;
        Bukkit.getScheduler().runTask(plugin, () -> { // 클릭 처리 중에 화면을 바꾸지 않게 다음 틱에
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder() != s) return; // 빠르게 두 번 누른 것
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.2f);
            act.accept(c);
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof Screen) e.setCancelled(true); }

    /** 플러그인이 꺼질 때 열린 화면을 닫음 (막는 코드가 없어져 아이템을 꺼낼 수 있게 되는 것 방지) */
    public void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder() instanceof Screen || anvils.containsKey(p.getUniqueId())) p.closeInventory();
    }
}
