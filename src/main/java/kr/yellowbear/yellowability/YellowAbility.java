package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/** YellowAbility: 자작 능력자 서바이벌 (Spigot API 1.21.1, Paper 에서도 동작) */
public final class YellowAbility extends JavaPlugin {
    private static YellowAbility instance;
    private AbilityManager abilities;
    private GameManager game;
    private ArenaManager arena;
    private RestoreManager restore;
    private RecordManager records;
    private RulePresets presets; // 1.3.1
    private CrashGuard guard;
    private MobControl mobs;
    private MenuGui menu;
    private kr.yellowbear.yellowability.npc.NpcManager npc;
    public kr.yellowbear.yellowability.npc.NpcManager npc() { return npc; }
    private Axes axes;
    private SwordBlock shield;
    private ClassicHits hits;

    public static YellowAbility get() { return instance; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        restore = new RestoreManager(this);
        kr.yellowbear.yellowability.ability.TempBlocks.recover(); // 1.6.2: 지난번에 남은 임시 블록부터 되돌림
        guard = new CrashGuard(this);
        arena = new ArenaManager(this);
        records = new RecordManager(this);
        presets = new RulePresets(this);
        abilities = new AbilityManager(this);
        game = new GameManager(this);

        var pm = Bukkit.getPluginManager();
        GameListener gl = new GameListener(this);
        pm.registerEvents(gl, this);
        getServer().getScheduler().runTaskTimer(this, gl::refreshChat, 10L, 10L); // 1.3.1: 채팅용 팀 정보
        pm.registerEvents(new BoundItems(this), this); // 1.2.1 도박사 다이아 같은 묶인 능력 아이템
        pm.registerEvents(new AbilityListener(this), this);
        pm.registerEvents(new RestoreListener(this), this);
        mobs = new MobControl(this);
        pm.registerEvents(mobs, this);
        pm.registerEvents(new kr.yellowbear.yellowability.ability.TimeLock(), this);
        pm.registerEvents(new kr.yellowbear.yellowability.ability.MeteorFire(), this);
        pm.registerEvents(new kr.yellowbear.yellowability.ability.TideWater(), this);

        getServer().getScheduler().runTaskTimer(this, game::keepFood, 20L, 20L);
        regen = new Regen(this); pm.registerEvents(regen, this); // 1.4.1 자연 회복
        getServer().getScheduler().runTaskTimer(this, regen::half, 10L, 10L);
        rules = new WorldRules(this);
        pm.registerEvents(rules, this);
        Bukkit.getScheduler().runTask(this, () -> { rules.apply(false); game.attackDelay(); }); // 서버가 켜진 순간부터 공격 딜레이 설정 적용
        axes = new Axes(this);
        pm.registerEvents(axes, this);
        hits = new ClassicHits(this);
        pm.registerEvents(hits, this);
        shield = new SwordBlock(this);
        pm.registerEvents(shield, this);
        npc = new kr.yellowbear.yellowability.npc.NpcManager(this); // 1.4.0 시험용 NPC (안 되면 이 기능만 꺼짐)
        pm.registerEvents(npc, this);
        tryMode = new TryMode(this); pm.registerEvents(tryMode, this); // 1.6.4: /ya try
        kr.yellowbear.yellowability.ability.Fx.listen(); // 1.6.4: 죽은 자리·받은 피해 기록을 처음부터 (예전엔 다른 능력이 먼저 쓰여야 기록돼서 시체 폭발·구울·헬이 경기 첫머리에 안 됐음)
        menu = new MenuGui(this);
        pm.registerEvents(menu, this);

        YaCommand cmd = new YaCommand(this);
        PluginCommand c = getCommand("ya");
        c.setExecutor(cmd);
        c.setTabCompleter(cmd);

        Bukkit.getScheduler().runTask(this, () -> { restore.restoreLeftover(); guard.restoreBorder(); game.removeTeams(); });
        getServer().getScheduler().runTaskTimer(this, abilities::second, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, abilities::tick, 2L, 2L);
        side = new SideBoard(this);
        getServer().getScheduler().runTaskTimer(this, side::tick, 20L, 20L);
        getLogger().info("YellowAbility 켜짐 - 능력 " + abilities.all().size() + "개");
    }

    @Override
    public void onDisable() {
        if (menu != null) menu.closeAll();
        if (npc != null) npc.shutdown(); // 1.4.0: NPC 는 저장하지 않고 화면에서도 지움
        if (side != null) side.clear();
        if (shield != null) shield.endAll(); // 왼손에 있던 물건을 돌려준 뒤에 플레이어를 되돌림
        if (tryMode != null) tryMode.stopAll(); // 1.6.4: 능력 써 보던 사람도 원래대로
        // 서버가 꺼질 때 게임 중이면 맵·자기장·플레이어를 바로 되돌림
        kr.yellowbear.yellowability.ability.TempBlocks.restoreAll(); // 1.6.2: 경기 밖에서 쓴 임시 블록도 되돌림
        if (game != null) game.shutdown();
        if (abilities != null) abilities.clearAll(); // 게임 밖에서 받은 능력의 속성도 되돌림
    }

    public AbilityManager abilities() { return abilities; }
    public GameManager game() { return game; }
    public MenuGui menu() { return menu; }
    public Axes axes() { return axes; }
    private SideBoard side;
    public SideBoard side() { return side; }
    /** 무기 1.8 피해. 예전 config.yml 의 도끼1_8피해 도 읽음 */
    public boolean weaponOld() { return getConfig().getBoolean("무기1_8피해", getConfig().getBoolean("도끼1_8피해", true)); }
    private WorldRules rules;
    public WorldRules rules() { return rules; }
    private Regen regen;
    public Regen regen() { return regen; }
    public SwordBlock shield() { return shield; }
    public ClassicHits hits() { return hits; }
    public ArenaManager arena() { return arena; }
    public RestoreManager restore() { return restore; }
    public RecordManager records() { return records; }
    public RulePresets presets() { return presets; }
    public CrashGuard guard() { return guard; }
    private TryMode tryMode;
    public TryMode tryMode() { return tryMode; }
    public MobControl mobs() { return mobs; }
}
