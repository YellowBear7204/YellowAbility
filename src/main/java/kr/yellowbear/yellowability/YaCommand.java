package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;

/** /ya (별칭 /능력). 모든 하위 명령어는 한글·영어 둘 다 받음 */
public class YaCommand implements CommandExecutor, TabCompleter {
    private final YellowAbility plugin;
    public YaCommand(YellowAbility plugin) { this.plugin = plugin; }

    /** 영어 이름 → 한글 별칭들 */
    private static final Map<String, List<String>> ALIAS = new LinkedHashMap<>();
    static {
        a("help", "도움말", "내능력"); a("start", "시작"); a("stop", "종료"); a("yes", "예", "확정"); a("skip", "스킵", "모두확정"); a("no", "아니오", "재추첨");
        a("alist", "능력자목록", "목록"); a("info", "정보"); a("stats", "기록"); a("watch", "관전이동"); a("top", "순위"); a("killtop", "킬순위"); a("ban", "금지"); a("unban", "허용"); a("banlist", "금지목록");
        a("status", "상태"); a("give", "부여"); a("ob", "불참", "관전"); a("hide", "숨김");
        a("arena", "경기장"); a("final", "최종장소"); a("border", "자기장"); a("skiptp", "이동생략"); a("bar", "보스바"); a("wait", "대기"); a("teamsize", "팀인원"); a("confirmtime", "확정시간"); a("reload", "리로드");
        a("commands", "명령어"); a("ability", "능력"); a("menu", "메뉴"); a("absorb", "흡수"); a("search", "검색"); // 1.6.1: 명령어 목록 = commands (ability·능력은 숨은 옛 이름)
        a("center", "중심"); a("size", "크기"); a("pos1", "모서리1"); a("pos2", "모서리2"); a("auto", "자동");
        a("reset", "초기화"); a("solo", "개인전"); a("team", "팀전", "팀"); a("elimination", "탈락"); a("set", "설정"); a("count", "인원");
        a("mob", "몹"); a("hunger", "배고픔"); a("regen", "자연회복"); a("delay", "딜레이"); a("shield", "방패"); a("sweep", "휩쓸기"); a("snowball", "눈덩이"); a("kit", "무장"); a("level", "레벨"); a("safe", "무적"); a("weapon", "무기"); a("armor", "방어"); a("endtp", "종료이동"); a("version", "버전"); a("save", "저장"); a("load", "불러오기"); a("delete", "삭제", "지우기"); a("scoreboard", "스코어보드"); a("address", "주소"); a("teamcount", "팀개수"); a("keepinv", "인벤세이브"); a("quitsafe", "나가기보호"); a("setspawn", "스폰설정"); a("coords", "좌표"); a("alisthide", "탈락숨김"); a("killlog", "킬로그"); a("durability", "내구도"); a("time", "시간"); a("weather", "날씨"); a("tpall", "티피올"); a("startpos", "시작위치");
        a("day", "낮"); a("night", "밤"); a("clear", "전부삭제"); a("rain", "비"); a("confirm", "확인"); a("add", "추가"); a("remove", "삭제"); a("list", "보기");
        a("random", "무작위"); a("reroll", "재추첨횟수"); a("duplicate", "중복허용"); a("damage", "밖피해"); a("damagetime", "피해간격"); a("default", "기본"); a("grade", "등급"); a("all", "전체"); a("spawn", "스폰"); a("points", "지정"); a("on", "켜기"); a("off", "끄기");
        a("astats", "능력통계"); a("revive", "부활"); a("join", "참가"); a("preset", "규칙"); // 1.3.1
        a("npc", "엔피시", "NPC"); // 1.4.0 시험용 NPC
        a("try", "써보기"); a("file", "파일"); a("max", "최대"); // 1.6.4
    }
    /** 1.3.1: 영어 별칭 (옛 이름 → 지금 이름) */
    private static final Map<String, String> EN = Map.of("me", "help");

    /** 메뉴 설명용: 영어 명령어의 한글 이름 (없으면 null) */
    public static String ko(String en) { List<String> k = ALIAS.get(en); return k == null || k.isEmpty() ? null : k.get(0); }
    private static void a(String en, String... ko) { ALIAS.put(en, Arrays.asList(ko)); }

    private static String norm(String s) {
        String l = s.toLowerCase(Locale.ROOT);
        if (ALIAS.containsKey(l)) return l;
        if (EN.containsKey(l)) return EN.get(l);
        for (Map.Entry<String, List<String>> e : ALIAS.entrySet()) if (e.getValue().contains(s)) return e.getKey();
        return l;
    }

    /** 관리자 전용 명령어 */
    private static final List<String> ADMIN = List.of("start", "stop", "ob", "skip", "elimination", "team", "alist", "teamsize", "confirmtime", "ban", "unban", "banlist", "arena", "final", "border", "give", "try", "mob", "hunger", "regen", "version", "scoreboard", "teamcount", "setspawn", "keepinv", "quitsafe", "shield", "kit", "level", "safe", "coords", "alisthide", "killlog", "durability", "endtp", "time", "weather", "tpall", "startpos", "reload", "reroll", "duplicate", "revive", "join", "preset", "npc",
            "delay", "sweep", "snowball", "weapon", "armor"); // 1.6.1: /ya version <항목> 줄임 (숨김)

    /** 1.6.1: 계속 동작하지만 탭 목록·도움말에서는 뺀 옛 이름 */
    private static final Set<String> HIDDEN = Set.of("ability", "astats", "teamsize", "teamcount", "delay", "sweep", "snowball", "weapon", "armor", "alisthide");

    /** 1.6.2: 뒤에 아무것도 받지 않는 명령 */
    private static final Set<String> NOARG = Set.of("stop", "reload", "setspawn", "status", "yes", "no", "menu", "absorb", "killtop", "banlist");

    private static final String PERM = "yellowability.admin";
    private static boolean isAdmin(CommandSender s) { return s.hasPermission(PERM); }

    /** 도움말 목록: {명령어, 설명, 관리자전용} */
    /** 1.6.1: 메뉴의 명령어 도움말 화면용 */
    static String[][] help() { return HELP; }

    private static final String[][] HELP = {
            {"/ya help · /ya 도움말 · /ya 내능력", "지금 내 능력 설명 다시 보기 (맨 아래 [명령어 목록]을 누르면 모든 명령어)", ""},
            {"/ya absorb · /ya 흡수", "흡수 능력자: 흡수한 능력 목록 (액티브 1개 + 패시브)", ""},
            {"/ya commands [쪽] · /ya 명령어 [쪽]", "모든 명령어 보기 (한 쪽에 10개)", ""},
            {"/ya search <글자> · /ya 검색 <글자>", "이름(또는 영어 id)에 그 글자가 들어간 능력 찾기 (띄어쓰기·대소문자 상관없음, 줄을 누르면 자세히)", ""},
            {"/ya menu · /ya 메뉴", "모든 명령어를 누를 수 있는 화면 열기", ""},
            {"/ya yes · /ya 예", "추첨된 능력 확정", ""},
            {"/ya no · /ya 아니오", "재추첨 (지금 {reroll}회까지, 관리자가 /ya reroll 로 0~10회 정함 · 기회를 다 쓰면 마지막 결과로 바로 확정)", ""},
            {"/ya ob [닉] · /ya 불참 [닉]", "다음 게임 추첨에서 빠지기/다시 참가 (닉을 쓰면 다른 사람 빼기/넣기)", "a"},
            {"/ya info [등급] [쪽|능력] · /ya 정보 [등급] [쪽|능력]", "전체 능력 목록 (한 쪽에 10개, 등급을 쓰면 그 등급만, 능력 이름을 쓰면 하나 자세히 · 등급 뒤에 써도 됨)", ""},
            {"/ya status · /ya 상태", "지금 게임 단계·생존자", ""},
            {"/ya watch [닉]|next · /ya 관전이동 [닉]|next", "관전자: 살아 있는 사람 목록 (누르면 그 사람 조금 뒤로, next 는 차례로, Shift 두 번으로도)", ""},
            {"/ya stats [닉] · /ya 기록 [닉]", "플레이어 기록 (참가·우승·킬·어시스트·많이 쓴 능력)", ""},
            {"/ya top · /ya 순위", "우승 순위 TOP 10", ""},
            {"/ya stats ability [쪽] [정렬] · /ya 기록 능력 [쪽] [정렬]", "능력별 판 수·우승·우승률·평균 킬·평균 순위·평균 상위 % (10개씩, 정렬: rate 우승률·games 판수·kills 평균킬·rank 평균순위·top 상위, 기본 우승률. 우승·킬은 1.3.1부터, 평균 순위는 1.6.4부터, 상위 % 는 1.6.6부터 쌓임)", ""},
            {"/ya stats file [on|off] · max <10~5000> · /ya 기록 파일 [켜기|끄기] · 최대 <개수>", "판마다 경기 파일(경기기록 폴더) 남기기 켜기·끄기, 몇 개까지 둘지 (빼면 지금 상태와 파일 수)", "a"},
            {"/ya killtop · /ya 킬순위", "킬 순위 TOP 10 (같으면 어시스트 많은 순) + 내 순위", ""},
            {"/ya stats reset <닉>|all · /ya 기록 초기화 <닉>|전체", "그 사람(all = 모두: 우승·킬 순위·내 기록·경기 기록) 기록 초기화. 끝에 confirm(확인)을 붙여야 실행, 먼저 backups 폴더에 백업", "a"},
            {"/ya start [solo|team] · /ya 시작 [개인전|팀전]", "게임 시작 (팀전은 3명부터)", "a"},
            {"/ya revive <닉> · /ya 부활 <닉>", "게임 중 탈락한 사람을 같은 능력으로 부활 (자기장 안 안전한 곳으로, 무적 없음)", "a"},
            {"/ya join <닉> · /ya 참가 <닉>", "게임 중 참가하지 않은 사람을 넣음 (무작위 능력 자동 확정, 팀전이면 가장 적은 팀, 3초 무적)", "a"},
            {"/ya preset save|load|delete <이름> · list · /ya 규칙 저장|불러오기|삭제 <이름> · 목록", "게임 규칙 묶음 저장·불러오기 (경기장·위치·금지 목록·기록은 빼고, 게임 중 불러오기 안 됨, 삭제는 confirm 확인)", "a"},
            {"/ya skip · /ya 스킵", "추첨 중이면 모두 능력 확정, 무적 시간이면 무적을 끝내고 전투 시작 (옛 /ya safe skip 도 됨)", "a"},
            {"/ya elimination [on|off] · /ya 탈락 [켜기|끄기]", "탈락 시스템. 끄면 죽어도 부활하고 승패 없이 /ya stop 으로 끝냄", "a"},
            {"/ya team set <닉> <팀> · /ya 팀 설정 <닉> <팀>", "팀전에서 그 사람의 팀 정하기 (RED·BLUE… 또는 새 이름, 지정 안 한 사람은 무작위)", "a"},
            {"/ya team clear [닉]|list · /ya 팀 초기화 [닉]|목록", "팀 지정 지우기 (닉 = 한 사람, 나간 사람도 됨. 모두는 confirm 확인) · 목록", "a"},
            {"/ya team size <수> · /ya 팀 인원 <수>", "팀당 최대 인원 (기본 2)", "a"},
            {"/ya team count [수|auto] · /ya 팀 개수 [수|자동]", "팀 개수 (기본 자동: 인원 ÷ 팀당 최대 인원, 혼자인 팀이 없게)", "a"},
            {"/ya team default [on|off] · /ya 팀 기본 [켜기|끄기]", "/ya start 만 써도 팀전으로 시작 (기본 꺼짐)", "a"},
            {"/ya stop · /ya 종료", "게임 강제 종료 + 맵·플레이어 복원", "a"},
            {"/ya alist · /ya 능력자목록", "플레이어별 능력 보기", "a"},
            {"/ya alist hide [on|off] · /ya 능력자목록 숨김 [켜기|끄기]", "능력자 목록에서 탈락한 사람 숨기기", "a"},

            {"/ya ban <능력> · /ya 금지 <능력>", "능력 금지: 추첨·재추첨에 안 나옴 (지금 판에 이미 받은 사람은 그대로, /ya give 로는 줄 수 있음)", "a"},
            {"/ya unban <능력>|all · /ya 허용 <능력>|전체", "금지 풀기 (all = 모두 허용, confirm 확인)", "a"},
            {"/ya ban|unban grade <등급> · /ya 금지|허용 등급 <등급>", "그 등급(GOD·L·SS·S·A·B·C·F) 능력을 한 번에 금지·허용", "a"},
            {"/ya banlist · /ya 금지목록", "금지한 능력 목록", "a"},
            {"/ya reroll [0~10] · /ya 재추첨횟수 [0~10]", "한 사람이 재추첨할 수 있는 횟수 (기본 1, 0 = 재추첨 없음)", "a"},
            {"/ya duplicate [on|off] · /ya 중복허용 [켜기|끄기]", "여러 사람이 같은 능력을 받을 수 있게 (기본 꺼짐, 능력보다 인원이 많으면 자동으로 겹침)", "a"},
            {"/ya confirmtime [초] · /ya 확정시간 [초]", "능력 확정 대기 시간 30~600초 (기본 180, 안내는 이 시간 ÷ 6초마다, 다음 추첨부터)", "a"},
            {"/ya arena · /ya 경기장", "경기장·최종 구역 설정 보기", "a"},
            {"/ya arena auto · /ya 경기장 자동", "직접 설정을 지우고 건축물 구역 자동 탐색 (confirm 확인)", "a"},
            {"/ya arena center · /ya 경기장 중심", "서 있는 곳을 경기장 중심으로", "a"},
            {"/ya arena size <한 변> · /ya 경기장 크기 <한 변>", "경기장 크기 직접 지정", "a"},
            {"/ya arena pos<번호> · /ya 경기장 모서리<번호>", "서 있는 곳을 꼭짓점으로: 2개면 사각형, 4개 이상이면 가로·세로 변만 있는 다각형", "a"},
            {"/ya arena save|load|delete <이름> · list · /ya 경기장 저장|불러오기|삭제 <이름> · 목록", "경기장 꼭짓점을 이름으로 저장·불러오기 (목록의 이름을 누르면 불러옴, 서버를 껐다 켜도 남음, 덮어쓰기·지우기는 [확인]·끝에 confirm)", "a"},
            {"/ya arena pos list|remove <번호>|clear · /ya 경기장 모서리 목록|삭제 <번호>|초기화", "경기장 꼭짓점 보기·지우기 (모두는 confirm 확인)", "a"},
            {"/ya arena reset · /ya 경기장 초기화", "직접 설정 지우고 자동 탐색으로 (confirm 확인)", "a"},
            {"/ya final [set] · /ya 최종장소 [설정]", "서 있는 곳을 최종 구역으로 (한 변은 /ya final size, 기본 40)", "a"},
            {"/ya final reset · /ya 최종장소 초기화", "정한 최종 장소 지우기 (그러면 경기장 중심, 없으면 스폰이 기준, confirm 확인)", "a"},
            {"/ya final size [한 변] · /ya 최종장소 크기 [한 변]", "최종 구역 한 변 길이 (기본 40, 10~500)", "a"},
            {"/ya final count [수] · /ya 최종장소 인원 [수]", "최종 장소로 모이는 생존자 수 (0: 모으지 않음)", "a"},
            {"/ya border · /ya 자기장", "자기장 레벨 설정 보기", "a"},
            {"/ya border on|off · /ya 자기장 켜기|끄기", "자기장 쓰기 (끄면 경기장 벽·축소·최종 장소 모으기 없음, 다음 게임부터)", "a"},
            {"/ya border level on|off · /ya 자기장 레벨 켜기|끄기", "자기장 레벨 쓰기 (끄면 config 의 축소단계 그대로)", "a"},
            {"/ya border level [1~10] · /ya 자기장 레벨 [1~10]", "자기장이 줄어드는 횟수 (기본 3). 마지막에는 최종 구역 크기까지", "a"},
            {"/ya border wait [초] · /ya 자기장 대기 [초]", "단계마다 줄어들기 전 대기 시간 (10~3600초, 기본 240). 게임 중이면 다음 단계부터", "a"},
            {"/ya border time [초] · /ya 자기장 축소시간 [초]", "단계마다 줄어드는 시간 (10~3600초, 기본 60). 게임 중이면 다음 단계부터", "a"},
            {"/ya border damage [피해] · /ya 자기장 밖피해 [피해]", "자기장 밖에 있을 때 피해 간격마다 받는 피해 (0~20, 기본 2)", "a"},
            {"/ya border damagetime [초] · /ya 자기장 피해간격 [초]", "자기장 밖 피해 간격 (0.5~10초, 0.5초 단위, 기본 1.5초)", "a"},
            {"/ya border bar [on|off] · /ya 자기장 보스바 [켜기|끄기]", "자기장 단계·남은 초를 화면 위 보스바로 보여 주기 (기본 켜짐, 채팅 알림은 그대로)", "a"},
            {"/ya border skiptp [on|off] · /ya 자기장 이동생략 [켜기|끄기]", "최종 인원이 되기 전에 최종 구역 크기까지 다 줄었으면 최종 장소로 옮기지 않기", "a"},
            {"/ya give <닉> <능력> · /ya 부여 <닉> <능력>", "능력 직접 주기 (시험용)", "a"},
            {"/ya try <능력> · /ya 써보기 <능력>", "게임 밖에서 혼자 능력 써 보기: 능력과 철괴·금괴·철 검·능력 아이템을 받고 쿨타임은 바로 풀림 (게임 중에는 안 됨)", "a"},
            {"/ya try off · /ya 써보기 끄기", "써 보기 끝: 원래 능력·인벤토리·게임 모드로 (나가거나 게임을 시작해도 되돌림)", "a"},
            {"/ya npc spawn <이름> [스킨 닉네임] · /ya 엔피시 소환 <이름> [스킨 닉네임]", "능력 시험용 NPC 소환 (움직이지 않음, 스킨을 안 적거나 못 찾으면 스티브)", "a"},
            {"/ya npc armor <이름|all> <재질|none> · /ya 엔피시 갑옷 <이름|전체> <재질|없음>", "NPC 갑옷 (가죽·사슬·철·금·다이아·네더라이트)", "a"},
            {"/ya npc remove <이름|all> · /ya 엔피시 제거 <이름|전체>", "NPC 제거 (게임을 시작해도 모두 사라짐)", "a"},
            {"/ya npc list · /ya 엔피시 목록", "NPC 목록 (이름·스킨·위치·체력·갑옷)", "a"},
            {"/ya mob [on|off] · /ya 몹 [켜기|끄기]", "저절로 나오는 몹 막기 (게임 전에도 적용)", "a"},
            {"/ya hunger [on|off] · /ya 배고픔 [켜기|끄기]", "배고픔 고정 (게임 전에도 적용)", "a"},
            {"/ya regen [on|off] · /ya 자연회복 [켜기|끄기]", "자연 회복 켜고 끄기 (켜면 마크 기본 자연 회복 대신, 게임 전에도 적용)", "a"},
            {"/ya regen amount <1~20> · /ya 자연회복 회복량 <1~20>", "자연 회복 한 번에 차는 체력 (1 = 하트 반 칸)", "a"},
            {"/ya regen time <0.5~60> · /ya 자연회복 간격 <0.5~60>", "자연 회복 간격 (초, 0.5초 단위, 기본 2.5)", "a"},
            {"/ya version · /ya 버전", "Minecraft 1.8 방식 항목과 지금 상태 보기", "a"},
            {"/ya version <항목> [on|off] · /ya 버전 <항목> [켜기|끄기]", "Minecraft 1.8 방식 켜고 끄기: delay(딜레이 없음)·sweep(휩쓸기 없음)·snowball(눈덩이 넉백)·weapon(무기·날카로움)·armor(갑옷·보호)·all(전체)", "a"},
            {"/ya shield [on|off] · /ya 방패 [켜기|끄기]", "검을 들고 우클릭하는 동안 방패로 막기", "a"},
            {"/ya kit [on|off] · /ya 무장 [켜기|끄기]", "시작할 때 기본 무장 주기", "a"},
            {"/ya level [on|off] · /ya 레벨 [켜기|끄기]", "시작할 때 레벨과 마법 부여 재료 주기", "a"},
            {"/ya safe [초|on|off] · /ya 무적 [초|켜기|끄기]", "시작 뒤 무적 시간 (10초 이상, 0 = 끄기, 기본 켜짐)", "a"},
            {"/ya coords [초|on|off] · /ya 좌표 [초|켜기|끄기]", "전투 중 생존자 좌표 알림 간격 (10초 이상, 0 = 끄기, 기본 60초)", "a"},
            {"/ya durability [on|off] · /ya 내구도 [켜기|끄기]", "모든 아이템(무기·갑옷·도구·활·방패 등) 내구도가 닳지 않음 (게임과 상관없이 늘, 기본 켜짐)", "a"},
            {"/ya killlog [on|off] · /ya 킬로그 [켜기|끄기]", "처치하면 '…님과의 전투에서 승리' 문구 (끄면 승리 줄 없이 능력·탈락 줄만)", "a"},
            {"/ya keepinv [on|off] · /ya 인벤세이브 [켜기|끄기]", "죽어도 아이템·경험치 유지 (기본 꺼짐, 모든 월드)", "a"},
            {"/ya quitsafe [on|off] · /ya 나가기보호 [켜기|끄기]", "게임 중 나가도 탈락 안 하고 다시 들어오면 이어서 (기본 꺼짐, 무적 시간 중엔 늘 이어서)", "a"},
            {"/ya quitsafe time [초] · /ya 나가기보호 시간 [초]", "나가기 보호가 꺼져 있을 때 전투 중 나간 사람이 이 안에 돌아오면 이어서 (0~600, 기본 60, 0 = 바로 탈락, 10초 안에 맞고 나가면 바로 탈락)", "a"},
            {"/ya scoreboard [on|off] · /ya 스코어보드 [켜기|끄기]", "게임 중 오른쪽 스코어보드 (능력·쿨타임·지속시간·킬·어시스트)", "a"},
            {"/ya scoreboard address [글]|clear · /ya 스코어보드 주소 [글]|지우기", "스코어보드 맨 아래 서버 주소 줄 (clear = 줄 없음)", "a"},
            {"/ya endtp [on|off] · /ya 종료이동 [켜기|끄기]", "게임이 끝나면 모두 스폰으로 이동", "a"},
            {"/ya time [day|night|off] · /ya 시간 [낮|밤|끄기]", "낮·밤 고정 (게임과 상관없이)", "a"},
            {"/ya weather [clear|rain|off] · /ya 날씨 [맑음|비|끄기]", "날씨 고정 (게임과 상관없이)", "a"},
            {"/ya setspawn · /ya 스폰설정", "지금 서 있는 자리 그대로(방향 빼고)를 월드 스폰으로", "a"},
            {"/ya tpall · /ya 티피올", "접속한 모두를 내 위치로 (게임 중이면 [확인]·confirm)", "a"},
            {"/ya startpos [random|spawn|points] · /ya 시작위치 [무작위|스폰|지정]", "게임 시작 위치 방식", "a"},
            {"/ya startpos add [이름]|list|remove <이름>|clear · /ya 시작위치 추가 [이름]|목록|삭제 <이름>|초기화", "지정 방식에 쓸 시작 위치 관리 (이름을 안 쓰면 비어 있는 번호가 이름)", "a"},
            {"/ya reload · /ya 리로드", "config.yml 다시 읽기", "a"},
    };

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 0) { help(s, 1); return true; }
        String sub = norm(args[0]);
        GameManager g = plugin.game();
        if (NOARG.contains(sub) && args.length > 1) { // 1.6.2: 뒤에 글자가 더 붙으면 실행하지 않고 쓰는 법만
            String k = ko(sub);
            Msg.send(s, "§c쓰는 법: /ya " + sub + (k != null ? " · /능력 " + k : "") + " §7(뒤에 아무것도 붙이지 않아요)");
            return true;
        }
        switch (sub) {
            case "help" -> {
                if (!(s instanceof Player p)) { // 콘솔: 명령어 목록
                    if (args.length >= 2 && !args[1].matches("\\d{1,3}")) { Msg.send(s, "§c/ya help [쪽]"); break; }
                    help(s, page(args, 1)); break; }
                if (args.length >= 2) { Msg.send(s, "§c/ya help §7(내 능력 보기, 뒤에 아무것도 안 써요) · 모든 명령어는 /ya commands [쪽]"); commandsButton(s); break; }
                showMine(p, "§7지금 가진 능력이 없어요.");
                commandsButton(s); // 1.6.1: 누르면 /ya commands
            }
            case "commands", "ability" -> { // 1.6.1: 이름은 commands·명령어, 옛 ability·능력 도 됨
                if (args.length < 2 || (args.length == 2 && args[1].matches("\\d{1,3}"))) help(s, page(args, 1));
                else Msg.send(s, "§c/ya commands [쪽] §7(능력 정보는 /ya info <능력>, 능력 찾기는 /ya search <글자>)");
            }
            case "search" -> search(s, args); // 1.6.1
            case "menu" -> { Player p = player(s); if (p != null) plugin.menu().openMain(p); }
            case "yes" -> { if (player(s) != null) g.yes((Player) s); }
            case "skip" -> { if (admin(s)) { if (g.state() == GameManager.State.PREP) g.skipSafe(s); else g.skipAll(s); } } // 1.3.1: 추첨 중 = 모두 확정, 무적 중 = 무적 끝
            case "no" -> { if (player(s) != null) g.no((Player) s); }
            case "ob" -> ob(s, args);
            case "absorb" -> { Player p = player(s); if (p == null) return true;
                if (!(plugin.abilities().of(p) instanceof kr.yellowbear.yellowability.ability.Absorber ab)) { Msg.send(s, "§7흡수 능력자만 쓸 수 있어요."); return true; }
                var act = ab.absorbedActive(p); var pas = ab.absorbedPassives(p);
                Msg.send(s, "§d----- 흡수한 능력 -----");
                Msg.send(s, "§f액티브: " + (act == null ? "§7없음" : "§b" + act.name() + " §7(" + act.usage() + ", 쿨타임 " + act.cooldownText() + ")"));
                Msg.send(s, "§f패시브: " + (pas.isEmpty() ? "§7없음" : "§a" + String.join("§7, §a", pas.stream().map(x -> x.name()).toList())));
            }
            case "alist" -> {
                if (!admin(s)) break;
                if (args.length >= 2 && norm(args[1]).equals("hide")) { // 1.6.2: 옛 /ya alisthide 를 합침
                    onOff(s, Arrays.copyOfRange(args, 1, args.length), "탈락자 숨김", "탈락자숨김", plugin.getConfig().getBoolean("탈락자숨김", true), "능력자 목록에서 탈락한 사람을 빼요.", "능력자 목록에 탈락한 사람도 (탈락)으로 보여요.", false); break; }
                if (args.length >= 2) { Msg.send(s, "§c/ya alist §7(플레이어별 능력) §c· /ya alist hide [on|off] §7(탈락자 숨김)"); break; }
                List<String> lines = g.abilityOwners();
                if (lines.isEmpty()) { Msg.send(s, "§7능력을 가진 플레이어가 없어요."); break; }
                Msg.send(s, "§6플레이어별 능력 §7(" + lines.size() + "명)");
                lines.forEach(s::sendMessage);
                boolean hide = plugin.getConfig().getBoolean("탈락자숨김", true);
                button(s, "§7탈락자 숨김: " + (hide ? "§a켜짐" : "§c꺼짐") + " §e[바꾸기]", "/ya alist hide " + (hide ? "off" : "on"), "§7누르면 " + (hide ? "탈락한 사람도 보여요." : "탈락한 사람을 빼요."));
            }
            case "info" -> {
                kr.yellowbear.yellowability.ability.Grade only = null; int at = 1; // 1.6.0: /ya info <등급> [쪽]
                if (args.length >= 2) for (kr.yellowbear.yellowability.ability.Grade gr : kr.yellowbear.yellowability.ability.Grade.values()) if (gr.name().equalsIgnoreCase(args[1])) { only = gr; at = 2; }
                if (only == null && args.length >= 2 && !args[1].matches("\\d{1,3}")) { showInfo(s, rest(args, 1)); break; }
                if (only != null && args.length >= 3 && !args[2].matches("\\d{1,3}")) { showInfo(s, rest(args, 2)); break; } // 1.6.1: /ya info <등급> <능력>
                if (args.length > at + 1) { Msg.send(s, "§c/ya info [등급] [쪽|능력]"); break; }
                List<Ability> list = new ArrayList<>(plugin.abilities().byGrade());
                if (only != null) { kr.yellowbear.yellowability.ability.Grade og = only; list.removeIf(x -> x.grade != og); }
                boolean all = !(s instanceof Player); // 콘솔은 한 번에, 플레이어는 채팅이 넘치지 않게 10개씩
                int pages = all ? 1 : Math.max(1, (list.size() + 9) / 10), page = Math.max(1, Math.min(pages, page(args, at)));
                Msg.send(s, "§6=== 능력 목록" + (only == null ? "" : " " + only.name() + " 등급") + " (" + list.size() + "개)" + (all ? "" : " " + page + "/" + pages + "쪽") + " ===");
                for (Ability a : all ? list : list.subList((page - 1) * 10, Math.min(list.size(), page * 10)))
                    s.sendMessage(a.rankText() + " §b" + a.name() + " " + a.tag() + " §c쿨타임: §f" + a.cooldownText() + " §7/ §c지속시간: §f" + a.durationText() + " §7/ §f사용: " + a.usage() + " §7(" + a.id + ")"
                            + (plugin.abilities().isOff(a) ? " §c[금지]" : ""));
                if (page < pages) s.sendMessage("§7다음 쪽: /ya info " + (only == null ? "" : only.name() + " ") + (page + 1));
            }
            case "status" -> g.info(s);
            case "watch" -> {
                if (!(s instanceof Player p)) { Msg.send(s, "§c플레이어만 쓸 수 있어요."); break; }
                if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) { Msg.send(s, "§c관전자 모드일 때만 쓸 수 있어요."); break; }
                if (g.isAlive(p)) { Msg.send(s, "§c살아 있는 동안에는 관전 이동을 쓸 수 없어요."); break; } // 1.6.3: 유령으로 통과 중일 때 적에게 순간이동하던 허점
                if (!g.running() || g.alivePlayers().isEmpty()) { Msg.send(s, "§c지금은 게임 중인 사람이 없어요."); break; }
                if (args.length >= 2) plugin.menu().watchTo(p, args[1]); else plugin.menu().openWatch(p, 0);
            }
            case "stats" -> {
                if (args.length >= 2 && norm(args[1]).equals("reset")) { // 1.3.1: all = 모든 기록, 확인은 confirm
                    if (!admin(s)) return true;
                    if (args.length > 4 || (args.length == 4 && !norm(args[3]).equals("confirm"))) { Msg.send(s, "§c/ya stats reset <닉>|all [confirm]"); return true; }
                    String who = args.length >= 3 ? args[2] : null;
                    if (who != null && norm(who).equals("all")) who = "*";
                    resetRecord(s, who, args.length == 4); return true; }
                if (args.length >= 2 && norm(args[1]).equals("file")) { if (!admin(s)) return true; matchFile(s, args); return true; } // 1.6.4
                if (args.length >= 2 && norm(args[1]).equals("ability")) { abilityStats(s, args, 2); return true; } // 1.3.1
                if (args.length > 2) { Msg.send(s, "§c/ya stats [닉] · /ya stats ability [쪽]"); return true; }
                String n = args.length >= 2 ? args[1] : s.getName();
                plugin.records().show(s, n);
            }
            case "astats" -> abilityStats(s, args, 1); // 옛 /ya 능력통계 = /ya stats ability (숨김)
            case "top" -> {
                if (args.length >= 2 && norm(args[1]).equals("reset")) { // 옛 /ya top reset = /ya stats reset all (숨김)
                    if (!admin(s)) return true;
                    if (args.length > 3 || (args.length == 3 && !norm(args[2]).equals("confirm"))) { Msg.send(s, "§c/ya stats reset all [confirm]"); return true; }
                    resetRecord(s, "*", args.length == 3); return true; }
                if (args.length >= 2) { Msg.send(s, "§c/ya top §7(우승 순위 TOP 10, 뒤에 아무것도 안 써요)"); return true; }
                plugin.records().top(s);
            }
            case "killtop" -> plugin.records().killTop(s);
            case "ban", "unban" -> { // 1.2.1 능력 금지·허용
                if (!admin(s)) return true; // 1.6.1: 관리자만 (전에는 누구나 쓸 수 있었음)
                boolean ban = sub.equals("ban");
                AbilityManager am = plugin.abilities();
                if (args.length < 2) { Msg.send(s, "§c/ya " + sub + " <능력>" + (ban ? "" : " §7(모두 허용: /ya unban all)")); return true; }
                String key = rest(args, 1);
                if (!ban && (norm(args[1]).equals("all"))) { // 1.3.1: 확인 받기
                    if (args.length < 3 || !norm(args[2]).equals("confirm")) { ask(s, "§e금지한 능력 " + am.banned().size() + "개를 모두 허용할까요?", "/ya unban all confirm"); return true; }
                    int n = am.unbanAll(); Msg.send(s, "§a금지한 능력 " + n + "개를 모두 허용했어요. §7(다음 추첨부터)"); return true; }
                if (norm(args[1]).equals("grade")) { gradeBan(s, ban, args.length >= 3 ? args[2] : ""); return true; } // 1.3.1: 등급 전체 금지·허용
                Ability a = am.find(key);
                if (a == null) { Msg.send(s, "§c그런 능력이 없어요: " + key + " §7(/ya info 로 목록)"); return true; }
                if (ban && am.enabled().size() <= 1 && !am.isOff(a)) { Msg.send(s, "§c능력을 모두 금지할 수는 없어요. 하나는 남겨 주세요."); return true; }
                if (!am.setBanned(a, ban)) { Msg.send(s, "§7" + a.name() + "§7 은(는) 이미 " + (ban ? "금지" : "허용") + "되어 있어요."); return true; }
                int left = am.enabled().size();
                Msg.send(s, (ban ? "§c" : "§a") + a.name() + " §f(" + a.rankText() + "§f) " + (ban ? "§c금지" : "§a허용") + "§f했어요. §7추첨에 쓰는 능력 " + left + "개, 다음 추첨부터 (지금 판에 이미 받은 사람은 그대로)");
                if (ban && left < Math.max(1, Bukkit.getOnlinePlayers().size())) Msg.send(s, "§e남은 능력(" + left + "개)이 접속 인원보다 적어서, 추첨 때 같은 능력이 겹쳐 나올 수 있어요.");
            }
            case "drawtest" -> { // 1.2.1 콘솔 전용 시험: 추첨 n 번 결과 (도움말에는 없음)
                if (s instanceof Player) { Msg.send(s, "§c콘솔 전용이에요."); return true; }
                int n = args.length >= 2 ? Math.max(1, Math.min(100000, parseInt(args[1]))) : 1000;
                var m = g.drawTest(n); var ban = plugin.abilities().banned();
                int hit = 0; for (Ability a : ban) hit += m.getOrDefault(a, 0);
                s.sendMessage("drawtest " + n + "번: 나온 능력 " + m.size() + "종류, 금지 " + ban.size() + "개가 나온 횟수 " + hit);
                for (Ability a : ban) s.sendMessage("  금지 " + a.id + ": " + m.getOrDefault(a, 0));
            }
            case "banlist" -> {
                if (!admin(s)) return true; // 1.6.1: 관리자만
                List<Ability> l = plugin.abilities().banned();
                if (l.isEmpty()) { Msg.send(s, "§7금지한 능력이 없어요."); return true; }
                Msg.send(s, "§6=== 금지한 능력 (" + l.size() + "개) ===");
                for (Ability a : l) s.sendMessage("§c✕ §f" + a.rankText() + " §b" + a.name() + " §7(" + a.id + ")");
                s.sendMessage("§7풀기: /ya unban <능력> · 모두: /ya unban all");
            }
            default -> {
                if (!ADMIN.contains(sub)) { Msg.send(s, "§c모르는 명령어예요. §7모든 명령어: /ya commands"); commandsButton(s); }
                else if (admin(s)) adminCmd(s, sub, args);
            }
        }
        return true;
    }

    // ---------- 1.4.0 시험용 NPC ----------

    static final Map<String, String> NPC_ARMOR = new LinkedHashMap<>();
    static {
        NPC_ARMOR.put("none", "없음"); NPC_ARMOR.put("leather", "가죽"); NPC_ARMOR.put("chainmail", "사슬"); NPC_ARMOR.put("iron", "철");
        NPC_ARMOR.put("golden", "금"); NPC_ARMOR.put("diamond", "다이아"); NPC_ARMOR.put("netherite", "네더라이트");
    }
    private static String npcSub(String a) {
        return switch (a.toLowerCase(Locale.ROOT)) {
            case "spawn", "소환", "summon" -> "spawn";
            case "armor", "갑옷" -> "armor";
            case "remove", "제거", "삭제", "delete" -> "remove";
            case "list", "목록", "보기" -> "list";
            default -> "";
        };
    }
    private static String npcArmor(String a) {
        String l = a.toLowerCase(Locale.ROOT);
        if (l.equals("chain") || l.equals("gold")) l = l.equals("chain") ? "chainmail" : "golden";
        if (NPC_ARMOR.containsKey(l)) return l;
        for (Map.Entry<String, String> e : NPC_ARMOR.entrySet()) if (e.getValue().equals(a)) return e.getKey();
        return null;
    }

    private void npc(CommandSender s, String[] args) {
        var nm = plugin.npc();
        if (nm == null || !nm.ready()) { Msg.send(s, "§c시험용 NPC 를 이 서버에서 쓸 수 없어요. §7(" + (nm == null ? "꺼짐" : nm.why()) + ")"); return; }
        String sub = args.length >= 2 ? npcSub(args[1]) : "list";
        switch (sub) {
            case "spawn" -> {
                if (!(s instanceof Player p)) { Msg.send(s, "§c게임 안에서 써 주세요 (내 자리에 소환해요)."); return; }
                if (args.length < 3) { Msg.send(s, "§c/ya npc spawn <이름> [스킨 닉네임]"); return; }
                String name = args[2], skin = args.length >= 4 ? args[3] : null;
                String bad = nm.checkName(name);
                if (bad != null) { Msg.send(s, "§c" + bad); return; }
                Msg.send(s, "§7NPC §f" + name + "§7 소환 중" + (skin == null ? " (스킨: 스티브)" : " (스킨 " + skin + " 찾는 중)") + "...");
                nm.spawn(name, skin, p.getLocation(), n -> {
                    if (n == null) { Msg.send(s, "§c소환하지 못했어요 (같은 이름이 생겼어요)."); return; }
                    Msg.send(s, "§aNPC §f" + n.name() + "§a 소환! §7스킨: " + (n.skinFound() ? n.skinName() : "스티브" + (skin != null ? " (" + skin + " 스킨을 못 찾음)" : "")));
                });
            }
            case "armor" -> {
                if (args.length < 4) { Msg.send(s, "§c/ya npc armor <이름|all> <" + String.join("|", NPC_ARMOR.keySet()) + ">"); return; }
                String mat = npcArmor(args[3]);
                if (mat == null) { Msg.send(s, "§c모르는 재질이에요: §f" + args[3] + " §7(" + String.join(", ", NPC_ARMOR.keySet()) + " / " + String.join(", ", NPC_ARMOR.values()) + ")"); return; }
                List<kr.yellowbear.yellowability.npc.NpcManager.Npc> l = npcTargets(s, args[2]);
                int k = 0;
                for (var n : l) if (nm.armor(n, mat)) k++;
                if (k > 0) Msg.send(s, "§aNPC " + k + "개에 §f" + NPC_ARMOR.get(mat) + (mat.equals("none") ? "§a (갑옷 벗김)" : " 갑옷§a 을 입혔어요."));
            }
            case "remove" -> {
                if (args.length < 3) { Msg.send(s, "§c/ya npc remove <이름|all>"); return; }
                if (norm(args[2]).equals("all")) { int k = nm.removeAll(); Msg.send(s, "§aNPC " + k + "개를 지웠어요."); return; }
                var l = npcTargets(s, args[2]);
                for (var n : l) nm.remove(n);
                if (!l.isEmpty()) Msg.send(s, "§aNPC §f" + l.get(0).name() + "§a 를 지웠어요.");
            }
            case "list" -> {
                var l = nm.list();
                if (l.isEmpty()) { Msg.send(s, "§7NPC 가 없어요. §f/ya npc spawn <이름> [스킨 닉네임]"); return; }
                Msg.send(s, "§6=== 시험용 NPC (" + l.size() + "개) ===");
                for (var n : l) {
                    var v = nm.body(n);
                    String at = v == null ? "§7(없음)" : "X " + v.getLocation().getBlockX() + " Y " + v.getLocation().getBlockY() + " Z " + v.getLocation().getBlockZ();
                    String hp = v == null ? "-" : String.format(Locale.ROOT, "%.1f", v.getHealth());
                    String ar = v == null || v.getEquipment() == null || v.getEquipment().getChestplate() == null || v.getEquipment().getChestplate().getType().isAir() ? "없음" : v.getEquipment().getChestplate().getType().name().replace("_CHESTPLATE", "").toLowerCase(Locale.ROOT);
                    s.sendMessage("§f" + n.name() + " §7스킨 " + (n.skinFound() ? n.skinName() : "스티브") + " §7| " + at + " §7| 체력 §c" + hp + " §7| 갑옷 " + (NPC_ARMOR.getOrDefault(ar, ar)));
                }
            }
            default -> Msg.send(s, "§c/ya npc <spawn|armor|remove|list> §7(한글: 소환·갑옷·제거·목록)");
        }
    }

    private List<kr.yellowbear.yellowability.npc.NpcManager.Npc> npcTargets(CommandSender s, String key) {
        var nm = plugin.npc();
        if (norm(key).equals("all")) return nm.list();
        var n = nm.get(key);
        if (n == null) { Msg.send(s, "§c그 이름의 NPC 가 없어요: §f" + key + " §7(/ya npc list)"); return List.of(); }
        return List.of(n);
    }

    private void adminCmd(CommandSender s, String sub, String[] args) {
        GameManager g = plugin.game();
        switch (sub) {
            case "start" -> {
                Boolean team = null;
                if (args.length >= 2) { // 1.6.1: solo·team 이 아니면 시작하지 않고 사용법
                    String m = norm(args[1]);
                    if (args.length > 2 || (!m.equals("team") && !m.equals("solo"))) { Msg.send(s, "§c/ya start [solo|team] §7(한글: 개인전|팀전)"); return; }
                    team = m.equals("team");
                }
                g.start(s, team);
            }
            case "stop" -> g.stop(s);
            case "teamsize" -> {
                if (args.length < 2) { Msg.send(s, "§f팀당 최대 인원: §e" + plugin.getConfig().getInt("팀전.팀당최대인원", 2)); return; }
                int n = parseInt(args[1]);
                if (n < 1) { Msg.send(s, "§c1 이상 숫자를 넣어 주세요."); return; }
                plugin.getConfig().set("팀전.팀당최대인원", n); plugin.saveConfig();
                Msg.send(s, "§a팀당 최대 인원을 " + n + "명으로 바꿨어요. (다음 게임부터)");
            }
            case "confirmtime" -> { // 1.2.1 능력 확정 대기 시간
                int now = GameManager.confirmWait(plugin);
                if (args.length < 2) { Msg.send(s, "§f능력 확정 대기 시간: §e" + now + "초 §7(안내 " + GameManager.remindEvery(now) + "초마다, 범위 " + GameManager.CONFIRM_MIN + "~" + GameManager.CONFIRM_MAX + ")"); return; }
                int n = parseInt(args[1]);
                if (n < GameManager.CONFIRM_MIN || n > GameManager.CONFIRM_MAX) { Msg.send(s, "§c" + GameManager.CONFIRM_MIN + " ~ " + GameManager.CONFIRM_MAX + " 사이 초를 넣어 주세요."); return; }
                plugin.getConfig().set("추첨.확정대기시간", n); plugin.saveConfig();
                Msg.send(s, "§a능력 확정 대기 시간을 " + n + "초로 바꿨어요. §7(안내 " + GameManager.remindEvery(n) + "초마다, 다음 추첨부터)");
            }
            case "teamcount" -> {
                int per = plugin.getConfig().getInt("팀전.팀당최대인원", 2), now = plugin.getConfig().getInt("팀전.팀개수", 0), on = Bukkit.getOnlinePlayers().size();
                if (args.length < 2) { Msg.send(s, "§f팀 개수: §e" + (now <= 0 ? "자동" : now + "개") + " §7(지금 " + on + "명이면 " + GameManager.teamCount(on, per, now) + "팀, 팀당 최대 " + per + "명)"); return; }
                String v = args[1].toLowerCase(Locale.ROOT);
                int n = v.equals("auto") || v.equals("자동") ? 0 : parseInt(args[1]);
                if (n != 0 && (n < 2 || n > GameManager.maxTeams())) { Msg.send(s, "§c2 ~ " + GameManager.maxTeams() + " 또는 auto(자동)를 넣어 주세요."); return; }
                plugin.getConfig().set("팀전.팀개수", n); plugin.saveConfig();
                Msg.send(s, n == 0 ? "§a팀 개수를 자동으로 했어요. §7(인원 ÷ 팀당 최대 인원, 혼자인 팀이 없게 고르게)" : "§a팀 개수를 " + n + "개로 정했어요. §7(고르게 나눠요, 다음 게임부터)");
            }
            case "arena" -> arena(s, args);
            case "border" -> border(s, args);
            case "final" -> {
                if (args.length >= 2 && norm(args[1]).equals("reset")) {
                    if (args.length < 3 || !norm(args[2]).equals("confirm")) { ask(s, "§e정한 최종 장소를 지울까요? §7(그러면 경기장 중심, 없으면 스폰이 기준)", "/ya final reset confirm"); return; }
                    plugin.arena().resetFinal(); Msg.send(s, "§a정한 최종 장소를 지웠어요. 이제 자기장 기준: §f" + plugin.arena().baseText(s instanceof Player sp ? sp.getWorld() : Bukkit.getWorlds().get(0)));
                    return;
                }
                if (args.length >= 2 && norm(args[1]).equals("count")) { finalCount(s, args); return; }
                if (args.length >= 2 && norm(args[1]).equals("size")) { finalSize(s, args); return; }
                if (args.length >= 2 && !norm(args[1]).equals("set") && !args[1].equals("여기")) { Msg.send(s, "§c/ya final [set|reset|count|size]"); return; }
                Player p = player(s); if (p == null) return;
                plugin.arena().setFinal(p.getLocation());
                Msg.send(s, "§a여기를 최종 구역으로 정했어요. §7(한 변 " + plugin.getConfig().getInt("최종구역.크기", 40) + ")");
            }
            case "give" -> {
                if (args.length < 3) { Msg.send(s, "§c/ya give <닉> <능력>"); return; }
                Player t = Bukkit.getPlayerExact(args[1]);
                Ability a = plugin.abilities().find(rest(args, 2));
                if (a == null) { Msg.send(s, "§c없는 능력이에요: §f" + rest(args, 2) + " §7(/ya info 로 목록 보기)"); return; }
                if (t == null) { Msg.send(s, "§c플레이어를 찾지 못했어요: §f" + args[1]); return; }
                plugin.abilities().assign(t, a);
                String got = plugin.game().giveAbilityItems(t); // 게임 중이든 아니든 능력 아이템 (있으면 안 줌, 소모품은 총 64까지)
                Msg.send(s, t.getName() + "에게 §b" + a.name() + "§f 능력을 줬어요.");
                if (t != s) Msg.send(t, "§b" + a.name() + "§f 능력을 받았어요. /ya help 로 확인");
                if (!got.isEmpty()) Msg.send(t, "§e능력 아이템: §f" + got);
            }
            case "try" -> { // 1.6.4: 관리자 혼자 능력 써 보기
                Player p = player(s); if (p == null) return;
                if (args.length < 2) { Msg.send(s, "§c/ya try <능력> · /ya try off"); return; }
                if (args.length == 2 && norm(args[1]).equals("off")) {
                    if (plugin.tryMode().stop(p)) Msg.send(p, "§a능력 써 보기를 끝냈어요. 원래 능력·인벤토리·게임 모드로 돌아왔어요.");
                    else Msg.send(p, "§7능력을 써 보는 중이 아니에요.");
                    return;
                }
                Ability a = plugin.abilities().find(rest(args, 1));
                if (a == null) { Msg.send(s, "§c없는 능력이에요: §f" + rest(args, 1) + " §7(/ya info 로 목록 보기)"); return; }
                String err = plugin.tryMode().start(p, a);
                if (err != null) { Msg.send(p, "§c" + err); return; }
                Msg.send(p, "§b" + a.name() + "§f 능력을 써 봐요. 쿨타임은 바로 풀려요. §7능력 사용: " + a.usage());
                Msg.send(p, "§7끝내기: /ya try off · /ya 써보기 끄기 (원래 능력·인벤토리·게임 모드로)");
            }
            case "mob" -> onOff(s, args, "몹 막기", "몹스폰막기", plugin.mobs().on(), "저절로 나오는 몹을 막아요. 능력으로 부르는 몹은 나와요.", "몹이 원래 마크처럼 나와요.", false);
            case "delay", "sweep", "snowball", "weapon", "armor" -> { // 1.3.1: /ya version <항목> 과 똑같이 동작
                String[] a2 = new String[args.length + 1]; a2[0] = "version"; a2[1] = sub; System.arraycopy(args, 1, a2, 2, args.length - 1);
                version(s, a2, g); }
            case "version" -> version(s, args, g);
            case "kit" -> onOff(s, args, "기본 무장 주기", "기본무장지급", plugin.getConfig().getBoolean("기본무장지급", true), "시작할 때 무기와 갑옷을 줘요.", "빈손으로 시작해요.", false);
            case "level" -> onOff(s, args, "레벨 주기", "레벨지급", plugin.getConfig().getBoolean("레벨지급", false), "시작할 때 레벨과 마법 부여 재료를 줘요.", "레벨을 주지 않아요.", false);
            case "safe" -> { if (args.length >= 2 && norm(args[1]).equals("skip")) g.skipSafe(s); else if (args.length >= 2 && args[1].matches("\\d{1,4}")) secondsOrOff(s, "무적 시간", "무적시간", "무적사용", parseInt(args[1])); else onOff(s, args, "무적 시간", "무적사용", plugin.getConfig().getBoolean("무적사용", true), "시작하고 잠시 피해를 받지 않아요.", "준비 시간 없이 바로 싸워요.", false); }

            case "coords" -> { if (args.length >= 2 && args[1].matches("\\d{1,4}")) secondsOrOff(s, "좌표 알림 간격", "좌표알림간격", "좌표알림", parseInt(args[1])); else onOff(s, args, "좌표 알림", "좌표알림", plugin.getConfig().getBoolean("좌표알림", true), "전투가 시작되고 " + plugin.getConfig().getInt("좌표알림간격", 60) + "초마다 생존자 좌표를 알려요.", "좌표를 알리지 않아요.", false); }
            case "elimination" -> onOff(s, args, "탈락 시스템", "탈락사용", g.eliminationOn(), "죽으면 탈락해 관전자가 되고, 마지막 1명(팀)이 우승해요.", "죽어도 탈락하지 않고 부활해요 (인벤세이브가 아니면 능력 아이템만 다시). 승패 없이 /ya stop 으로 끝내요.", false);
            case "team" -> team(s, args);
            case "alisthide" -> onOff(s, args, "탈락자 숨김", "탈락자숨김", plugin.getConfig().getBoolean("탈락자숨김", true), "능력자 목록에서 탈락한 사람을 빼요.", "능력자 목록에 탈락한 사람도 (탈락)으로 보여요.", false); // 1.6.2: 숨은 옛 이름 (지금은 /ya alist hide)

            case "quitsafe" -> { if (args.length >= 2 && norm(args[1]).equals("time")) quitGrace(s, args); else onOff(s, args, "나가기 보호", "나가기보호", plugin.getConfig().getBoolean("나가기보호", false), "게임 중에 나가도 탈락하지 않고, 다시 들어오면 그 자리에서 이어서 해요.", graceText(), false); } // 1.6.6: time
            case "keepinv" -> { if (onOff(s, args, "인벤토리 세이브", "인벤세이브", plugin.getConfig().getBoolean("인벤세이브", false), "죽어도 아이템과 경험치가 그대로예요. (게임 중에도, 사망 시 아이템 떨굼보다 먼저)", "죽으면 아이템과 경험치를 떨궈요.", false)) plugin.rules().apply(true); }
            case "scoreboard" -> {
                if (args.length >= 2 && norm(args[1]).equals("address")) {
                    if (args.length < 3) { String a = plugin.side().address(); Msg.send(s, "§f스코어보드 서버 주소: " + (a == null || a.isBlank() ? "§7없음 (/ya scoreboard address <글>, 지우기는 /ya scoreboard address clear)" : "§e" + a)); return; }
                    String v = rest(args, 2); if (v.equalsIgnoreCase("clear") || v.equals("지우기")) v = "";
                    plugin.getConfig().set("스코어보드.서버주소", v); plugin.saveConfig();
                    Msg.send(s, v.isEmpty() ? "§a서버 주소 줄을 뺐어요." : "§a스코어보드 맨 아래에 §f" + v + "§a 를 보여요.");
                    return;
                }
                onOff(s, args, "스코어보드", "스코어보드.사용", plugin.side().on(), "게임 중 오른쪽에 능력·쿨타임·지속시간·킬·어시스트가 보여요.", "스코어보드를 보이지 않아요.", false);
            }
            case "endtp" -> onOff(s, args, "종료 이동", "종료이동", plugin.getConfig().getBoolean("종료이동", true), "게임이 끝나면 모두 스폰으로 옮겨요.", "게임이 끝나도 그 자리에 있어요.", false);
            case "durability" -> onOff(s, args, "내구도 무한", "내구도무한", plugin.getConfig().getBoolean("내구도무한", true), "모든 아이템의 내구도가 닳지 않아요.", "아이템 내구도가 원래대로 닳아요.", false);
            case "killlog" -> onOff(s, args, "킬 로그", "킬로그", plugin.getConfig().getBoolean("킬로그", true), "처치하면 '…님과의 전투에서 승리하였습니다.' 가 나와요.", "처치해도 승리 줄은 안 나와요 (능력·탈락 줄만).", false);
            case "time" -> fixed(s, args, "시간 고정", "시간고정", List.of("day", "night", "off"), List.of("낮", "밤", "끄기"));
            case "weather" -> fixed(s, args, "날씨 고정", "날씨고정", List.of("clear", "rain", "off"), List.of("맑음", "비", "끄기"));
            case "tpall" -> tpall(s, args);
            case "setspawn" -> {
                if (!(s instanceof Player me)) { Msg.send(s, "§c게임 안에서만 쓸 수 있어요."); return; }
                Location l = me.getLocation();
                me.getWorld().setSpawnLocation(l.getBlockX(), l.getBlockY(), l.getBlockZ());
                plugin.getConfig().set("스폰위치", me.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ()); plugin.saveConfig();
                java.util.function.DoubleFunction<String> f2 = v -> { String t = String.format(Locale.ROOT, "%.2f", v); return t.replaceAll("\\.?0+$", ""); };
                Msg.send(s, "§f" + me.getWorld().getName() + " 의 스폰을 §eX " + f2.apply(l.getX()) + " Y " + f2.apply(l.getY()) + " Z " + f2.apply(l.getZ()) + "§f 로 정했어요. §7(서 있던 자리 그대로, 방향은 저장 안 함. §7(처음 접속·침대 없는 리스폰·시작 위치 스폰·종료 이동·최종 구역 기본값이 여기를 써요)");
            }
            case "startpos" -> startpos(s, args);
            case "shield" -> onOff(s, args, "우클릭 방패", "우클릭방패", plugin.shield().on(), "검을 들고 우클릭하는 동안 방패로 막아요.", "검을 우클릭해도 방패가 생기지 않아요.", false);
            case "regen" -> regen(s, args); // 1.4.1
            case "hunger" -> {
                boolean now = plugin.game().fixedFood() > 0;
                if (args.length >= 2 && norm(args[1]).equals("on") && plugin.getConfig().getInt("배고픔고정", 19) <= 0) plugin.getConfig().set("배고픔고정", 19);
                onOff(s, args, "배고픔 고정", "배고픔고정사용", now, "배고픔이 " + Math.min(20, plugin.getConfig().getInt("배고픔고정", 19)) + "에서 줄지 않아요.", "배고픔이 원래 마크처럼 줄어요.", false);
                plugin.game().keepFood();
            }
            case "reroll" -> { // 1.3.1 재추첨 횟수
                int now = plugin.getConfig().getInt("추첨.재추첨횟수", 1);
                if (args.length < 2) { Msg.send(s, "§f재추첨 횟수: §e" + now + "번 §7(/ya reroll <0~10>, 0 = 재추첨 없음)"); return; }
                int n = parseInt(args[1]);
                if (n < 0 || n > 10) { Msg.send(s, "§c0 ~ 10 사이 숫자를 넣어 주세요. (0 = 재추첨 없음)"); return; }
                plugin.getConfig().set("추첨.재추첨횟수", n); plugin.saveConfig();
                Msg.send(s, n == 0 ? "§a이제 재추첨을 할 수 없어요. §7(다음 추첨부터)" : "§a재추첨을 한 사람당 " + n + "번 할 수 있어요. §7(다음 추첨부터)");
            }
            case "duplicate" -> onOff(s, args, "능력 중복 허용", "추첨.중복허용", plugin.getConfig().getBoolean("추첨.중복허용", false), "여러 사람이 같은 능력을 받을 수 있어요.", "한 판에 같은 능력은 한 사람만 받아요. (능력 수보다 인원이 많으면 자동으로 겹쳐요)", false);
            case "revive", "join" -> { // 1.3.1 부활·중간 참가
                boolean rv = sub.equals("revive");
                if (args.length < 2) { Msg.send(s, rv ? "§c/ya revive <닉> §7(게임 중 탈락한 사람을 같은 능력으로 부활)" : "§c/ya join <닉> §7(게임 중 참가하지 않은 사람을 무작위 능력으로 참가)"); return; }
                Player t = Bukkit.getPlayerExact(args[1]);
                if (t == null) { Msg.send(s, "§c" + args[1] + "님은 지금 접속해 있지 않아요."); return; }
                if (rv) plugin.game().revive(s, t); else plugin.game().join(s, t);
            }
            case "preset" -> preset(s, args);
            case "npc" -> npc(s, args);
            case "reload" -> { plugin.reloadConfig(); plugin.abilities().migrateIds(); applyNow(); Msg.send(s, "§aconfig.yml 을 다시 읽었어요."); }
            default -> {}
        }
    }

    /** 켜기/끄기 설정. 뒤에 아무것도 없으면 지금 상태만. 바로 적용되고 config.yml 에 저장됨 */
    /** Minecraft 1.8 방식 항목: 이름, 한글, 설정 키(true = 1.8), 설명 */
    private static final String[][] V18 = {
            {"delay", "딜레이", "옛날전투", "공격 딜레이 없음", "공격 게이지 없이 계속 때려요."},
            {"sweep", "휩쓸기", "휩쓸기없음", "검 휩쓸기 없음", "때린 상대만 맞고 휩쓸기 인챈트도 효과가 없어요."},
            {"snowball", "눈덩이", "눈덩이넉백", "눈덩이·계란 넉백", "눈덩이·계란에 맞은 플레이어가 피해 없이 밀려나요."},
            {"weapon", "무기", "무기1_8피해", "무기 피해·날카로움", "검·도끼·곡괭이·삽·괭이 피해와 날카로움(단계당 +1.25)이 Minecraft 1.8 값이고 설명 = 실제 피해예요."},
            {"armor", "방어", "방어1_8", "갑옷 방어력·보호", "갑옷 1점마다 4%, 보호 인챈트는 조각 점수 I 1, II 2, III 3, IV 5에 맞을 때마다 50~100% 무작위예요."}};

    static String[][] v18() { return V18; }

    /** /ya version [항목] [on|off] */
    /** 1.3.1: 끝 글자 받침에 맞는 을/를 */
    /** 1.6.3: 다시 읽은 설정 중 바로 바뀌어야 하는 것 (Minecraft 1.8 방식 공격 딜레이·월드 규칙·배고픔) */
    private void applyNow() { plugin.game().attackDelay(); plugin.rules().apply(true); plugin.game().keepFood(); }

    /** 1.3.1 /ya preset save|load|list|delete <이름> */
    private void preset(CommandSender s, String[] args) {
        RulePresets r = plugin.presets();
        String op = args.length >= 2 ? norm(args[1]) : "list";
        if (op.equals("list") || op.equals("alist")) { r.list(s); return; }
        if (args.length < 3) { Msg.send(s, "§c/ya preset save|load|delete <이름> · list"); return; }
        boolean conf = norm(args[args.length - 1]).equals("confirm") && op.equals("delete");
        String name = String.join(" ", Arrays.copyOfRange(args, 2, conf ? args.length - 1 : args.length)).trim();
        if (name.isEmpty() || name.length() > 24) { Msg.send(s, "§c이름은 1~24글자로 써 주세요."); return; }
        switch (op) {
            case "save" -> { boolean had = r.exists(name); if (r.save(name)) Msg.send(s, "§a지금 게임 규칙을 '" + name + "'" + (had ? "에 덮어 저장했어요." : "(으)로 저장했어요.") + " §7(경기장·시작 위치·최종 장소 위치·금지 목록·기록은 빼고)"); else Msg.send(s, "§c저장하지 못했어요."); }
            case "load" -> {
                if (plugin.game().running()) { Msg.send(s, "§c게임 중에는 규칙 묶음을 불러올 수 없어요."); return; }
                int n = r.load(name);
                if (n < 0) Msg.send(s, "§c'" + name + "' 규칙 묶음이 없어요. §7(/ya preset list)"); else { applyNow(); Msg.send(s, "§a'" + name + "' 규칙 묶음을 불러왔어요. §7(" + n + "개 항목, 바로 적용)"); }
            }
            case "delete" -> {
                if (!r.exists(name)) { Msg.send(s, "§c'" + name + "' 규칙 묶음이 없어요."); return; }
                if (!conf) { ask(s, "§e'" + name + "' 규칙 묶음을 지울까요?", "/ya preset delete " + name + " confirm"); return; }
                r.delete(name); Msg.send(s, "§a'" + name + "' 규칙 묶음을 지웠어요.");
            }
            default -> Msg.send(s, "§c/ya preset save|load|delete <이름> · list");
        }
    }

    static String eul(String w) {
        String t = org.bukkit.ChatColor.stripColor(w).trim();
        char c = t.isEmpty() ? 'a' : t.charAt(t.length() - 1);
        return c >= 0xAC00 && c <= 0xD7A3 && (c - 0xAC00) % 28 != 0 ? "을 " : "를 ";
    }

    private void version(CommandSender s, String[] args, GameManager g) {
        String item = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        String[] it = null;
        for (String[] r : V18) if (r[0].equals(item) || r[1].equals(args.length >= 2 ? args[1] : "")) it = r;
        boolean all = item.equals("all") || (args.length >= 2 && args[1].equals("전체"));
        if (args.length < 2 || (it == null && !all)) {
            if (args.length >= 2) Msg.send(s, "§c그런 항목이 없어요.");
            Msg.send(s, "§eMinecraft 1.8 방식 §7(/ya version <항목> on|off, all 은 전체)");
            for (String[] r : V18) { boolean on = plugin.getConfig().getBoolean(r[2], true); Msg.send(s, " §f" + r[0] + " §7(" + r[1] + ") §f" + r[3] + ": " + (on ? "§a켜짐" : "§7꺼짐 (지금 마크)")); }
            return;
        }
        String v = args.length >= 3 ? norm(args[2]) : "";
        if (v.isEmpty() && it != null) { boolean on = plugin.getConfig().getBoolean(it[2], true); Msg.send(s, "§f" + it[3] + " (Minecraft 1.8): " + (on ? "§a켜짐 §7" + it[4] : "§7꺼짐 지금 마크 방식이에요.")); return; }
        if (!v.equals("on") && !v.equals("off")) { Msg.send(s, "§con(켜기) 또는 off(끄기)를 넣어 주세요."); return; }
        boolean on = v.equals("on");
        for (String[] r : V18) if (all || r == it) plugin.getConfig().set(r[2], on);
        plugin.saveConfig();
        g.attackDelay();
        if (plugin.weaponOld()) for (Player q : Bukkit.getOnlinePlayers()) plugin.axes().apply(q); else { plugin.axes().revertAll(); for (Player q : Bukkit.getOnlinePlayers()) plugin.axes().apply(q); }
        String nm = all ? "Minecraft 1.8 방식 전체" : it[3];
        Msg.send(s, "§f" + nm + eul(nm) + (on ? "§a켰어요." + (all ? "" : " §7" + it[4]) : "§c껐어요. §7지금 마크 방식이에요."));
    }

    /** 1.4.1 /ya regen [on|off] · amount <1~20> · time <0.5~60> (0.5초 단위) */
    private void regen(CommandSender s, String[] args) {
        Regen r = plugin.regen();
        String raw = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        String gap = ArenaManager.gapText(r.time());
        String now = (r.on() ? "§a켜짐" : "§c꺼짐") + " §7(" + gap + "초마다 체력 " + r.amount() + ")";
        if (raw.isEmpty()) { Msg.send(s, "§f자연 회복: " + now + " §7/ 기본: 켜짐, 2.5초마다 체력 1 (하트 반 칸)"); return; }
        if (raw.equals("amount") || raw.equals("회복량")) {
            if (args.length < 3) { Msg.send(s, "§f자연 회복량: §e체력 " + r.amount() + " §7(/ya regen amount <1~20>, 1 = 하트 반 칸)"); return; }
            int n = parseInt(args[2]);
            if (n < Regen.MIN_AMOUNT || n > Regen.MAX_AMOUNT) { Msg.send(s, "§c1 ~ 20 사이 숫자를 넣어 주세요. (1 = 하트 반 칸)"); return; }
            plugin.getConfig().set("자연회복.회복량", n); plugin.saveConfig(); r.restart();
            Msg.send(s, "§f자연 회복량을 §e체력 " + n + "§f로 바꿨어요. §7(" + gap + "초마다)");
            return;
        }
        if (raw.equals("time") || raw.equals("간격") || raw.equals("interval")) {
            if (args.length < 3) { Msg.send(s, "§f자연 회복 간격: §e" + gap + "초 §7(/ya regen time <0.5~60>, 0.5초 단위)"); return; }
            double v; try { v = Double.parseDouble(args[2]); } catch (NumberFormatException e) { v = -1; }
            if (v < Regen.MIN_TIME || v > Regen.MAX_TIME || v * 2 != Math.floor(v * 2)) { Msg.send(s, "§c0.5 ~ 60 사이, 0.5초 단위 숫자를 넣어 주세요. (예: 1, 2.5, 5 · 기본 2.5)"); return; }
            plugin.getConfig().set("자연회복.간격", v); plugin.saveConfig(); r.restart();
            Msg.send(s, "§f자연 회복 간격을 §e" + ArenaManager.gapText(v) + "초§f로 바꿨어요. §7(체력 " + r.amount() + "씩)");
            return;
        }
        String[] a2 = args.clone(); a2[1] = norm(args[1]);
        onOff(s, a2, "자연 회복", "자연회복.사용", r.on(), gap + "초마다 체력 " + r.amount() + "씩 차요. (마크 기본 자연 회복은 막음)", "마크 기본 자연 회복으로 돌아가요.", false);
        r.restart();
    }

    /** 1.6.1: 바꿨으면 true. on·off 가 아니거나 뒤에 더 쓰면 사용법만 보이고 바꾸지 않음 */
    private boolean onOff(CommandSender s, String[] args, String name, String key, boolean now, String onText, String offText, boolean flip) {
        String v = args.length >= 2 ? norm(args[1]) : "";
        if (v.isEmpty()) { Msg.send(s, "§f" + name + ": " + (now ? "§a켜짐 §7" + onText : "§7꺼짐 " + offText)); return false; }
        if ((!v.equals("on") && !v.equals("off")) || args.length > 2) { Msg.send(s, "§con(켜기) 또는 off(끄기)만 넣어 주세요."); return false; }
        boolean on = v.equals("on");
        plugin.getConfig().set(key, on != flip); plugin.saveConfig(); // flip: 켜면 false 로 적는 설정
        Msg.send(s, "§f" + name + eul(name) + (on ? "§a켰어요. §7" + onText : "§c껐어요. §7" + offText));
        return true;
    }

    /** 1.0.1 /ya team set <닉> <팀> · clear · list : 팀전에서 정한 팀으로 (지정 안 한 사람은 무작위) */
    private void team(CommandSender s, String[] args) {
        GameManager g = plugin.game();
        String raw = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        // 1.3.1: /ya team size|count = 옛 /ya teamsize|teamcount
        if (raw.equals("size") || raw.equals("인원") || raw.equals("팀인원")) { adminCmd(s, "teamsize", Arrays.copyOfRange(args, 1, args.length)); return; }
        if (raw.equals("count") || raw.equals("개수") || raw.equals("팀개수")) { adminCmd(s, "teamcount", Arrays.copyOfRange(args, 1, args.length)); return; }
        String v = args.length >= 2 ? norm(args[1]) : "";
        switch (v) {
            case "set", "points" -> {
                if (args.length < 4) { Msg.send(s, "§c/ya team set <닉> <팀> §7(팀: RED·BLUE·GREEN… 또는 직접 정한 이름)"); return; }
                org.bukkit.OfflinePlayer t = Bukkit.getPlayerExact(args[2]);
                if (t == null) { Msg.send(s, "§c접속 중인 플레이어가 아니에요."); return; }
                g.presetTeam(s, t, rest(args, 3));
            }
            case "clear", "reset", "remove", "delete" -> {
                if (args.length >= 3 && !norm(args[2]).equals("confirm")) { // 1.3.1: 나간 사람의 지정도 하나씩 지울 수 있음
                    org.bukkit.OfflinePlayer t = Bukkit.getPlayerExact(args[2]);
                    if (t == null) for (UUID id : g.presets().keySet()) { String n = Bukkit.getOfflinePlayer(id).getName(); if (args[2].equalsIgnoreCase(n) || id.toString().startsWith(args[2])) t = Bukkit.getOfflinePlayer(id); }
                    if (t == null) { Msg.send(s, "§c" + args[2] + " 님은 팀 지정이 없어요."); return; }
                    g.unpresetTeam(s, t);
                } else if (args.length < 3) ask(s, "§e팀 지정 " + g.presets().size() + "개를 모두 지울까요?", "/ya team clear confirm");
                else g.clearPresetTeams(s);
            }
            case "", "list", "alist" -> g.listPresetTeams(s);
            case "default" -> onOff(s, new String[]{args[0], args.length >= 3 ? args[2] : ""}, "팀전 기본 사용", "팀전.기본사용", plugin.getConfig().getBoolean("팀전.기본사용", false), "/ya start 만 써도 팀전으로 시작해요.", "/ya start 만 쓰면 개인전으로 시작해요.", false);
            default -> Msg.send(s, "§c/ya team set <닉> <팀> · clear [닉] · list · size <수> · count <수|auto> · default on|off");
        }
    }

    /** 1.3.1: 초 설정. 0 이면 끄기, 10 이상이면 켜고 그 초로 */
    /** 1.6.6: 나가기 보호가 꺼져 있을 때의 설명 (끊김 유예 시간 포함) */
    private String graceText() {
        int g = plugin.game().graceSeconds();
        return g > 0 ? "전투 중에 나가도 " + g + "초 안에 돌아오면 이어서 해요. 10초 안에 플레이어에게 맞고 나가면 바로 탈락해요. (무적 시간 중에는 늘 이어서)"
                : "게임 중에 나가면 바로 탈락해요. (무적 시간 중에 나가는 건 늘 괜찮아요)";
    }

    /** 1.6.6: /ya quitsafe time <0~600> — 끊김 유예 시간 */
    private void quitGrace(CommandSender s, String[] args) {
        if (args.length < 3) { Msg.send(s, "§f끊김 유예 시간: §e" + plugin.game().graceSeconds() + "초 §7(나가기 보호가 꺼져 있을 때, 전투 중 나간 사람이 이 안에 돌아오면 이어서. 0 = 바로 탈락) §f/ya quitsafe time <0~600>"); return; }
        if (!admin(s)) return;
        if (!args[2].matches("\\d{1,4}") || parseInt(args[2]) > 600) { Msg.send(s, "§c0부터 600까지의 초로 넣어 주세요. (0 = 바로 탈락)"); return; }
        int v = parseInt(args[2]);
        plugin.getConfig().set("나가기보호시간", v); plugin.saveConfig();
        Msg.send(s, v == 0 ? "§f끊김 유예를 §c껐어요. §7전투 중에 나가면 바로 탈락해요." : "§f끊김 유예 시간을 §e" + v + "초§f로 정했어요. §7" + graceText());
        if (plugin.getConfig().getBoolean("나가기보호", false)) Msg.send(s, "§7지금은 나가기 보호가 켜져 있어서, 언제 나가도 시간과 상관없이 이어서 해요.");
    }

    private void secondsOrOff(CommandSender s, String name, String key, String onKey, int v) {
        if (!admin(s)) return;
        if (v == 0) { plugin.getConfig().set(onKey, false); plugin.saveConfig(); Msg.send(s, "§f" + name.replace(" 간격", "").replace(" 시간", "") + eul(name.replace(" 간격", "").replace(" 시간", "")) + "§c껐어요. §7(0 = 끔)"); return; }
        if (v < 10) { Msg.send(s, "§c0(끄기) 또는 10초 이상으로 넣어 주세요."); return; }
        plugin.getConfig().set(onKey, true);
        seconds(s, name, key, v);
    }

    /** 1.3.1: /ya ban|unban grade <등급> */
    private void gradeBan(CommandSender s, boolean ban, String g) {
        kr.yellowbear.yellowability.ability.Grade gr = null;
        for (var x : kr.yellowbear.yellowability.ability.Grade.values()) if (x.name().equalsIgnoreCase(g)) gr = x;
        if (gr == null) { Msg.send(s, "§c/ya " + (ban ? "ban" : "unban") + " grade <GOD|L|SS|S|A|B|C|F>"); return; }
        AbilityManager am = plugin.abilities();
        int n = 0;
        for (Ability a : am.all()) if (a.grade == gr && am.isOff(a) != ban) {
            if (ban && am.enabled().size() <= 1) { Msg.send(s, "§c능력을 모두 금지할 수는 없어요. 하나는 남겨 뒀어요."); break; }
            if (am.setBanned(a, ban)) n++;
        }
        Msg.send(s, (ban ? "§c" : "§a") + gr.name() + " 등급 능력 " + n + "개를 " + (ban ? "금지" : "허용") + "했어요. §7추첨에 쓰는 능력 " + am.enabled().size() + "개, 다음 추첨부터");
    }

    /** 1.3.1: 되돌리기 어려운 명령은 모두 confirm 을 붙여 한 번 더 (채팅의 [확인]을 눌러도 됨) */
    private static void ask(CommandSender s, String what, String confirmCmd) {
        Msg.send(s, what + " §f정말 하려면 §e" + confirmCmd + " §7(한글은 끝에 '확인')");
        button(s, "§c[확인]", confirmCmd, "§7눌러서 실행해요.");
    }

    /** 초 단위 숫자 설정 (10초 이상) */
    private void seconds(CommandSender s, String name, String key, int v) {
        if (v < 10) { Msg.send(s, "§c10초 이상으로 넣어 주세요."); return; }
        plugin.getConfig().set(key, v); plugin.saveConfig();
        Msg.send(s, "§f" + name + "을 §e" + v + "초§f로 정했어요.");
    }

    /** 여러 값 중 하나로 고정하는 설정. 뒤를 빼면 지금 상태 */
    private void fixed(CommandSender s, String[] args, String name, String key, List<String> en, List<String> ko) {
        String now = WorldRules.read(plugin, key);
        String shown = ko.get(Math.max(0, en.indexOf(now)));
        if (args.length < 2) { Msg.send(s, "§f" + name + ": " + (now.equals("off") ? "§7꺼짐 (원래 마크처럼 바뀜)" : "§a" + shown)); return; }
        String v = ko.contains(args[1]) ? en.get(ko.indexOf(args[1])) : norm(args[1]); // 1.3.1: 한글 값은 그대로 (맑음 = clear)
        if (!en.contains(v)) { Msg.send(s, "§c" + String.join(", ", en) + " (" + String.join(", ", ko) + ") 중에서 넣어 주세요."); return; }
        plugin.getConfig().set(key, v); plugin.saveConfig();
        plugin.rules().apply(true);
        Msg.send(s, v.equals("off") ? "§f" + name + "을 §c껐어요. §7원래 마크처럼 바뀌어요." : "§f" + name + ": §a" + ko.get(en.indexOf(v)) + "§f(으)로 고정했어요.");
    }

    /** 1.2.1: 기록 초기화 확인 (같은 명령을 10초 안에 한 번 더) */
    private final Map<String, Long> resetAsk = new HashMap<>();

    /** who = 닉 또는 "*"(모든 기록). sure = GUI 확인 화면을 거침 */
    private void resetRecord(CommandSender s, String who, boolean sure) {
        if (!s.hasPermission("yellowability.admin")) { Msg.send(s, "§c관리자만 쓸 수 있어요."); return; }
        boolean all = "*".equals(who);
        if (who == null) { Msg.send(s, "§c/ya stats reset <닉>|all"); return; }
        String name = all ? null : plugin.records().recordName(who);
        if (!all && name == null) { Msg.send(s, "§7" + who + "의 기록이 없어요."); return; }
        String key = s.getName() + "|" + (all ? "*" : name.toLowerCase(Locale.ROOT));
        long now = System.currentTimeMillis();
        Long asked = resetAsk.get(key);
        if (!sure) { // 1.3.1: confirm 방식으로 통일
            ask(s, all ? "§e모든 기록(우승 순위·킬 순위·플레이어 기록·경기 기록)을 초기화할까요? §7(먼저 backups 폴더에 백업)" : "§e" + name + "님의 기록을 초기화할까요? §7(먼저 backups 폴더에 백업)",
                    all ? "/ya stats reset all confirm" : "/ya stats reset " + name + " confirm");
            return;
        }
        resetAsk.remove(key);
        String b = all ? plugin.records().resetAll() : plugin.records().resetPlayer(name);
        if (b == null) { Msg.send(s, "§c백업을 만들지 못해서 초기화하지 않았어요. 콘솔을 확인해 주세요."); return; }
        Msg.send(s, (all ? "§a모든 기록을 초기화했어요." : "§a" + name + "님의 기록을 초기화했어요. (우승·킬 순위에서도 빠짐)") + " §7백업: plugins/YellowAbility/" + b);
        plugin.getLogger().info(s.getName() + " 가 " + (all ? "모든 기록" : name + " 기록") + "을 초기화함. 백업: " + b);
    }

    /** 접속한 모두를 나에게 (콘솔이면 월드 스폰). 게임 중이면 confirm 이 있어야 함 */
    private void tpall(CommandSender s, String[] args) {
        boolean sure = args.length >= 2 && norm(args[1]).equals("confirm");
        if (args.length > 2 || (args.length == 2 && !sure)) { Msg.send(s, "§c/ya tpall [confirm] §7(confirm 은 게임 중일 때만 필요)"); return; } // 1.6.1
        if (plugin.game().running() && !sure) { ask(s, "§e게임 중이에요. 접속한 모두를 내 위치로 옮길까요?", "/ya tpall confirm"); return; } // 1.6.2: 다른 명령처럼 [확인] 버튼
        Location to = s instanceof Player me ? me.getLocation() : Bukkit.getWorlds().get(0).getSpawnLocation().add(0.5, 0, 0.5);
        int n = 0;
        for (Player q : Bukkit.getOnlinePlayers()) if (q != s && !q.isDead()) { kr.yellowbear.yellowability.ability.Fx.systemTeleport(q, to); n++; } // 1.6.1: 관리자 이동은 닻·사신 결투장이 막지 않음
        Msg.send(s, "§a" + n + "명을 " + (s instanceof Player ? "내 위치로" : "월드 스폰으로") + " 옮겼어요.");
    }

    private static final Map<String, String> START_MODE = Map.of("random", "무작위", "spawn", "스폰", "points", "지정");

    /** 시작 위치 방식과 지정 위치들 */
    private void startpos(CommandSender s, String[] args) {
        var c = plugin.getConfig();
        if (StartPoints.migrate(c)) plugin.saveConfig(); // 1.0.1: 번호만 있던 옛 위치에 이름 "1","2"… 붙이기
        List<String> pts = StartPoints.raw(c);
        String mode = c.getString("시작위치방식", "random"), v = args.length >= 2 ? norm(args[1]) : "";
        switch (v) {
            case "" -> {
                Msg.send(s, "§f시작 위치: §e" + START_MODE.getOrDefault(mode, mode) + " §7(저장한 위치 " + pts.size() + "개)");
                Msg.send(s, "§7/ya startpos random|spawn|points · add [이름] · list · remove <이름> · clear");
            }
            case "random", "spawn", "points" -> {
                c.set("시작위치방식", v); plugin.saveConfig();
                Msg.send(s, "§a시작 위치를 '" + START_MODE.get(v) + "' 방식으로 바꿨어요. " + switch (v) {
                    case "spawn" -> "§7모두 월드 스폰으로 가요.";
                    case "points" -> "§7저장한 위치에 한 사람(팀전은 한 팀)씩, 위치보다 많으면 남은 사람은 무작위예요.";
                    default -> "§7경기장 안 무작위 위치로 가요.";
                });
                if (v.equals("points") && pts.isEmpty()) Msg.send(s, "§e저장한 위치가 없어요. 서 있는 곳에서 /ya startpos add 로 넣어 주세요. (없으면 무작위)");
            }
            case "add" -> {
                Player p = player(s); if (p == null) return;
                String nm = args.length >= 3 ? org.bukkit.ChatColor.stripColor(rest(args, 2)).replace(";", "").trim() : "";
                if (nm.isEmpty()) nm = StartPoints.nextNumber(pts); // 이름을 안 쓰면 비어 있는 번호
                if (nm.length() > 20) { Msg.send(s, "§c이름은 20글자까지 쓸 수 있어요."); return; }
                if (StartPoints.find(pts, nm) >= 0) { Msg.send(s, "§c'" + nm + "' 이름의 시작 위치가 이미 있어요. 다른 이름을 쓰거나 먼저 지워 주세요. §7(/ya startpos remove " + nm + ")"); return; }
                pts.add(StartPoints.withName(StartPoints.encode(p.getLocation()), nm));
                c.set(StartPoints.KEY, pts); plugin.saveConfig();
                Location l = p.getLocation();
                Msg.send(s, "§a시작 위치 '" + nm + "'을(를) 저장했어요: §f" + l.getWorld().getName() + " X " + l.getBlockX() + " Y " + l.getBlockY() + " Z " + l.getBlockZ());
                Location ctr = plugin.arena().center();
                int half = plugin.arena().wantedSize() / 2;
                if (ctr != null && (ctr.getWorld() != l.getWorld() || Math.max(Math.abs(l.getX() - ctr.getX()), Math.abs(l.getZ() - ctr.getZ())) > half))
                    Msg.send(s, "§e이 위치는 지금 정한 경기장 밖이에요. (저장은 했어요)");
            }
            case "list", "alist" -> {
                if (pts.isEmpty()) { Msg.send(s, "§7저장한 시작 위치가 없어요. /ya startpos add"); return; }
                Msg.send(s, "§6시작 위치 §7(" + pts.size() + "개, 방식: " + START_MODE.getOrDefault(mode, mode) + ")");
                for (int i = 0; i < pts.size(); i++) {
                    String[] q = pts.get(i).split(";");
                    s.sendMessage("§f" + (i + 1) + ". §a" + StartPoints.name(pts.get(i)) + " §e" + q[0] + " §fX " + (int) Math.floor(Double.parseDouble(q[1])) + " Y " + (int) Math.floor(Double.parseDouble(q[2])) + " Z " + (int) Math.floor(Double.parseDouble(q[3])));
                }
            }
            case "remove", "delete" -> {
                String nm = args.length >= 3 ? rest(args, 2).trim() : "";
                int n = nm.isEmpty() ? -1 : StartPoints.find(pts, nm);
                if (n < 0) { Msg.send(s, nm.isEmpty() ? "§c/ya startpos remove <이름> §7(이름은 /ya startpos list)" : "§c'" + nm + "' 이름의 시작 위치가 없어요. §7(/ya startpos list)"); return; }
                nm = StartPoints.name(pts.remove(n));
                c.set(StartPoints.KEY, pts); plugin.saveConfig();
                Msg.send(s, "§a시작 위치 '" + nm + "'을(를) 지웠어요. §7(남은 " + pts.size() + "개)");
            }
            case "clear", "reset" -> {
                if (args.length < 3 || !norm(args[2]).equals("confirm")) { ask(s, "§e저장한 시작 위치 " + pts.size() + "개를 모두 지울까요?", "/ya startpos clear confirm"); return; }
                c.set(StartPoints.KEY, new ArrayList<String>()); plugin.saveConfig();
                Msg.send(s, "§a시작 위치를 모두 지웠어요.");
            }
            default -> Msg.send(s, "§c/ya startpos [random|spawn|points|add [이름]|list|remove <이름>|clear]");
        }
    }

    /** 최종 장소로 모이는 생존자 수. 0 이면 모으지 않음. 매번 config 를 읽으므로 진행 중인 판에도 바로 적용됨 */
    /** /ya border [on|off|level [1~10]|skiptp [on|off]] */
    private void border(CommandSender s, String[] args) {
        var c = plugin.getConfig(); var ar = plugin.arena();
        String sub = args.length >= 2 ? (args[1].equals("축소시간") ? "time" : norm(args[1])) : ""; // 1.2.0: 축소시간은 /ya 시간(time) 과 겹치지 않게 여기서만
        if (sub.isEmpty()) {
            Msg.send(s, "§f자기장: " + (ar.zoneOn() ? "§a켜짐" : "§c꺼짐 (경기장 벽·축소 없음)"));
            Msg.send(s, "§f자기장 레벨: " + (ar.levelOn() ? "§a켜짐" : "§7꺼짐 (config 축소단계 사용)") + " §f· 레벨 §e" + ar.level() + "§f (줄어드는 횟수)");
            Msg.send(s, "§f최종 크기면 이동 생략: " + (c.getBoolean("자기장레벨.최종크기면이동생략", true) + "").replace("true", "§a켜짐").replace("false", "§7꺼짐")
                    + " §7· 단계마다 " + ar.stageWait() + "초 기다린 뒤 " + ar.stageShrink() + "초 동안 줄어듦");
            Msg.send(s, "§f자기장 밖 피해: §e" + c.getDouble("경기장.자기장피해", 2.0) + " §7(밖에 있으면 " + ArenaManager.gapText(ar.hurtGap()) + "초마다)");
            Msg.send(s, "§7/ya border on|off · level on|off · level <1~10> · wait <초> · time <초> · damage <피해> · damagetime <초> · skiptp on|off · bar on|off");
            return;
        }
        if (!admin(s)) return;
        switch (sub) {
            case "on", "off" -> { c.set("자기장사용", sub.equals("on")); plugin.saveConfig();
                String later = plugin.game().running() ? " §7(다음 게임부터)" : "";
                Msg.send(s, sub.equals("on") ? "§a자기장을 켰어요. §7경기장 벽 안에서 시작하고 자기장이 줄어들어요." + later : "§c자기장을 껐어요. §7경기장 벽·축소·최종 장소 모으기 없이 진행해요." + later); }
            case "levelon", "leveloff" -> { c.set("자기장레벨.사용", sub.equals("levelon")); plugin.saveConfig();
                Msg.send(s, sub.equals("levelon") ? "§a자기장 레벨을 켰어요. §7레벨 " + ar.level() + " = " + ar.level() + "번 줄어들고, 마지막에는 최종 구역 크기까지 줄어요." : "§c자기장 레벨을 껐어요. §7config 의 축소단계대로 줄어요."); }
            case "level" -> {
                if (args.length < 3) { Msg.send(s, "§f자기장 레벨: " + (ar.levelOn() ? "§a켜짐" : "§7꺼짐") + " §f· §e" + ar.level() + " §7(/ya border level on|off · <1~10>)"); return; }
                String lv = norm(args[2]);
                if (lv.equals("on") || lv.equals("off")) { border(s, new String[]{args[0], "level" + lv}); return; }
                int v; try { v = Integer.parseInt(args[2]); } catch (NumberFormatException e) { v = -1; }
                if (v < 1 || v > 10) { Msg.send(s, "§c1~10 사이로 넣어 주세요."); return; }
                c.set("자기장레벨.레벨", v); plugin.saveConfig();
                Msg.send(s, "§f자기장 레벨을 §e" + v + "§f로 정했어요. §7" + v + "번 줄어들고, 마지막에는 최종 구역 크기까지 (다음 게임부터)");
            }
            case "skiptp" -> {
                boolean now = c.getBoolean("자기장레벨.최종크기면이동생략", true);
                String v = args.length >= 3 ? norm(args[2]) : "";
                if (v.isEmpty()) { Msg.send(s, "§f최종 크기면 이동 생략: " + (now ? "§a켜짐" : "§7꺼짐")); return; }
                if (!v.equals("on") && !v.equals("off")) { Msg.send(s, "§con(켜기) 또는 off(끄기)를 넣어 주세요."); return; }
                c.set("자기장레벨.최종크기면이동생략", v.equals("on")); plugin.saveConfig();
                Msg.send(s, v.equals("on") ? "§a켰어요. §7최종 인원이 되기 전에 최종 구역 크기까지 다 줄었으면 최종 장소로 옮기지 않아요." : "§c껐어요. §7최종 인원이 되면 언제나 최종 장소로 옮겨요.");
            }
            case "bar" -> { // 1.1.1 자기장 보스바
                boolean now = c.getBoolean("자기장보스바", true);
                String v = args.length >= 3 ? norm(args[2]) : "";
                if (v.isEmpty()) { Msg.send(s, "§f자기장 보스바: " + (now ? "§a켜짐" : "§7꺼짐")); return; }
                if (!v.equals("on") && !v.equals("off")) { Msg.send(s, "§con(켜기) 또는 off(끄기)를 넣어 주세요."); return; }
                c.set("자기장보스바", v.equals("on")); plugin.saveConfig();
                Msg.send(s, v.equals("on") ? "§a자기장 보스바를 켰어요. §7화면 위에 단계와 남은 초가 나와요. (다음 게임부터)" : "§c자기장 보스바를 껐어요. §7채팅 알림만 나와요. (다음 게임부터)");
            }
            case "damage" -> { // 1.3.1 자기장 밖 피해
                double now = c.getDouble("경기장.자기장피해", 2.0);
                if (args.length < 3) { Msg.send(s, "§f자기장 밖 피해: §e" + now + " §7(자기장 밖에 있으면 " + ArenaManager.gapText(ar.hurtGap()) + "초마다, /ya border damage <0~20>)"); return; }
                double v; try { v = Double.parseDouble(args[2]); } catch (NumberFormatException e) { v = -1; }
                if (v < 0 || v > 20) { Msg.send(s, "§c0 ~ 20 사이 숫자를 넣어 주세요. (소수 가능, 기본 2, 0 = 피해 없음)"); return; }
                c.set("경기장.자기장피해", v); plugin.saveConfig();
                Msg.send(s, "§a자기장 밖 피해를 " + v + "로 정했어요. §7(자기장 밖에 있으면 " + ArenaManager.gapText(ar.hurtGap()) + "초마다, 바로 적용)");
            }
            case "damagetime" -> { // 1.4.1 자기장 밖 피해 간격 (0.5초 단위)
                if (args.length < 3) { Msg.send(s, "§f자기장 밖 피해 간격: §e" + ArenaManager.gapText(ar.hurtGap()) + "초 §7(/ya border damagetime <0.5~10>, 0.5초 단위, 기본 1.5)"); return; }
                double v; try { v = Double.parseDouble(args[2]); } catch (NumberFormatException e) { v = -1; }
                if (v < ArenaManager.HURT_GAP_MIN || v > ArenaManager.HURT_GAP_MAX || v * 2 != Math.floor(v * 2)) { Msg.send(s, "§c0.5 ~ 10 사이, 0.5초 단위 숫자를 넣어 주세요. (예: 1, 1.5, 2 · 기본 1.5)"); return; }
                c.set("경기장.자기장피해간격", v); plugin.saveConfig();
                Msg.send(s, "§a자기장 밖 피해 간격을 " + ArenaManager.gapText(v) + "초로 정했어요. §7(바로 적용, 한 번에 피해 " + c.getDouble("경기장.자기장피해", 2.0) + ")");
            }
            case "wait", "time" -> { // 1.2.0 단계마다 대기·축소 시간
                boolean w = sub.equals("wait");
                String key = w ? "자기장레벨.단계대기" : "자기장레벨.축소시간", label = w ? "단계 대기 시간(줄어들기 전)" : "단계 축소 시간(줄어드는 동안)";
                long cur = w ? ar.stageWait() : ar.stageShrink();
                if (args.length < 3) { Msg.send(s, "§f자기장 " + label + ": §e" + cur + "초 §7(/ya border " + sub + " <" + ArenaManager.TIME_MIN + "~" + ArenaManager.TIME_MAX + ">)"); return; }
                long v; try { v = Long.parseLong(args[2]); } catch (NumberFormatException e) { v = -1; }
                if (v < ArenaManager.TIME_MIN || v > ArenaManager.TIME_MAX) { Msg.send(s, "§c" + ArenaManager.TIME_MIN + "~" + ArenaManager.TIME_MAX + "초 사이로 넣어 주세요."); return; }
                c.set(key, v); plugin.saveConfig();
                Msg.send(s, "§f자기장 " + label + "을 §e" + v + "초§f로 정했어요." + (plugin.game().running() ? " §7(진행 중인 게임은 다음 단계부터)" : "")
                        + (ar.levelOn() ? "" : " §7(지금은 자기장 레벨이 꺼져 있어 config 축소단계 값을 써요. 레벨을 켜면 적용돼요)"));
            }
            default -> Msg.send(s, "§c/ya border on|off · level on|off · level <1~10> · wait <초> · time <초> · damage <피해> · damagetime <초> · skiptp on|off · bar on|off");
        }
    }

    /** /ya final size [한 변] (10~500) */
    private void finalSize(CommandSender s, String[] args) {
        int now = plugin.getConfig().getInt("최종구역.크기", 40);
        if (args.length < 3) { Msg.send(s, "§f최종 구역 한 변: §e" + now + " §7(/ya final size <10~500>)"); return; }
        int n = parseInt(args[2]);
        if (n < 10 || n > 500) { Msg.send(s, "§c10 ~ 500 사이 숫자를 넣어 주세요."); return; }
        plugin.getConfig().set("최종구역.크기", n); plugin.saveConfig();
        Msg.send(s, "§a최종 구역 한 변을 " + n + "로 정했어요.");
        if (plugin.game().running()) Msg.send(s, plugin.arena().finalStarted() ? "§7이번 게임은 이미 최종 구역이라 다음 최종 구역부터 적용돼요." : "§7이번 게임의 최종 구역부터 적용돼요.");
    }

    private void finalCount(CommandSender s, String[] args) {
        int now = plugin.getConfig().getInt("최종구역.발동인원", 2);
        if (args.length < 3) { Msg.send(s, "§f최종 장소로 모이는 인원: §e" + (now < 2 ? "0 (모으지 않음)" : "생존자 " + now + "명 이하")); return; }
        int n = parseInt(args[2]);
        if (n < 0 || n == 1) { Msg.send(s, "§c2 이상 숫자를 넣어 주세요. 0 은 최종 장소로 모으지 않기예요."); return; }
        plugin.getConfig().set("최종구역.발동인원", n); plugin.saveConfig();
        Msg.send(s, n == 0 ? "§a이제 최종 장소로 모으지 않아요." : "§a생존자가 " + n + "명 이하가 되면 최종 장소로 모아요. §7(" + n + "명보다 많이 시작한 게임만)");
        if (plugin.game().running()) Msg.send(s, plugin.arena().finalStarted() ? "§7이번 게임은 이미 최종 장소로 모여서 다음 게임부터 적용돼요." : "§7지금 게임에도 바로 적용돼요.");
    }

    private void arena(CommandSender s, String[] args) {
        ArenaManager ar = plugin.arena();
        Player p = s instanceof Player pp ? pp : null;
        org.bukkit.World w = p != null ? p.getWorld() : Bukkit.getWorlds().get(0);
        if (args.length < 2) { for (String l : ar.describe(w).split("\n")) Msg.send(s, l); return; }
        java.util.regex.Matcher pm = java.util.regex.Pattern.compile("(?:pos|모서리|꼭짓점)(\\d{1,2})").matcher(args[1].toLowerCase(java.util.Locale.ROOT));
        if (pm.matches()) { if (p == null) { Msg.send(s, "§c서 있는 곳을 찍는 명령어라 게임 안에서 써 주세요."); return; } Msg.send(s, ar.setVertex(parseInt(pm.group(1)), p.getLocation())); return; }
        if (args[1].equalsIgnoreCase("pos") || args[1].equals("모서리") || args[1].equals("꼭짓점")) { vertices(s, args, ar); return; }
        switch (norm(args[1])) {
            case "center" -> { if (p == null) return; ar.setCenter(p.getLocation());
                Msg.send(s, "§a여기를 경기장 중심으로 정했어요. 크기는 /ya arena size <한 변> 으로 정해 주세요."); }
            case "size" -> {
                int n = args.length >= 3 ? parseInt(args[2]) : -1;
                if (n < 10) { Msg.send(s, "§c/ya arena size <10 이상>"); return; }
                ar.setSize(n); Msg.send(s, "§a경기장 한 변을 " + n + "으로 정했어요. (중심을 안 정했으면 월드 스폰)");
            }
            case "reset" -> {
                if (args.length < 3 || !norm(args[2]).equals("confirm")) { ask(s, "§e직접 정한 경기장 설정(중심·크기·꼭짓점)을 지우고 자동 탐색으로 돌아갈까요?", "/ya arena reset confirm"); return; }
                ar.resetManual(); Msg.send(s, "§a직접 설정을 지웠어요. 시작할 때 자동으로 찾아요."); }
            case "auto" -> {
                if (args.length < 3 || !norm(args[2]).equals("confirm")) { ask(s, "§e직접 정한 경기장 설정을 지우고 건축물 구역을 자동으로 찾을까요?", "/ya arena auto confirm"); return; }
                ar.resetManual();
                Msg.send(s, "§7스폰 주변을 살펴보는 중...");
                ar.autoDetect(w, found -> {
                    if (found == null) Msg.send(s, "§e건축물 구역을 찾지 못했어요. §f/ya arena size <한 변> 으로 정해 주세요. (안 정하면 기본 " + plugin.getConfig().getInt("경기장.기본크기", 300) + ")");
                    else Msg.send(s, "§a찾은 구역: 중심 X" + found.getKey().getBlockX() + " Z" + found.getKey().getBlockZ()
                            + ", 한 변 " + found.getValue().intValue() + " §7(시작할 때 다시 탐색해요)");
                });
            }
            case "save" -> {
                boolean lead = args.length >= 4 && norm(args[2]).equals("confirm"), tail = args.length >= 4 && norm(args[args.length - 1]).equals("confirm"); // 1.6.2: 끝에 confirm (옛 '저장 confirm <이름>' 도 됨)
                boolean force = lead || tail;
                String name = lead ? rest(args, 3).trim() : tail ? String.join(" ", Arrays.copyOfRange(args, 2, args.length - 1)).trim() : args.length >= 3 ? rest(args, 2).trim() : "";
                if (name.isEmpty()) { Msg.send(s, "§c/ya arena save <이름> §7(한글·띄어쓰기 가능)"); return; }
                int r = ar.saveArena(name, force);
                if (r == 2) { Msg.send(s, "§c저장할 경기장이 없어요. §f/ya arena pos1 §7부터 꼭짓점을 찍어 주세요 (2개 또는 4개 이상)."); return; }
                if (r == 1) { ask(s, "§e'" + name + "' 저장을 지금 꼭짓점으로 덮어쓸까요?", "/ya arena save " + name + " confirm"); return; }
                Msg.send(s, "§a경기장을 '" + name + "' (으)로 저장했어요. §7(" + ar.vertexList().size() + "개, " + ArenaManager.shape(ar.vertexList()) + ")");
            }
            case "load" -> {
                String name = args.length >= 3 ? rest(args, 2).trim() : "";
                if (name.isEmpty()) { Msg.send(s, "§c/ya arena load <이름>"); return; }
                if (plugin.game().running()) { Msg.send(s, "§c게임 중에는 경기장을 바꿀 수 없어요. 게임이 끝난 뒤 불러와 주세요."); return; }
                String bad = ar.loadArena(name);
                Msg.send(s, bad != null ? bad : "§a'" + name + "' 경기장을 불러왔어요. 다음 게임부터 이 자기장을 써요. §7(" + ArenaManager.shape(ar.vertexList()) + ")");
            }
            case "list", "alist" -> {
                List<String> names = ar.savedNames();
                String cur = ar.current();
                Msg.send(s, "§f지금 쓰는 경기장: §e" + (cur != null ? cur : ar.vertexList().isEmpty() ? "저장 안 한 설정 (자동 탐색·중심·크기)" : "저장 안 한 꼭짓점 (" + ar.vertexList().size() + "개)"));
                if (names.isEmpty()) { Msg.send(s, "§7저장한 경기장이 없어요. §f/ya arena save <이름>"); return; }
                Msg.send(s, "§f저장한 경기장 (" + names.size() + "개) §7- 이름을 누르면 불러와요");
                int i = 0;
                for (String n : names) { List<String> v = ar.savedVertices(n);
                    button(s, "§e" + (++i) + ". " + (n.equals(cur) ? "§a" : "§f") + n + " §7| 꼭짓점 " + v.size() + "개 · " + ArenaManager.shape(v) + " · " + v.get(0).split(";")[0] + (n.equals(cur) ? " §a(지금)" : ""), "/ya arena load " + n, "§7누르면 이 경기장을 불러와요."); }
            }
            case "delete", "remove" -> {
                boolean lead = args.length >= 4 && norm(args[2]).equals("confirm"), tail = args.length >= 4 && norm(args[args.length - 1]).equals("confirm"); // 1.6.2: 끝에 confirm
                boolean force = lead || tail;
                String name = lead ? rest(args, 3).trim() : tail ? String.join(" ", Arrays.copyOfRange(args, 2, args.length - 1)).trim() : args.length >= 3 ? rest(args, 2).trim() : "";
                if (name.isEmpty()) { Msg.send(s, "§c/ya arena delete <이름>"); return; }
                if (ar.savedVertices(name) == null) { Msg.send(s, "§c'" + name + "' 이라는 저장한 경기장이 없어요."); return; }
                if (!force) { ask(s, "§e'" + name + "' 저장을 지울까요? §7(지금 꼭짓점은 그대로예요)", "/ya arena delete " + name + " confirm"); return; }
                ar.deleteArena(name); Msg.send(s, "§a'" + name + "' 저장을 지웠어요.");
            }
            default -> Msg.send(s, "§c/ya arena [auto|center|size|pos<번호>|pos list|reset|save|load|list|delete]");
        }
    }

    /** 채팅에 누를 수 있는 줄 (콘솔은 글만) */
    private static void button(CommandSender s, String text, String command, String hover) {
        if (!(s instanceof Player p)) { s.sendMessage(text); return; }
        net.md_5.bungee.api.chat.TextComponent c = new net.md_5.bungee.api.chat.TextComponent(net.md_5.bungee.api.chat.TextComponent.fromLegacyText(text));
        c.setClickEvent(new net.md_5.bungee.api.chat.ClickEvent(net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND, command));
        c.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT, new net.md_5.bungee.api.chat.hover.content.Text(hover)));
        p.spigot().sendMessage(c);
    }

    /** /ya arena pos list · remove <번호> · clear [confirm] */
    private void vertices(CommandSender s, String[] args, ArenaManager ar) {
        String sub = args.length >= 3 ? norm(args[2]) : "list";
        List<String> list = ar.vertexList();
        switch (sub) {
            case "list", "alist" -> {
                if (list.isEmpty()) { Msg.send(s, "§7찍은 꼭짓점이 없어요. §f/ya arena pos1 §7부터 서 있는 곳을 찍어요."); return; }
                Msg.send(s, "§f경기장 꼭짓점 (" + list.size() + "개, " + (list.size() == 2 ? "사각형" : list.size() >= 4 ? "다각형" : "아직 모양 없음") + ")");
                for (int i = 0; i < list.size(); i++) { String[] v = list.get(i).split(";"); Msg.send(s, "§e" + (i + 1) + ". §f" + v[0] + " X " + (int) Math.floor(Double.parseDouble(v[1])) + " Z " + (int) Math.floor(Double.parseDouble(v[2]))); }
            }
            case "remove", "delete" -> { int n = args.length >= 4 ? parseInt(args[3]) : -1; Msg.send(s, ar.removeVertex(n)); }
            case "clear", "reset" -> {
                if (args.length < 4 || !norm(args[3]).equals("confirm")) { ask(s, "§e꼭짓점 " + list.size() + "개를 모두 지울까요?", "/ya arena pos clear confirm"); return; }
                ar.clearVertices(); Msg.send(s, "§a꼭짓점을 모두 지웠어요. (경기장 크기·중심은 그대로)");
            }
            default -> Msg.send(s, "§c/ya arena pos [list|remove <번호>|clear]");
        }
    }

    /** 이 사람이 볼 수 있는 도움말 쪽 수 */
    static int helpPages(CommandSender s) {
        int n = 0;
        for (String[] r : HELP) if (r[2].isEmpty() || s.hasPermission("yellowability.admin")) n++;
        return Math.max(1, (n + 9) / 10);
    }

    private void help(CommandSender s, int page) {
        List<String[]> rows = new ArrayList<>();
        boolean admin = s.hasPermission("yellowability.admin");
        for (String[] r : HELP) if (r[2].isEmpty() || admin) rows.add(r);
        int pages = (rows.size() + 9) / 10;
        page = Math.max(1, Math.min(page, pages));
        s.sendMessage("§6━━━ §eYellowAbility 명령어 §f(" + page + "/" + pages + "쪽) §6━━━");
        String rr = String.valueOf(plugin.getConfig().getInt("추첨.재추첨횟수", 1));
        for (int i = (page - 1) * 10; i < Math.min(rows.size(), page * 10); i++) {
            String[] r = rows.get(i);
            s.sendMessage((r[2].isEmpty() ? "§e" : "§c") + r[0] + " §7- §f" + r[1].replace("{reroll}", rr));
        }
        if (page < pages) button(s, "§7다음 쪽: §e/ya commands " + (page + 1), "/ya commands " + (page + 1), "§7눌러서 다음 쪽을 봐요.");
        if (admin) s.sendMessage("§7(빨간색은 관리자 명령어)");
    }

    /** 1.6.1: 누르면 /ya commands 를 실행하는 [명령어 목록] */
    private static void commandsButton(CommandSender s) {
        if (s instanceof Player) button(s, "§e[명령어 목록]", "/ya commands", "§7눌러서 모든 명령어를 봐요.");
        else s.sendMessage("§7모든 명령어: /ya commands [쪽]");
    }

    /** 1.6.1: /ya stats ability [쪽] (옛 /ya astats). idx = 쪽 번호 자리 */
    /** 1.6.4: /ya stats file [on|off|max <개수>] — 판마다 경기 파일 */
    private void matchFile(CommandSender s, String[] args) {
        var c = plugin.getConfig();
        String use = "§7/ya stats file on|off · /ya stats file max <10~5000> · /ya 기록 파일 켜기|끄기|최대 <개수>";
        if (args.length == 2) {
            Msg.send(s, "§f경기 파일 기록: " + (c.getBoolean("경기파일.사용", true) ? "§a켜짐" : "§c꺼짐") + " §7(plugins/YellowAbility/경기기록, 지금 " + plugin.records().matchFileCount() + "개, 최대 " + plugin.records().matchFileMax() + "개)");
            Msg.send(s, use); return;
        }
        String v = norm(args[2]);
        if ((v.equals("on") || v.equals("off")) && args.length == 3) {
            c.set("경기파일.사용", v.equals("on")); plugin.saveConfig();
            Msg.send(s, v.equals("on") ? "§a경기 파일 기록을 켰어요. §7판이 끝날 때마다 경기기록 폴더에 파일을 남겨요." : "§c경기 파일 기록을 껐어요. §7(우승·킬·능력 통계는 그대로 쌓여요)");
            return;
        }
        if (v.equals("max") && args.length == 4 && args[3].matches("\\d{1,6}")) {
            int m = Math.max(10, Math.min(5000, Integer.parseInt(args[3])));
            c.set("경기파일.최대", m); plugin.saveConfig();
            Msg.send(s, "§a경기 파일은 최대 " + m + "개까지 남겨요. §7넘으면 오래된 것부터 지워요.");
            return;
        }
        Msg.send(s, "§c" + use);
    }

    /** 1.6.6: 쪽 번호와 정렬 기준(rate·games·kills·rank·top / 우승률·판수·평균킬·평균순위·상위) 을 순서 상관없이 */
    static final List<String> SORT_EN = List.of("rate", "games", "kills", "rank", "top"), SORT_KO = List.of("우승률", "판수", "평균킬", "평균순위", "상위");
    private void abilityStats(CommandSender s, String[] args, int idx) {
        int page = 1; RecordManager.Sort sort = RecordManager.Sort.RATE;
        String use = "§c/ya stats ability [쪽] [rate|games|kills|rank|top] · /ya 기록 능력 [쪽] [우승률|판수|평균킬|평균순위|상위]";
        if (args.length > idx + 2) { Msg.send(s, use); return; }
        for (int i = idx; i < args.length; i++) {
            if (args[i].matches("\\d{1,4}")) { page = Math.max(1, parseInt(args[i])); continue; }
            int k = SORT_EN.indexOf(args[i].toLowerCase(Locale.ROOT)); if (k < 0) k = SORT_KO.indexOf(args[i]);
            if (k < 0) { Msg.send(s, use); return; }
            sort = RecordManager.Sort.values()[k];
        }
        plugin.records().showAbilityStats(s, page, sort);
    }

    /** 1.6.1: 능력 이름(표시·기본)이나 id 에 글자가 들어가면. 띄어쓰기·대소문자 무시 */
    static String squash(String t) { return org.bukkit.ChatColor.stripColor(t).replace(" ", "").toLowerCase(Locale.ROOT); }

    private List<Ability> searchHits(String q) {
        List<Ability> hits = new ArrayList<>();
        for (Ability a : plugin.abilities().byGrade())
            if (squash(a.name()).contains(q) || squash(a.name).contains(q) || a.id.toLowerCase(Locale.ROOT).contains(q)) hits.add(a);
        return hits;
    }

    /** 1.6.1 /ya search <글자>: 누르면 /ya info <id>, 올리면 등급·짧은 설명 */
    private void search(CommandSender s, String[] args) {
        if (args.length < 2) { Msg.send(s, "§c/ya search <글자> §7(능력 이름이나 영어 id 의 일부, 예: /ya search 불)"); return; }
        String q = squash(rest(args, 1));
        if (q.isEmpty()) { Msg.send(s, "§c찾을 글자를 넣어 주세요."); return; }
        List<Ability> hits = searchHits(q);
        if (hits.isEmpty()) { Msg.send(s, "§7'" + rest(args, 1) + "' 이(가) 들어간 능력이 없어요. §f/ya info §7로 전체 목록을 볼 수 있어요."); return; }
        int max = 20;
        Msg.send(s, "§6=== 능력 찾기: '" + rest(args, 1) + "' (" + hits.size() + "개) ===" + (s instanceof Player ? " §7줄을 누르면 자세히" : ""));
        for (Ability a : hits.subList(0, Math.min(max, hits.size()))) {
            String d = a.skill != null && !a.skill.isBlank() ? a.skill : a.passive != null ? a.passive : "";
            d = org.bukkit.ChatColor.stripColor(d).replace("\n", " ").trim();
            if (d.length() > 60) d = d.substring(0, 60) + "…";
            button(s, a.rankText() + " §b" + a.name() + " §7(" + a.id + ")" + (plugin.abilities().isOff(a) ? " §c[금지]" : ""),
                    "/ya info " + a.id,
                    "§6등급: §f" + a.grade.name() + "\n§f" + (d.isEmpty() ? "설명 없음" : d) + "\n§e누르면 자세히 봐요.");
        }
        if (hits.size() > max) Msg.send(s, "§7" + (hits.size() - max) + "개 더 있어요. 글자를 더 넣어 좁혀 주세요.");
    }

    private static void showMine(Player p, String none) {
        Ability a = YellowAbility.get().abilities().of(p);
        if (a == null) Msg.send(p, none);
        else a.describe("내 능력").forEach(p::sendMessage);
    }

    /** 관전(다음 게임 추첨에서 빠짐) 켜기/끄기. 다른 사람은 관리자만 */
    private void ob(CommandSender s, String[] args) {
        Player t;
        if (args.length >= 2) {
            if (!admin(s)) return;
            t = Bukkit.getPlayerExact(args[1]);
            if (t == null) { Msg.send(s, "§c접속 중인 플레이어가 아니에요."); return; }
        } else { if (!admin(s)) return; t = player(s); if (t == null) return; } // 1.0.1: 관리자(OP)만
        boolean on = plugin.game().toggleOb(t);
        String m = (on ? "§a불참 켜짐§f: 다음 게임 추첨에서 빠져요." : "§a불참 꺼짐§f: 다음 게임부터 참가해요.")
                + (plugin.game().running() && plugin.game().isParticipant(t) ? " §7(지금 게임은 그대로, 다음 게임부터 적용)" : "");
        Msg.send(t, m);
        if (t != s) Msg.send(s, "§e" + t.getName() + " " + m);
    }

    private void showInfo(CommandSender s, String key) {
        Ability a = plugin.abilities().find(key);
        if (a == null) { Msg.send(s, "§c그런 능력이 없어요. /ya info 로 목록을 볼 수 있어요."); return; }
        a.describe("능력 정보").forEach(s::sendMessage);
        if (plugin.abilities().isOff(a)) s.sendMessage("§c[금지] 추첨에 안 나와요. §7(관리자: /ya unban " + a.id + ")");
    }

    /** from 번째부터 끝까지 (띄어쓰기가 있는 능력 이름) */
    private static String rest(String[] args, int from) { return String.join(" ", Arrays.copyOfRange(args, from, args.length)); }

    private static int page(String[] args, int idx) { return args.length > idx ? Math.max(1, parseInt(args[idx])) : 1; }
    private static int parseInt(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; } }

    private static Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        s.sendMessage("게임 안에서만 쓸 수 있어요.");
        return null;
    }

    private static boolean admin(CommandSender s) {
        if (s.hasPermission("yellowability.admin")) return true;
        Msg.send(s, "§c관리자(OP)만 쓸 수 있어요.");
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        boolean ko = label.equals("능력") || (args.length > 0 && args[0].chars().anyMatch(ch -> ch >= 0xAC00 && ch <= 0xD7A3 || ch >= 0x3131 && ch <= 0x318E)); // 1.6.5: /ya 뒤에 한글로 치면 한글 후보
        boolean adm = isAdmin(s);
        List<String> onoff = ko ? List.of("켜기", "끄기") : List.of("on", "off");
        String conf = ko ? "확인" : "confirm";
        if (args.length == 1) {
            String[] user = {"help", "commands", "menu", "yes", "no", "info", "search", "status", "stats", "top", "killtop", "watch", "absorb"};
            List<String> keys = new ArrayList<>(Arrays.asList(user));
            if (adm) keys.addAll(ADMIN);
            for (String k : keys) if (!HIDDEN.contains(k)) out.add(ko ? ALIAS.get(k).get(0) : k);
            return filter(out, args[0]);
        }
        String c0 = norm(args[0]);
        if (ADMIN.contains(c0) && !adm) return out; // 1.6.1: 관리자 명령어는 관리자에게만 (give 포함)
        String a1 = norm(args[1]), r1 = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            switch (c0) {
                case "start" -> out.addAll(ko ? List.of("개인전", "팀전") : List.of("solo", "team"));
                case "teamsize" -> out.addAll(List.of("2", "3", "4"));
                case "teamcount" -> out.addAll(ko ? List.of("자동", "2", "3", "4") : List.of("auto", "2", "3", "4"));
                case "confirmtime" -> out.addAll(List.of("60", "120", "180", "300"));
                case "arena" -> {
                    int n = Math.max(4, plugin.arena().vertexList().size() + 1);
                    out.addAll(ko ? List.of("자동", "중심", "크기") : List.of("auto", "center", "size"));
                    for (int i = 1; i <= n; i++) out.add((ko ? "모서리" : "pos") + i);
                    out.addAll(ko ? List.of("모서리", "초기화", "저장", "불러오기", "목록", "삭제") : List.of("pos", "reset", "save", "load", "list", "delete"));
                }
                case "final" -> out.addAll(ko ? List.of("설정", "초기화", "인원", "크기") : List.of("set", "reset", "count", "size"));
                case "border" -> out.addAll(ko ? List.of("켜기", "끄기", "레벨", "대기", "축소시간", "밖피해", "피해간격", "보스바") : List.of("on", "off", "level", "wait", "time", "damage", "damagetime", "bar")); // skiptp 는 숨김 (계속 동작)
                case "version" -> out.addAll(ko ? List.of("딜레이", "휩쓸기", "눈덩이", "무기", "방어", "전체") : List.of("delay", "sweep", "snowball", "weapon", "armor", "all"));
                case "scoreboard" -> { out.addAll(onoff); out.add(ko ? "주소" : "address"); }
                case "team" -> out.addAll(ko ? List.of("설정", "초기화", "목록", "인원", "개수", "기본") : List.of("set", "clear", "list", "size", "count", "default"));
                case "safe" -> { out.addAll(onoff); out.addAll(List.of(ko ? "스킵" : "skip", "0", "10", "20")); }
                case "coords" -> { out.addAll(onoff); out.addAll(List.of("0", "30", "60")); }
                case "reroll" -> out.addAll(List.of("0", "1", "2", "3"));
                case "regen" -> { out.addAll(onoff); out.addAll(ko ? List.of("회복량", "간격") : List.of("amount", "time")); }
                case "quitsafe" -> { out.addAll(onoff); out.add(ko ? "시간" : "time"); } // 1.6.6
                case "elimination", "delay", "sweep", "snowball", "weapon", "armor", "mob", "hunger", "keepinv", "shield", "kit", "level", "alisthide", "killlog", "durability", "endtp", "duplicate" -> out.addAll(onoff);
                case "commands", "ability" -> { for (int i = 1; i <= helpPages(s); i++) out.add(String.valueOf(i)); }
                case "help" -> { if (!(s instanceof Player)) for (int i = 1; i <= helpPages(s); i++) out.add(String.valueOf(i)); }
                case "time" -> out.addAll(ko ? List.of("낮", "밤", "끄기") : List.of("day", "night", "off"));
                case "weather" -> out.addAll(ko ? List.of("맑음", "비", "끄기") : List.of("clear", "rain", "off"));
                case "tpall" -> out.add(conf);
                case "startpos" -> out.addAll(ko ? List.of("무작위", "스폰", "지정", "추가", "보기", "삭제", "전부삭제") : List.of("random", "spawn", "points", "add", "list", "remove", "clear"));
                case "ban", "unban" -> { boolean ban = c0.equals("ban"); if (!ban) out.add(ko ? "전체" : "all"); out.add(ko ? "등급" : "grade"); for (Ability a : plugin.abilities().all()) if (plugin.abilities().isOff(a) != ban) out.add(abilityKey(a, ko)); }
                case "info" -> { for (var gr : kr.yellowbear.yellowability.ability.Grade.values()) out.add(gr.name()); for (Ability a : plugin.abilities().all()) out.add(abilityKey(a, ko)); }
                case "search" -> { for (Ability a : plugin.abilities().all()) out.add(abilityKey(a, ko)); }
                case "watch" -> { if (plugin.game().running()) { out.add("next"); plugin.game().alivePlayers().forEach(p -> out.add(p.getName())); } }
                case "ob", "give" -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                case "alist" -> out.add(ko ? "숨김" : "hide"); // 1.6.2
                case "revive" -> plugin.game().eliminatedOnline().forEach(p -> out.add(p.getName()));
                case "join" -> plugin.game().outsidersOnline().forEach(p -> out.add(p.getName()));
                case "preset" -> out.addAll(ko ? List.of("저장", "불러오기", "목록", "삭제") : List.of("save", "load", "list", "delete"));
                case "npc" -> out.addAll(ko ? List.of("소환", "갑옷", "제거", "목록") : List.of("spawn", "armor", "remove", "list"));
                case "stats" -> { out.add(ko ? "능력" : "ability"); Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName())); if (adm) { out.add(ko ? "초기화" : "reset"); out.add(ko ? "파일" : "file"); } }
                case "try" -> { out.add(ko ? "끄기" : "off"); for (Ability a : plugin.abilities().all()) out.add(abilityKey(a, ko)); }
                case "astats" -> statPages(out);
                default -> {}
            }
            return filter(out, args[1]);
        }
        if (c0.equals("npc") && plugin.npc() != null) {
            String ns = npcSub(args[1]);
            if (args.length == 3 && (ns.equals("armor") || ns.equals("remove"))) { out.add(ko ? "전체" : "all"); for (var n : plugin.npc().list()) out.add(n.name()); }
            else if (args.length == 4 && ns.equals("armor")) out.addAll(ko ? NPC_ARMOR.values() : NPC_ARMOR.keySet());
            else if (args.length == 4 && ns.equals("spawn")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            return filter(out, args[args.length - 1]);
        }
        if (args.length == 3 && c0.equals("quitsafe") && adm && norm(args[1]).equals("time")) return filter(new ArrayList<>(List.of("0", "30", "60", "120", "300")), args[2]); // 1.6.6
        if (args.length == 4 && c0.equals("stats") && a1.equals("file") && adm && (args[2].equalsIgnoreCase("max") || args[2].equals("최대"))) return filter(new ArrayList<>(List.of("100", "500", "1000", "5000")), args[3]); // 1.6.5
        if (args.length == 4 && c0.equals("stats") && a1.equals("ability")) { if (args[2].matches("\\d{1,4}")) out.addAll(ko ? SORT_KO : SORT_EN); else statPages(out); return filter(out, args[3]); } // 1.6.6
        boolean pos = r1.equals("pos") || args[1].equals("모서리") || args[1].equals("꼭짓점");
        if (args.length == 3) {
            switch (c0) {
                case "alist" -> { if (a1.equals("hide")) out.addAll(onoff); } // 1.6.2
                case "arena" -> {
                    if (pos) out.addAll(ko ? List.of("목록", "삭제", "초기화") : List.of("list", "remove", "clear"));
                    else if (a1.equals("load") || a1.equals("delete") || a1.equals("remove")) out.addAll(plugin.arena().savedNames());
                    else if (a1.equals("size")) out.addAll(List.of("100", "200", "300", "500"));
                    else if (a1.equals("reset") || a1.equals("auto")) out.add(conf);
                }
                case "regen" -> {
                    if (r1.equals("amount") || r1.equals("회복량")) out.addAll(List.of("1", "2", "4"));
                    else if (r1.equals("time") || r1.equals("간격") || r1.equals("interval")) out.addAll(List.of("1", "2", "2.5", "5"));
                }
                case "startpos" -> {
                    if (a1.equals("remove") || a1.equals("delete")) for (String x : StartPoints.raw(plugin.getConfig())) out.add(StartPoints.name(x)); // 1.6.1: 삭제 → delete 도
                    else if (a1.equals("clear") || a1.equals("reset")) out.add(conf);
                }
                case "border" -> {
                    String b1 = args[1].equals("축소시간") ? "time" : a1;
                    switch (b1) {
                        case "level" -> { out.addAll(onoff); for (int i = 1; i <= 10; i++) out.add(String.valueOf(i)); }
                        case "damage" -> out.addAll(List.of("0", "1", "2", "4"));
                        case "damagetime" -> out.addAll(List.of("0.5", "1", "1.5", "2", "3"));
                        case "wait" -> out.addAll(List.of("60", "120", "240", "300"));
                        case "time" -> out.addAll(List.of("30", "60", "90", "120"));
                        case "skiptp", "bar" -> out.addAll(onoff);
                        default -> {}
                    }
                }
                case "version", "delay", "sweep", "snowball", "weapon", "armor" -> { if (c0.equals("version")) out.addAll(onoff); }
                case "final" -> {
                    if (a1.equals("size")) out.addAll(List.of("40", "60", "100"));
                    else if (a1.equals("count")) out.addAll(List.of("0", "2", "3", "4"));
                    else if (a1.equals("reset")) out.add(conf);
                }
                case "ban", "unban" -> {
                    if (a1.equals("grade")) for (var gr : kr.yellowbear.yellowability.ability.Grade.values()) out.add(gr.name());
                    else if (c0.equals("unban") && a1.equals("all")) out.add(conf);
                }
                case "preset" -> { if (a1.equals("load") || a1.equals("delete") || a1.equals("save")) out.addAll(plugin.presets().names()); }
                case "stats" -> {
                    if (a1.equals("reset") && adm) { out.add(ko ? "전체" : "all"); out.addAll(plugin.records().names()); }
                    else if (a1.equals("ability")) { statPages(out); out.addAll(ko ? SORT_KO : SORT_EN); } // 1.6.6: 정렬
                    else if (a1.equals("file") && adm) out.addAll(ko ? List.of("켜기", "끄기", "최대") : List.of("on", "off", "max"));
                }
                case "scoreboard" -> { if (a1.equals("address")) out.add(ko ? "지우기" : "clear"); }
                case "team" -> {
                    switch (teamSub(args[1])) {
                        case "set" -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                        case "clear" -> { out.add(conf); for (UUID id : plugin.game().presets().keySet()) { String n = Bukkit.getOfflinePlayer(id).getName(); if (n != null) out.add(n); } }
                        case "size" -> out.addAll(List.of("2", "3", "4"));
                        case "count" -> out.addAll(ko ? List.of("자동", "2", "3", "4") : List.of("auto", "2", "3", "4"));
                        case "default" -> out.addAll(onoff);
                        default -> {}
                    }
                }
                case "give" -> { for (Ability a : plugin.abilities().all()) out.add(abilityKey(a, ko)); }
                case "info" -> {
                    kr.yellowbear.yellowability.ability.Grade gr = null;
                    for (var x : kr.yellowbear.yellowability.ability.Grade.values()) if (x.name().equalsIgnoreCase(args[1])) gr = x;
                    if (gr != null) {
                        List<Ability> l = new ArrayList<>();
                        for (Ability a : plugin.abilities().byGrade()) if (a.grade == gr) l.add(a);
                        if (s instanceof Player) for (int i = 1; i <= Math.max(1, (l.size() + 9) / 10); i++) out.add(String.valueOf(i));
                        for (Ability a : l) out.add(abilityKey(a, ko));
                    }
                }
                default -> {}
            }
            return filter(out, args[2]);
        }
        if (args.length == 4) {
            if (c0.equals("team") && teamSub(args[1]).equals("set")) out.addAll(GameManager.defaultTeamNames());
            else if (c0.equals("arena") && pos) {
                String p2 = norm(args[2]);
                if (p2.equals("remove") || p2.equals("delete")) for (int i = 1; i <= plugin.arena().vertexList().size(); i++) out.add(String.valueOf(i));
                else if (p2.equals("clear") || p2.equals("reset")) out.add(conf);
            }
            else if (c0.equals("stats") && a1.equals("reset") && adm) out.add(conf);
        }
        if (args.length >= 4 && c0.equals("preset") && a1.equals("delete")) out.add(conf);
        return filter(out, args[args.length - 1]);
    }

    /** 1.6.1: team 의 둘째 칸 (인원 = size, 개수 = count, 나머지는 norm) */
    private static String teamSub(String raw) {
        String r = raw.toLowerCase(Locale.ROOT);
        if (r.equals("size") || r.equals("인원") || r.equals("팀인원")) return "size";
        if (r.equals("count") || r.equals("개수") || r.equals("팀개수")) return "count";
        String v = norm(raw);
        if (v.equals("reset") || v.equals("remove") || v.equals("delete")) return "clear";
        return v;
    }

    private static String abilityKey(Ability a, boolean ko) { return ko ? org.bukkit.ChatColor.stripColor(a.name()).replace(" ", "") : a.id; }

    private void statPages(List<String> out) {
        int n = Math.max(1, (plugin.records().abilityStats().size() + 9) / 10);
        for (int i = 1; i <= n; i++) out.add(String.valueOf(i));
    }

    private static List<String> filter(List<String> out, String cur) {
        String c = cur.toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(c));
        return out;
    }
}
