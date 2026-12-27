package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.potion.PotionEffect;

import java.util.*;

/** 능력 목록, 플레이어별 능력, 쿨타임 관리 */
public class AbilityManager {
    private final YellowAbility plugin;
    private final Map<String, Ability> registry = new LinkedHashMap<>();
    private final Map<UUID, Ability> assigned = new HashMap<>();
    private final Map<UUID, Long> readyAt = new HashMap<>();
    private final Map<UUID, Long> activeUntil = new HashMap<>(); // 지속 기술이 끝나는 때 (스코어보드)
    private final Map<UUID, Long> goldReady = new HashMap<>(), goldUntil = new HashMap<>(); // 1.3.2: 금괴 기술 쿨타임·지속 (철괴와 따로)

    /** 남은 쿨타임 (초, 올림) */
    /** 1.2.0: 남은 쿨타임을 frac 만큼 줄임 (0.8 = 80% 감소) */
    public void cutCooldown(Player p, double frac) {
        Long r = readyAt.get(p.getUniqueId()); long now = System.currentTimeMillis();
        if (r == null || r <= now) return;
        long n = now + Math.round((r - now) * (1 - frac));
        readyAt.put(p.getUniqueId(), n);
        counts.moveReady(p.getUniqueId(), n);
    }

    /** 1.6.0: 쿨타임을 sec 초 늘림 (쿨타임이 없었으면 지금부터 sec 초). 음수면 줄임 */
    public void addCooldown(Player p, double sec) {
        long now = System.currentTimeMillis();
        Long r = readyAt.get(p.getUniqueId());
        long base = r == null || r < now ? now : r;
        if (sec < 0 && base == now) return;
        long n = Math.max(now, base + Math.round(sec * 1000));
        readyAt.put(p.getUniqueId(), n);
        counts.moveReady(p.getUniqueId(), n);
    }

    /** 1.6.0: 쿨타임을 처음부터 다시 (시간 도둑) */
    public void restartCooldown(Player p) {
        Ability a = of(p);
        if (a == null || a.cooldown <= 0) return;
        long n = System.currentTimeMillis() + a.cooldown * 1000L;
        readyAt.put(p.getUniqueId(), n);
        counts.moveReady(p.getUniqueId(), n);
    }

    /** 1.6.4: 철괴·금괴 쿨타임을 바로 끝냄 (/ya try). 쿨타임이 없으면 아무것도 안 함 */
    public void resetCooldown(Player p) {
        UUID id = p.getUniqueId(); long now = System.currentTimeMillis();
        Long r = readyAt.get(id), g = goldReady.get(id);
        if (g != null && g > now) { goldReady.remove(id); counts.moveGoldReady(id, now); } // 1.6.5: 금괴 쪽 안내(3초 전·다시 사용 가능)도 같이 끝냄
        if (r != null && r > now) { readyAt.remove(id); counts.moveReady(id, now); }
    }

    /** 1.6.0: 쿨타임이 끝나는 때를 정함 (도플갱어). at 이 지금보다 앞이면 쿨타임 없음 */
    public void setReady(Player p, long at) {
        if (at <= System.currentTimeMillis()) { readyAt.remove(p.getUniqueId()); counts.moveReady(p.getUniqueId(), System.currentTimeMillis()); return; }
        readyAt.put(p.getUniqueId(), at);
        counts.moveReady(p.getUniqueId(), at);
    }

    public long cooldownLeft(Player p) { Long r = readyAt.get(p.getUniqueId()); long l = r == null ? 0 : r - System.currentTimeMillis(); return l > 0 ? (l + 999) / 1000 : 0; }

    /** 남은 지속시간 (초, 올림) */
    /** 1.3.2: 금괴 기술 남은 쿨타임·지속시간 (초, 올림) */
    public long goldCooldownLeft(Player p) { Long r = goldReady.get(p.getUniqueId()); long l = r == null ? 0 : r - System.currentTimeMillis(); return l > 0 ? (l + 999) / 1000 : 0; }
    public long goldDurationLeft(Player p) { Long r = goldUntil.get(p.getUniqueId()); long l = r == null ? 0 : r - System.currentTimeMillis(); return l > 0 ? (l + 999) / 1000 : 0; }

    public long durationLeft(Player p) { Long r = activeUntil.get(p.getUniqueId()); long l = r == null ? 0 : r - System.currentTimeMillis(); return l > 0 ? (l + 999) / 1000 : 0; }
    private final Map<UUID, Long> lastTrigger = new HashMap<>();
    private final Map<UUID, Long> usedAt = new HashMap<>(); // 마지막으로 기술이 나간 때

    private final Countdown counts;

    public AbilityManager(YellowAbility plugin) {
        this.plugin = plugin;
        counts = new Countdown(plugin);
        registerAll();
        migrateIds(); // 1.3.0
    }

    /** 새 능력은 여기에 한 줄 추가 */
    private void registerAll() {
        register(new Thunder());
        register(new Uppercut());
        register(new Shade());
        register(new Gale());
        register(new IronWall());
        register(new Vampire());
        register(new GravityField());
        register(new TimeStop());
        register(new Judge());
        register(new Wrath());
        register(new Phoenix());
        register(new BlackHole());
        register(new DimensionLeap());
        register(new StormEye());
        register(new IceBind());
        register(new Berserker());
        register(new Sniper());
        register(new Quake());
        register(new Assassin());
        register(new GuardianAngel());
        register(new Colossus());
        register(new Lumberjack()); // 1.3.3
        register(new Herobrine()); register(new Trader()); register(new SnowGolem()); // 1.4.0
        register(new Painless()); // 1.4.1
        register(new EnderDragon()); register(new Warden()); register(new Wither()); register(new Enderman()); register(new Ghast()); // 1.5.0
        register(new Blaze()); register(new WitherSkeleton()); register(new Skeleton()); register(new Creeper()); register(new Witch());
        register(new Piglin()); register(new Zombie()); register(new Slime());
        register(new Bomber());
        register(new Reflector());
        register(new Reaper());
        register(new Archer());
        register(new Healer());
        register(new Maul());
        register(new WebSpider());
        register(new Absorber());
        register(new ArrowRain());
        register(new Gambler());
        register(new Miner());
        register(new HighLeap());
        register(new ThornSkin());
        register(new Smoke());
        register(new Frost());
        register(new Ram());
        register(new Runner());
        register(new Glutton());
        register(new Swimmer());
        register(new StoneThrower());
        register(new LuckyOne());
        register(new Feather());
        register(new FirstAid());
        register(new Swapper());
        register(new Disarmer());
        register(new Rewinder());
        register(new FateBond());
        register(new Landmine());
        register(new RallyFlag());
        register(new FireWall());
        register(new Whirlwind());
        register(new Finisher());
        register(new Silencer());
        register(new Decoy());
        register(new Hunter());
        register(new HomingArrow());
        register(new BlastArrow());
        register(new ChainArrow());
        register(new LastWord());
        register(new Instinct());
        register(new Sunlight());
        register(new Tracker());
        register(new CloudStep());
        register(new Cleanser());
        register(new WarpArrow());
        register(new BlindArrow());
        register(new Combo());
        register(new Payback());
        register(new WolfFriends());
        register(new BeeSwarm());
        register(new LittleTurret());
        register(new ArrowGuard());
        register(new FireTrail());
        register(new Dizzy());
        register(new Wisp());
        register(new FallingStar());
        register(new Resting());
        register(new LastBell());
        register(new Zeus());
        register(new Hera());
        register(new Poseidon());
        register(new Demeter());
        register(new Athena());
        register(new Apollo());
        register(new Artemis());
        register(new Ares());
        register(new Aphrodite());
        register(new Hermes());
        register(new Hephaestus());
        register(new Dionysus());
        register(new Dwarf()); // 1.1.0
        register(new RandomCrime()); // 1.1.0
        // 1.3.2: 뱀파이어(vampnight)는 흡혈귀(vampire)로 합침
        register(new MasterYi()); // 1.2.0
        register(new Yasuo()); // 1.2.0
        register(new kr.yellowbear.yellowability.ability.Jax()); // 1.3.0
        register(new kr.yellowbear.yellowability.ability.Shotgun()); // 1.3.0
        register(new kr.yellowbear.yellowability.ability.Summoner()); // 1.3.0
        register(new kr.yellowbear.yellowability.ability.Flash()); // 1.3.0
        addedIn = "1.6.0"; // 1.6.0: 여기서부터 1.6.0에 들어온 능력 (다음 버전에서 새 능력을 넣으면 그 앞에 이 줄만 하나 더)
        // 1.6.0 GOD
        register(new Odin()); register(new Ra()); register(new Hades()); register(new Wukong()); register(new Yama());
        register(new Ragnarok()); register(new Anubis()); register(new GravityLord()); register(new Jormungandr()); register(new Kali());
        register(new Nyx()); register(new Thanatos()); register(new Nidhogg()); register(new Hel()); register(new Tezcatlipoca());
        register(new Nuke()); register(new SavePoint()); register(new BloodMoon()); register(new Libra()); register(new Apep());
        // 1.6.0 L
        register(new Thor()); register(new Loki()); register(new Gumiho()); register(new Baekho()); register(new Susanoo());
        register(new Medusa()); register(new Sphinx()); register(new GiantHand()); register(new Overclock()); register(new Achilles());
        register(new Siren()); register(new Hypnos()); register(new Nemesis()); register(new Merlin()); register(new Cuchulainn());
        register(new Genie()); register(new Jeoseung()); register(new Imugi()); register(new Arthur()); register(new Freyja());
        register(new Hydra()); register(new Faust()); register(new Einherjar()); register(new Baldur()); register(new Quetzalcoatl());
        // 1.6.0 SS
        register(new Midas()); register(new Horus()); register(new Heimdall()); register(new Tyr()); register(new Osiris());
        register(new TimeThief()); register(new Valkyrie()); register(new Cinderella()); register(new Zhuge()); register(new Orochi());
        register(new Nike()); register(new GiantSlayer()); register(new Puppeteer()); register(new LavaField()); register(new GlassCannon());
        register(new BountyHunter()); register(new Immunity()); register(new CursedBlade()); register(new Perseus()); register(new Atlas());
        register(new Janus()); register(new Helios()); register(new Inversion()); register(new Stasis()); register(new Possession());
        // 1.6.0 S
        register(new TimeBomb()); register(new Dokkaebi()); register(new Bulgasari()); register(new Anchor()); register(new PlagueDoctor());
        register(new Ghost()); register(new Dullahan()); register(new Beowulf()); register(new Banshee()); register(new Cheoyong());
        register(new CorpseExplosion()); register(new Spy()); register(new Lubu()); register(new Sisyphus()); register(new ChainLightning());
        register(new Guillotine()); register(new Ishtar()); register(new Troll()); register(new Talos()); register(new Ullr());
        register(new GrappleHook()); register(new Tengu()); register(new Oni()); register(new Minotaur()); register(new Griffin());
        register(new Garuda()); register(new Leech()); register(new Pitfall()); register(new Grudge()); register(new Heracles());
        register(new Nuwa()); register(new Shiva()); register(new Surtr()); register(new Fenrir()); register(new Prometheus());
        // 1.6.0 A
        register(new Sansin()); register(new Swamp()); register(new Avenger()); register(new Jangsanbeom()); register(new Jester());
        register(new Portal()); register(new Rampart()); register(new Werewolf()); register(new RobinHood()); register(new Eodeuksini());
        register(new Geuseundae()); register(new Jekyll()); register(new Gargoyle()); register(new Chimera()); register(new Chameleon());
        register(new Momentum()); register(new ScoutArrow()); register(new Stimpack()); register(new Manticore()); register(new Mimic());
        register(new Gremlin()); register(new Ghoul()); register(new DualWield()); register(new LateBloomer()); register(new Decay());
        register(new Magnet()); register(new ThunderStep()); register(new SwordThrow()); register(new WeaponSwap()); register(new Kraken());
        register(new Gilgamesh()); register(new Seth()); register(new Cerberus()); register(new Hecate()); register(new Sekhmet());
        // 1.6.0 B
        register(new Jiangshi()); register(new Sentinel()); register(new Molt()); register(new Shuriken()); register(new ShieldBearer());
        register(new Drummer()); register(new IceRink()); register(new StaticCharge()); register(new Turtle()); register(new Echo());
        register(new Balloon()); register(new Ungnyeo()); register(new Pinocchio()); register(new Persephone()); register(new Theseus());
        register(new Changgwi()); register(new Mulgwisin()); register(new Ojakgyo()); register(new JackOLantern()); register(new Alibaba());
        register(new Banana()); register(new Roll()); register(new Flashbang()); register(new Tantalus()); register(new Leprechaun());
        register(new Piercing()); register(new BloodBurst()); register(new Hourglass()); register(new Ignite()); register(new Pandora());
        register(new Moirai()); register(new Asura()); register(new FirstStrike()); register(new Warmup()); register(new Nolbu());
        // 1.6.0 C
        register(new Candle()); register(new Footprints()); register(new Smith()); register(new PiggyBank()); register(new Miser());
        register(new Bait()); register(new Peek()); register(new Tiptoe()); register(new EarlyBird()); register(new Riposte());
        register(new LightningRod()); register(new Roster()); register(new Dalgyal()); register(new Kappa()); register(new FryingPan());
        register(new Centaur()); register(new Bastet()); register(new Ladder()); register(new Grit()); register(new Insomnia());
        register(new GasMask()); register(new Shover()); register(new Taunt()); register(new QuickHand()); register(new Meditation());
        // 1.6.0 추가 33
        register(new JadeEmperor()); register(new Foresight()); register(new ParallelWorld());
        register(new Dangun()); register(new Hyeonmu()); register(new Doppelganger()); register(new DecisiveBlow());
        register(new Daedalus()); register(new Voodoo()); register(new RedLight()); register(new Icarus()); register(new Samjogo());
        register(new Installment()); register(new Pinball()); register(new Jangseung()); register(new Jumong()); register(new Basilisk()); register(new ShrinkRay());
        register(new Yutnori()); register(new Kangtaegong()); register(new Metronome()); register(new Clockwork()); register(new MoonLady()); register(new LoanShark());
        register(new ShepherdBoy()); register(new Exorcist()); register(new RubberBand()); register(new AstralBody()); register(new Heungbu());
        register(new Umbrella()); register(new TimeCapsule()); register(new MoonRabbit()); register(new Salamander());
    }

    private void register(Ability a) { a.since = addedIn; registry.put(a.id, a); }

    /** 1.6.0: 지금 등록하는 능력이 들어온 버전 (빈 값 = 1.5.0까지의 능력) */
    private String addedIn = "";

    /** 1.6.0: 가장 최근에 능력이 들어온 버전. GUI 능력 목록에서 이 버전 능력 이름 앞에 (New) */
    public String newestVersion() {
        String best = "";
        for (Ability a : registry.values()) if (newer(a.since, best)) best = a.since;
        return best;
    }
    private static boolean newer(String a, String b) {
        if (a.isEmpty()) return false; if (b.isEmpty()) return true;
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) { int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0; if (p != q) return p > q; }
        return false;
    }
    /** 1.6.0: 가장 최근 버전에 들어온 능력인지 */
    public boolean isNew(Ability a) { return !a.since.isEmpty() && a.since.equals(newestVersion()); }

    /**
     * 1.4.0: 옛 이름 → 지금 id. 저장 파일(config·기록)에 남은 옛 이름을 한 번 옮길 때만 씀.
     * 명령어·자동 완성·GUI 에서는 옛 이름을 인식하지 않음 (지금 한글 이름과 지금 영어 id 만)
     */
    public static final Map<String, String> RENAMED = Map.ofEntries(Map.entry("earthfist", "irongolem"), Map.entry("uppercut", "irongolem"), Map.entry("star", "meteorite"), Map.entry("timestop", "chronos"), Map.entry("vampnight", "vampire"), Map.entry("bond", "fatebond"), Map.entry("combo", "boxer"), Map.entry("decoy", "scarecrow"), Map.entry("dimension", "dimensionleap"), Map.entry("feather", "lightweight"), Map.entry("freeze", "icequeen"), Map.entry("gravity", "whitehole"), Map.entry("guardian", "guardianangel"), Map.entry("homing", "homingarrow"), Map.entry("hunter", "huntersmark"), Map.entry("lastbell", "doomsdaybell"), Map.entry("lastword", "selfdestruct"), Map.entry("payback", "companion"), Map.entry("quake", "earthquake"), Map.entry("rally", "healingflag"), Map.entry("resting", "breathingexercise"), Map.entry("shade", "stealth"), Map.entry("smoke", "smokescreen"), Map.entry("stone", "stonethrow"), Map.entry("sunlight", "photosynthesis"), Map.entry("thunder", "thunderemperor"), Map.entry("tracker", "pathfinder"), Map.entry("turret", "miniturret"), Map.entry("whirl", "swordsman"), Map.entry("wolves", "wolffriends"));
    /** 옛 한글 이름 (금지 목록에 한글로 적힌 것 옮기기용) */
    private static final Map<String, String> OLD_KO = Map.ofEntries(Map.entry("대지주먹", "irongolem"), Map.entry("어퍼컷", "irongolem"), Map.entry("메테오", "meteorite"), Map.entry("시간정지", "chronos"), Map.entry("뱀파이어", "vampire"), Map.entry("흡혈", "vampire"), Map.entry("따라가는화살", "homingarrow"), Map.entry("눈가림화살", "blindarrow"), Map.entry("빙결", "icequeen"));
    /** 저장 파일의 이름 버전. 이 값이 되면 다시 옮기지 않음 (옛 이름이 다른 능력의 새 이름과 같아도 두 번 옮겨지지 않게) */
    public static final int NAME_VERSION = 160;
    /** 1.6.0: 예전 버전에서 다른 능력이 쓰던 id 를 새 능력이 다시 씀 (swamp = 1.1.0까지 늪, tracker = 1.3.x까지 추적자→길잡이). 1.6.0 이 처음 켜질 때 옛 설정·기록을 새 능력과 섞이지 않게 떼어 냄 */
    public static final List<String> REUSED = List.of("swamp", "tracker");
    /** 1.6.1: 위 옛 능력의 한글 이름 */
    public static final List<String> REUSED_KO = List.of("늪", "추적자");

    /** 옛 이름이면 지금 id, 아니면 그대로 */
    public static String renamed(String s) {
        String k = s.toLowerCase(Locale.ROOT), n = RENAMED.get(k);
        if (n == null) n = OLD_KO.get(s.replace(" ", ""));
        return n == null ? s : n;
    }

    /** 1.3.0: config 의 능력끄기·능력표시이름에 남은 옛 id 를 새 id 로 옮김 */
    public void migrateIds() {
        var c = plugin.getConfig();
        int ver = c.contains("이름버전", true) ? c.getInt("이름버전", 0) : 0;
        if (ver >= NAME_VERSION) return; // 1.4.0: 한 번만
        backup("config.yml");
        boolean changed = true;
        c.set("이름버전", NAME_VERSION);
        if (ver >= 140) { reuse160(c); plugin.saveConfig(); return; } // 1.6.0: 1.4.0 옮기기는 이미 끝남
        // 1.6.1: 옛 이름 옮기기(tracker → pathfinder 등)를 먼저 하고, 남은 옛 swamp·tracker 를 그다음에 뗌
        List<String> off = c.getStringList("능력끄기"), now = new ArrayList<>();
        for (String s : off) { String n = "추적자".equals(s.replace(" ", "")) ? "pathfinder" : renamed(s); if (!now.contains(n)) now.add(n); } // 1.3.x 의 추적자 = 지금 길잡이
        if (!now.equals(off)) { c.set("능력끄기", now); changed = true; }
        for (Map.Entry<String, String> e : RENAMED.entrySet()) {
            String from = "능력표시이름." + e.getKey(), to = "능력표시이름." + e.getValue();
            if (!c.contains(from, true)) continue;
            String v = c.getString(from, "");
            c.set(from, null);
            if (v != null && !v.isBlank() && c.getString(to, "").isBlank()) c.set(to, v);
            else if (!c.contains(to, true)) c.set(to, "");
            changed = true;
        }
        reuse160(c);
        if (changed) plugin.saveConfig();
    }

    /** 1.6.0: 옛 swamp·tracker 의 금지·표시 이름을 새 늪·추적자에 쓰지 않음 */
    private static void reuse160(org.bukkit.configuration.file.FileConfiguration c) {
        List<String> off = new ArrayList<>(c.getStringList("능력끄기"));
        // 1.6.1: 옛 한글 이름(늪 = 1.1.0까지의 늪, 추적자 = 1.3.x 의 추적자)도 뗌
        if (off.removeIf(s -> REUSED.contains(s.toLowerCase(Locale.ROOT)) || REUSED_KO.contains(s.replace(" ", "")))) c.set("능력끄기", off);
        for (String id : REUSED) if (c.contains("능력표시이름." + id, true)) c.set("능력표시이름." + id, "");
    }

    /** 1.4.0: 이름을 옮기기 전에 파일 사본을 원본_수정전/이름변경전 에 남김 (이미 있으면 그대로) */
    public static void backup(String name) {
        try {
            java.io.File dir = YellowAbility.get().getDataFolder(), src = new java.io.File(dir, name), to = new java.io.File(dir, "원본_수정전/이름변경전/" + name);
            if (!src.isFile() || to.exists()) return;
            to.getParentFile().mkdirs();
            java.nio.file.Files.copy(src.toPath(), to.toPath());
        } catch (Exception e) { YellowAbility.get().getLogger().warning("사본을 남기지 못했어요: " + name + " (" + e.getMessage() + ")"); }
    } // 1.2.1: 메테오 → 운석, 시간 정지 → 크로노스

    public Collection<Ability> all() { return registry.values(); }

    /** 등급 높은 순 */
    public List<Ability> byGrade() {
        List<Ability> l = new ArrayList<>(registry.values());
        l.sort(Comparator.comparing(a -> a.grade));
        return l;
    }

    /** 설정의 능력끄기에 들어 있는지 (옛 id 도 인식) */
    public boolean isOff(Ability a) {
        for (String s : plugin.getConfig().getStringList("능력끄기")) if (find(s) == a) return true;
        return false;
    }

    /** 1.2.1: 금지 목록 (능력끄기, id 로 정리해 저장) */
    public List<Ability> banned() { List<Ability> l = new ArrayList<>(); for (Ability b : byGrade()) if (isOff(b)) l.add(b); return l; }

    /** 1.2.1: 금지·허용. 돌려준 값 false = 이미 그 상태 */
    public boolean setBanned(Ability a, boolean ban) {
        if (isOff(a) == ban) return false;
        List<String> ids = new ArrayList<>();
        for (Ability b : banned()) if (b != a) ids.add(b.id);
        if (ban) ids.add(a.id);
        plugin.getConfig().set("능력끄기", ids); plugin.saveConfig();
        return true;
    }

    /** 1.2.1: 모두 허용. 돌려준 값 = 허용한 수 */
    public int unbanAll() { int n = banned().size(); plugin.getConfig().set("능력끄기", new ArrayList<String>()); plugin.saveConfig(); return n; }

    /** 설정의 능력끄기 목록을 뺀, 추첨에 쓰는 능력 */
    public List<Ability> enabled() {
        List<Ability> l = new ArrayList<>();
        for (Ability a : registry.values()) if (!isOff(a)) l.add(a);
        return l;
    }

    /** id·표시 이름·기본 이름으로 찾기 (표시 이름이 기본 이름보다 먼저) */
    public Ability find(String key) {
        Ability a = registry.get(key.toLowerCase(Locale.ROOT));
        if (a != null) return a;
        String k = key.replace(" ", "");
        for (Ability b : registry.values()) if (org.bukkit.ChatColor.stripColor(b.name()).replace(" ", "").equalsIgnoreCase(k)) return b;
        for (Ability b : registry.values()) if (b.name.replace(" ", "").equals(k)) return b;
        return null; // 1.4.0: 옛 이름은 인식하지 않음
    }

    public Ability of(Player p) { return assigned.get(p.getUniqueId()); }
    /** 기술로 쓰는 능력 (흡수: 가져온 액티브) */
    /** 이 능력을 가졌는지 (원래 능력 또는 흡수한 능력) */
    public boolean has(Player p, Ability a) { Ability o = of(p); return o == a || (o instanceof kr.yellowbear.yellowability.ability.Absorber ab && ab.owns(p, a)) || (o instanceof kr.yellowbear.yellowability.ability.Doppelganger dg && dg.owns(p, a)); }
    public Ability skillOf(Player p) { Ability a = of(p); return a == null ? null : a.activeFor(p); }

    /** 지금 능력을 가진 모든 플레이어 */
    public Map<UUID, Ability> owners() { return Collections.unmodifiableMap(assigned); }

    public void assign(Player p, Ability a) {
        Ability old = assigned.put(p.getUniqueId(), a);
        if (old != null) old.cleanup(p);
        if (!plugin.game().drawing()) a.onGain(p); // 추첨 중에는 몸 크기 등으로 능력이 드러나지 않게, 준비 단계에서 적용
        readyAt.remove(p.getUniqueId()); activeUntil.remove(p.getUniqueId()); goldReady.remove(p.getUniqueId()); goldUntil.remove(p.getUniqueId()); // 1.3.1: 지난 능력의 지속시간이 남아 보이던 것
        silenced.remove(p.getUniqueId());
        pacified.remove(p.getUniqueId());
        counts.stop(p.getUniqueId());
    }

    /** 1.3.1: 접속이 끊긴 채 탈락한 사람의 능력을 지움 (다시 들어와 관전할 때 능력 효과가 붙지 않게) */
    public void clearOffline(UUID id) {
        Ability old = assigned.remove(id);
        if (old != null) { lost.put(id, old); old.forgetOffline(id); } // 1.6.8: 만든 것도 치움
        readyAt.remove(id); activeUntil.remove(id); goldReady.remove(id); goldUntil.remove(id);
        silenced.remove(id); pacified.remove(id);
        counts.stop(id);
    }

    /** 방금 능력을 잃은 플레이어의 원래 능력 (탈락 직후 흡수용) */
    private final Map<java.util.UUID, Ability> lost = new HashMap<>();
    public Ability lastOf(Player p) { Ability a = of(p); return a != null ? a : lost.get(p.getUniqueId()); }

    public void clear(Player p) {
        Ability old = assigned.remove(p.getUniqueId());
        if (old != null) lost.put(p.getUniqueId(), old);
        if (old != null) old.cleanup(p);
        readyAt.remove(p.getUniqueId()); activeUntil.remove(p.getUniqueId()); goldReady.remove(p.getUniqueId()); goldUntil.remove(p.getUniqueId());
        silenced.remove(p.getUniqueId());
        pacified.remove(p.getUniqueId());
        counts.stop(p.getUniqueId());
    }

    /** 접속·부활했을 때: 남은 속성을 지우고, 지금 가진 능력의 속성만 다시 적용 */
    public void refresh(Player p) {
        Attrs.strip(p);
        Ability a = of(p);
        if (a != null && !plugin.game().drawing()) a.onGain(p);
        kr.yellowbear.yellowability.ability.Fx.reapply(p); // 1.6.0: 다른 능력이 건 경기 동안 속성
        plugin.game().attackDelay(p); // 1.6.0: strip 이 공격 딜레이 없음(old_combat)까지 지워서 다시 걸어 줌 (도플갱어 복귀 뒤 딜레이가 생기던 문제)
    }

    public void clearAll() {
        kr.yellowbear.yellowability.ability.Fx.clearAll(); // 1.6.0
        kr.yellowbear.yellowability.ability.TimeLock.freeAll(); kr.yellowbear.yellowability.ability.MeteorFire.clearAll(); kr.yellowbear.yellowability.ability.TideWater.clearAll();
        lost.clear();
        for (UUID id : new ArrayList<>(assigned.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Ability a = assigned.remove(id);
            if (p != null) a.cleanup(p);
            else a.forgetOffline(id); // 1.6.8
        }
        readyAt.clear(); activeUntil.clear(); goldReady.clear(); goldUntil.clear();
        silenced.clear();
        pacified.clear();
        counts.clear();
    }

    /** 2틱마다: 쿨타임·지속시간 카운트 */
    public void tick() { counts.tick(); }

    private long sec;

    /** 1초마다: 상시 효과를 다시 걸고 능력의 onSecond 실행 */
    public void second() {
        sec++;
        for (Map.Entry<UUID, Ability> e : new ArrayList<>(assigned.entrySet())) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || p.isDead() || !plugin.game().passiveOn(p)) continue;
            Ability a = e.getValue();
            // 서버가 갑자기 꺼져도 오래 남지 않게 30초짜리를 계속 이어 붙임
            a.constantFor(p).forEach((type, level) -> {
                PotionEffect now = p.getPotionEffect(type);
                if (now == null || now.getAmplifier() < level - 1 || (now.getAmplifier() == level - 1 && now.getDuration() < 400))
                    p.addPotionEffect(new PotionEffect(type, 600, level - 1, true, false, true));
            });
            a.onSecond(p, sec);
        }
    }

    private final Map<UUID, Long> silenced = new HashMap<>();
    /** sec 초 동안 기술을 못 쓰게 (패시브는 그대로) */
    /** 침묵 중인지 */
    public boolean muted(Player p) { return silenced.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    public void silence(Player p, double sec) { if (sec <= 0) silenced.remove(p.getUniqueId()); else silenced.merge(p.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000), Math::max); } // 1.6.5: 더 짧은 봉인이 긴 봉인을 덮지 않음 (세이렌이 침묵을 줄이던 것)

    private final Map<UUID, Long> pacified = new HashMap<>();
    /** sec 초 동안 공격을 못 하게 (매혹) */
    public void pacify(Player p, double sec) { pacified.put(p.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000)); }
    public boolean pacified(Player p) { return pacified.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** 활 발사 발동 */
    public void tryBow(Player p, EntityShootBowEvent e) {
        Ability a0 = of(p);
        if (a0 == null || !plugin.game().passiveOn(p)) return;
        a0.onShoot(p, e);
        Ability a = a0.activeFor(p);
        if (a != null && a.trigger == Trigger.BOW_SHOOT && plugin.game().canUseAbility(p)) fire(p, a, () -> a.useBow(p, e));
    }

    /** 발동 시도. 조건(아이템·방식·쿨타임·게임 상태)을 모두 확인 */
    public void tryUse(Player p, Trigger how, LivingEntity target, EntityDamageByEntityEvent hit) {
        Ability a = skillOf(p);
        if (a == null) return;
        if (!a.usesItem(p.getInventory().getItemInMainHand().getType())) return;
        Trigger second = a.secondTrigger(); // 1.5.0: 철괴 좌·우클릭 두 기술의 쿨타임을 따로 (철 골렘·거미)
        boolean gold = a.hasGold() && (second != null ? how == second || (second == Trigger.LEFT_CLICK && how == Trigger.HIT)
                : p.getInventory().getItemInMainHand().getType() == org.bukkit.Material.GOLD_INGOT); // 1.3.3: 금괴 기술은 금괴 우클릭만 (철괴 발동 방식과 상관없이)
        boolean match = gold ? second != null || how == Trigger.RIGHT_CLICK : a.triggers(how);
        if (!match) return;
        if (!plugin.game().canUseAbility(p) || kr.yellowbear.yellowability.ability.TimeLock.locked(p)) return;

        long now = System.currentTimeMillis();
        Long last = lastTrigger.get(p.getUniqueId());
        if (last != null && now - last < 150) return; // 같은 클릭이 두 번 들어오는 것 방지
        lastTrigger.put(p.getUniqueId(), now);

        kr.yellowbear.yellowability.ability.Ability.usedBy(how);
        if (gold) { // 1.3.2: 금괴 기술은 금괴 우클릭, 쿨타임 따로
            fireGold(p, a);
            lastTrigger.put(p.getUniqueId(), System.currentTimeMillis());
            return;
        }
        fire(p, a, () -> a.use(p, target, hit));
        lastTrigger.put(p.getUniqueId(), System.currentTimeMillis()); // 순간이동처럼 오래 걸린 기술 뒤에 같은 클릭이 또 처리되지 않게
    }

    /** 1.3.2: 금괴 기술 (쿨타임·지속시간을 철괴 기술과 따로 셈) */
    private void fireGold(Player p, Ability a) {
        long now = System.currentTimeMillis();
        long mute = silenced.getOrDefault(p.getUniqueId(), 0L);
        if (mute > now) { Msg.bar(p, "§5침묵 중이에요. " + (int) Math.ceil((mute - now) / 1000.0) + "초 남음"); return; }
        Long ready = goldReady.get(p.getUniqueId());
        if (ready != null && ready > now) {
            if (now - usedAt.getOrDefault(p.getUniqueId(), 0L) < 700) return;
            Msg.bar(p, "§c[" + a.secondLabel() + "] 쿨타임 " + (int) Math.ceil((ready - now) / 1000.0) + "초 남음");
            return;
        }
        if (!a.useGold(p)) return;
        goldReady.put(p.getUniqueId(), now + a.goldCooldown() * 1000L);
        if (a.goldDuration() > 0) goldUntil.put(p.getUniqueId(), now + a.goldDuration() * 1000L);
        usedAt.put(p.getUniqueId(), System.currentTimeMillis());
        Msg.bar(p, "§b" + a.name() + " §6[" + a.secondLabel() + "] §f사용! §7(쿨타임 " + a.goldCooldown() + "초)");
        counts.startGold(p, a, now);
        kr.yellowbear.yellowability.ability.Ability.announceUse(p, a);
    }

    /** 쿨타임을 확인하고 기술 실행 */
    private void fire(Player p, Ability a, java.util.function.BooleanSupplier skill) {
        long now = System.currentTimeMillis();
        long mute = silenced.getOrDefault(p.getUniqueId(), 0L);
        if (mute > now) { Msg.bar(p, "§5침묵 중이에요. " + (int) Math.ceil((mute - now) / 1000.0) + "초 남음"); return; }
        if (a.recast(p)) { usedAt.put(p.getUniqueId(), System.currentTimeMillis()); return; } // 1.6.0: 지속 중 다시 우클릭 (세이브 포인트·포탈·테세우스)
        Long ready = readyAt.get(p.getUniqueId());
        if (ready != null && ready > now) {
            if (now - usedAt.getOrDefault(p.getUniqueId(), 0L) < 700) return; // 버튼을 누르고 있을 때 '사용!' 표시가 바로 덮이지 않게
            Msg.bar(p, "§c쿨타임 " + (int) Math.ceil((ready - now) / 1000.0) + "초 남음");
            return;
        }
        if (!skill.getAsBoolean()) return;
        readyAt.put(p.getUniqueId(), now + a.cooldown * 1000L);
        if (a.duration() > 0) activeUntil.put(p.getUniqueId(), now + a.duration() * 1000L);
        usedAt.put(p.getUniqueId(), System.currentTimeMillis());
        Msg.bar(p, "§b" + a.name() + " §f사용! §7(쿨타임 " + a.cooldown + "초)");
        counts.start(p, a, now);
        kr.yellowbear.yellowability.ability.Ability.announceUse(p, a); // 1.6.0: 헤임달
    }
}
