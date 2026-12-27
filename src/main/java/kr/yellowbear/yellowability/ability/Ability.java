package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import kr.yellowbear.yellowability.Msg;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;

import java.util.*;

/**
 * 능력 하나 = 기술 하나 + (선택) 패시브.
 * 새 능력은 이 클래스를 상속해 ability 폴더에 파일을 추가하고 AbilityManager.registerAll()에 한 줄 넣으면 됩니다.
 */
public abstract class Ability {
    public final String id;        // 영문 id (설정·명령어용)
    public final String name;      // 기본 한글 이름 (보여 줄 때는 name() 사용)
    public final Grade grade;
    /** 1.6.0: 이 능력이 들어온 버전 (AbilityManager 가 등록할 때 정함, 빈 값 = 1.5.0까지) */
    public String since = "";
    public final Kind kind;        // 액티브 / 패시브
    public final Effect effect;    // 자동 / 수동 / 즉발 / 지속
    public final Trigger trigger;  // 발동 방식 (패시브 능력은 null)
    public final int cooldown;     // 초
    public final Material item;    // 발동 아이템 (기본 철괴, 금괴는 능력별로 선택)
    public final String skill;     // 기술 설명
    public final String passive;   // 패시브 설명 (없으면 null)

    protected Ability(String id, String name, Grade grade, Kind kind, Effect effect, Trigger trigger, int cooldown,
                      String skill, String passive) {
        this(id, name, grade, kind, effect, trigger, cooldown, Material.IRON_INGOT, skill, passive);
    }

    protected Ability(String id, String name, Grade grade, Kind kind, Effect effect, Trigger trigger, int cooldown, Material item,
                      String skill, String passive) {
        this.id = id; this.name = name; this.grade = grade; this.trigger = trigger;
        this.kind = kind; this.effect = effect;
        this.cooldown = cooldown; this.item = item; this.skill = skill; this.passive = passive;
    }

    private int seconds; // 지속 시간

    /** 지속 시간까지 한 번에 적는 생성자 */
    protected Ability(String id, String name, Grade grade, Kind kind, Effect effect, Trigger trigger, int cooldown, int seconds,
                      String skill, String passive) {
        this(id, name, grade, kind, effect, trigger, cooldown, trigger == Trigger.BOW_SHOOT ? Material.BOW : Material.IRON_INGOT, skill, passive);
        this.seconds = seconds;
    }

    /** 패시브만 있는 능력의 패시브 칸 */
    protected static final String SAME = "위와 같음 (항상 적용)";

    /** 표시 이름: 설정 능력표시이름 에 적은 이름, 없으면 기본 이름 */
    public String name() {
        String s = plugin().getConfig().getString("능력표시이름." + id, "");
        return s == null || s.isBlank() ? name : org.bukkit.ChatColor.translateAlternateColorCodes('&', s.trim());
    }

    protected YellowAbility plugin() { return YellowAbility.get(); }

    /** 기술 사용. 실제로 썼으면 true (쿨타임 시작). target/hit 는 타격으로 발동했을 때만 값이 있음 */
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) { return false; }

    /** 활 발사로 쓰는 기술 (Trigger.BOW_SHOOT). 실제로 썼으면 true */
    public boolean useBow(Player p, EntityShootBowEvent e) { return false; }

    /** 활을 쏠 때마다 (쿨타임과 상관없이) */
    public void onShoot(Player p, EntityShootBowEvent e) {}

    /** mark() 로 표시한 투사체가 무언가에 맞았을 때 */
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {}

    /** 이 플레이어가 쏜 투사체로 피해를 줄 때 */
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) {}

    /** 죽을 만큼의 피해를 받을 때 (e 를 취소하면 살아남음) */
    public void onFatal(Player p, EntityDamageEvent e) {}

    private static final List<java.util.function.BiConsumer<Player, Ability>> USE_WATCH = new ArrayList<>();
    /** 1.6.0: 누군가 기술을 썼을 때 (헤임달) */
    public static void watchUse(java.util.function.BiConsumer<Player, Ability> w) { USE_WATCH.add(w); }
    public static void announceUse(Player p, Ability a) { for (var w : USE_WATCH) try { w.accept(p, a); } catch (RuntimeException ex) { YellowAbility.get().getLogger().warning("기술 사용 알림 오류: " + ex); } }

    /** 1.6.0: 쿨타임 확인 전에 부름. 지속 중 다시 쓰는 기술(다시 우클릭)을 처리했으면 true (쿨타임은 그대로) */
    public boolean recast(Player p) { return false; }

    /** 다른 플레이어를 처치했을 때 */
    public void onKill(Player p, Player victim) {}

    /** 음식을 먹었을 때 */
    public void onEat(Player p) {}

    /** 배고픔이 바뀔 때 */
    public void onHunger(Player p, FoodLevelChangeEvent e) {}

    /** 블록을 캤을 때 */
    public void onMine(Player p, org.bukkit.block.Block b) {}

    /** 쓸 수 있는 동안 1초마다 (sec = 서버가 켜진 뒤 센 초) */
    public void onSecond(Player p, long sec) {}

    /** 항상 걸려 있는 포션 효과 (우유를 마셔도 1초 안에 다시 걸림) */
    public Map<PotionEffectType, Integer> constant() { return Map.of(); }

    /** 걸리지 않는 포션 효과 */
    public Set<PotionEffectType> immune() { return Set.of(); }
    /** 이 플레이어에게 거는 상시 효과·면역 (흡수처럼 플레이어마다 다를 때 바꿈) */
    public Map<PotionEffectType, Integer> constantFor(Player p) { return constant(); }
    public Set<PotionEffectType> immuneFor(Player p) { return immune(); }

    /** 지금 공격할 수 없는 상태인지 */
    public boolean cannotAttack(Player p) { return false; }

    /** 패시브: 이 능력을 가진 플레이어가 피해를 받을 때 */
    public void onDamaged(Player p, EntityDamageEvent e) {}

    /** 패시브: 이 능력을 가진 플레이어가 근접 공격할 때 (기술 발동과 별개로 매번) */
    public void onAttack(Player p, EntityDamageByEntityEvent e) {}

    /** 근접 공격 피해가 실제로 들어갔을 때 (damage = 방어구 등을 뺀 최종 피해, 남은 체력까지만) */
    public void onDealt(Player p, LivingEntity target, double damage) {}

    /** 능력을 받았을 때 (최대 체력 같은 속성 적용). 다시 접속·부활했을 때도 불림 */
    public void onGain(Player p) {}

    /** 이 플레이어가 지금 이 능력을 갖고 있고 쓸 수 있는 상태인지 */
    protected boolean holds(Player p) {
        return p.isOnline() && plugin().abilities().has(p, this) && plugin().game().canUseAbility(p);
    }

    protected List<LivingEntity> enemies(Player p, double radius) { return enemies(p, p.getLocation(), radius); }

    /** center 반경 안에서 피해를 줄 수 있는 상대 (자신·아군·무적·관전자 제외) */
    protected List<LivingEntity> enemies(Player p, Location center, double radius) {
        List<LivingEntity> l = new ArrayList<>();
        for (org.bukkit.entity.Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (e instanceof LivingEntity t && t.getLocation().distance(center) <= radius && hostile(p, t)) l.add(t);
        }
        return l;
    }

    /** 피해를 줄 수 있는 상대인지 */
    protected boolean hostile(Player p, Entity e) { return harmable(p, e); }

    /** 1.6.0: hostile 의 static 판 (Fx 처럼 능력 밖에서 쓸 때) */
    /** 1.6.0: 다른 사람의 모습을 대신하는 몹 (멀린의 양). 기술 대상에서 빠짐 (맞으면 안의 사람이 대신 맞음) */
    public static final String SHELL = "ya_shell";

    /** 1.6.6: 능력을 써 보는 중(/ya try)인지 */
    public static boolean trialOf(Player p) { var tm = YellowAbility.get().tryMode(); return p != null && tm != null && tm.trying(p); }
    /** 1.6.6: 써 보는 중이라 q 에게 닿으면 안 되는지 (나 자신은 늘 닿음) */
    public static boolean spared(Player user, Player q) { return q != user && (trialOf(user) || trialOf(q)); }
    /** 1.6.6: 전체 알림. 써 보는 중이면 나에게만 */
    public static void tellAll(Player user, String msg) { if (trialOf(user)) Msg.send(user, msg); else Msg.all(msg); }
    /** 1.6.6: 소리·화면을 받을 사람. 써 보는 중이면 나만 */
    public static Collection<? extends Player> audience(Player user) { return trialOf(user) ? List.of(user) : org.bukkit.Bukkit.getOnlinePlayers(); }

    /** 1.6.6: 불러낸 것·길들인 동물의 주인 (능력이 만든 것, 부하 몹, 가스트, 길들인 늑대·말 등). 없으면 null */
    public static UUID summonOwner(Entity e) {
        if (e == null || e instanceof Player) return null;
        try {
            if (e.hasMetadata("ya_owner")) return UUID.fromString(e.getMetadata("ya_owner").get(0).asString());
            if (e.hasMetadata(Ghast.OWNER)) return UUID.fromString(e.getMetadata(Ghast.OWNER).get(0).asString());
        } catch (RuntimeException ignored) { }
        Minions.Own o = Minions.OWNER.get(e.getUniqueId());
        if (o != null) return o.owner();
        if (e instanceof org.bukkit.entity.Tameable t && t.isTamed() && t.getOwner() != null) return t.getOwner().getUniqueId();
        return null;
    }

    public static boolean harmable(Player p, Entity e) {
        return e != p && e instanceof LivingEntity t && !(t instanceof ArmorStand) && !t.isDead() && !Fx.untouchable(t) && !t.getScoreboardTags().contains(SHELL)
                && !(t instanceof Player q && q.getGameMode() == org.bukkit.GameMode.SPECTATOR) && YellowAbility.get().game().canHarm(p, t);
    }

    /** 1.6.0: 능력 밖(출혈 등)에서 주는 기술 피해. pierce 면 갑옷 무시 */
    public static boolean skillHurt(Player p, LivingEntity t, double damage, boolean pierce) {
        if (!harmable(p, t)) return false;
        boolean before = dealing;
        dealing = true;
        Attrs.add(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "sting", 1, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER);
        try {
            t.setNoDamageTicks(0);
            if (pierce) t.damage(damage, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).withCausingEntity(p).withDirectEntity(p).build());
            else t.damage(damage, p);
        } finally { dealing = before; Attrs.remove(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "sting"); }
        return true;
    }

    /** 1.6.0: 거리 상관없이 모든 적 플레이어 (같은 월드) */
    protected List<Player> enemyPlayers(Player p) {
        List<Player> l = new ArrayList<>();
        for (Player q : p.getWorld().getPlayers()) if (hostile(p, q)) l.add(q);
        return l;
    }

    /** 1.6.0: 앞쪽 원뿔 안의 적 (range 칸, 전체 각도 degrees) */
    protected List<LivingEntity> cone(Player p, double range, double degrees) { return cone(p, p.getEyeLocation().getDirection(), range, degrees); }

    protected List<LivingEntity> cone(Player p, org.bukkit.util.Vector dir, double range, double degrees) {
        List<LivingEntity> l = new ArrayList<>();
        Location eye = p.getEyeLocation();
        org.bukkit.util.Vector d = dir.clone().normalize();
        double cos = Math.cos(Math.toRadians(degrees / 2));
        for (LivingEntity t : enemies(p, range + 1)) {
            org.bukkit.util.Vector to = t.getLocation().add(0, t.getHeight() / 2, 0).toVector().subtract(eye.toVector());
            double len = to.length();
            if (len > range + 0.5) continue;
            if (len < 1.2 || to.normalize().dot(d) >= cos) l.add(t);
        }
        return l;
    }

    /** 1.6.0: from 이 victim 의 등 뒤(뒤쪽 120도)인지 */
    public static boolean behind(LivingEntity victim, Location from) {
        org.bukkit.util.Vector face = victim.getLocation().getDirection().setY(0);
        org.bukkit.util.Vector to = from.toVector().subtract(victim.getLocation().toVector()).setY(0);
        if (face.lengthSquared() < 1e-6 || to.lengthSquared() < 1e-6) return false;
        return face.normalize().dot(to.normalize()) <= -0.5;
    }

    /** 1.6.0: viewer 가 target 을 바라보고 있는지 (시선과 target 사이 각도가 deg 이하, 벽에 가리면 아님) */
    public static boolean looksAt(LivingEntity viewer, Location target, double deg) {
        Location eye = viewer.getEyeLocation();
        org.bukkit.util.Vector to = target.toVector().subtract(eye.toVector());
        double len = to.length();
        if (len < 0.01) return true;
        if (to.normalize().dot(eye.getDirection().normalize()) < Math.cos(Math.toRadians(deg))) return false;
        return eye.getWorld().rayTraceBlocks(eye, to, len, FluidCollisionMode.NEVER, true) == null;
    }

    /** 바라보는 상대 (벽은 통과하지 않음). clicked 가 있으면 그 상대. 없으면 null */
    protected LivingEntity aim(Player p, LivingEntity clicked, double range) { return aim(p, clicked, range, 0.4); }

    /** margin: 몸에서 이만큼 벗어나게 겨눠도 인정 (칸) */
    protected LivingEntity aim(Player p, LivingEntity clicked, double range, double margin) {
        if (clicked != null) return hostile(p, clicked) ? clicked : null;
        RayTraceResult r = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), range,
                FluidCollisionMode.NEVER, true, margin, e -> hostile(p, e));
        return r != null && r.getHitEntity() instanceof LivingEntity t ? t : null;
    }

    /** 자신과 주변 아군 (개인전은 자신만) */
    protected List<Player> friends(Player p, double radius) {
        List<Player> l = new ArrayList<>(List.of(p));
        for (Player q : p.getWorld().getPlayers())
            if (q != p && plugin().game().allies(p, q) && plugin().game().isAlive(q) && !q.isDead()
                    && q.getLocation().distance(p.getLocation()) <= radius) l.add(q);
        return l;
    }

    private static boolean dealing;
    /** 평타 사건에 더한 능력 추가 피해 (갑옷 계산을 지금 마크 기준으로 하려고) */
    private static final java.util.Map<org.bukkit.event.Event, Double> EXTRA = new java.util.WeakHashMap<>();
    public static double extra(org.bukkit.event.Event e) { return EXTRA.getOrDefault(e, 0.0); }
    public static void addExtra(org.bukkit.event.Event e, double v) { EXTRA.merge(e, v, Double::sum); }
    /** 지금 들어가는 피해가 기술 피해인지 (근접 타격 패시브·발동에서 제외) */
    public static boolean dealing() { return dealing; }

    /** 능력의 번개로 주는 피해 중인지 (뇌제 패시브가 줄여 줌) */
    private static boolean lightning;
    public static boolean lightning() { return lightning; }
    protected boolean hurtLightning(Player p, LivingEntity t, double damage) {
        boolean before = lightning;
        lightning = true;
        try { return hurt(p, t, damage); } finally { lightning = before; }
    }

    /** 기술 피해. 아군·무적·관전자는 제외. 직전에 맞은 상대에게도 들어감 */
    /** 폭발 피해로 줌 (폭발 보호 갑옷이 줄여 줌) */
    protected boolean hurtExplosion(Player p, LivingEntity t, double damage) {
        if (!hostile(p, t)) return false;
        boolean before = dealing;
        dealing = true;
        try {
            t.setNoDamageTicks(0);
            // 마크는 플레이어가 받는 폭발 피해를 난이도에 따라 바꿈 (쉬움·보통 ÷2+1, 어려움 ×1.5): 정한 값이 그대로 들어가게 미리 되돌림
            if (t instanceof Player) switch (t.getWorld().getDifficulty()) {
                case EASY -> damage = Math.max(damage, (damage - 1) * 2);
                case NORMAL -> { }
                case HARD -> damage = damage / 1.5;
                default -> { }
            }
            t.damage(damage, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.PLAYER_EXPLOSION).withCausingEntity(p).withDirectEntity(p).build());
        } finally { dealing = before; }
        return true;
    }

    protected boolean hurt(Player p, LivingEntity t, double damage) {
        if (!hostile(p, t)) return false;
        boolean before = dealing;
        dealing = true;
        try { t.setNoDamageTicks(0); t.damage(damage, p); } finally { dealing = before; }
        return true;
    }

    /** 1.4.1: 기술로 적을 밀거나 띄우거나 끌어당김. 무통증(넉백 저항 100%)인 적 플레이어는 움직이지 않음 */
    protected static boolean shove(Player p, org.bukkit.entity.Entity t, org.bukkit.util.Vector v) {
        if (t != p && (Painless.immune(t) || Warden.immune(t) )) return false;
        if (t != p && t instanceof LivingEntity l && Fx.factor(l, "knock") <= 0) return false; // 1.6.0: 탈로스 등 // 1.5.0: 워든도 넉백 저항 100%
        t.setVelocity(v);
        return true;
    }

    /** 1.5.0: 갑옷을 무시하는 기술 피해 (밀치지 않음). 처치·어시스트는 p 로 */
    protected boolean hurtPierce(Player p, LivingEntity t, double damage) {
        if (!hostile(p, t)) return false;
        boolean before = dealing;
        dealing = true;
        Attrs.add(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "pierce", 1, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER);
        try {
            t.setNoDamageTicks(0);
            t.damage(damage, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).withCausingEntity(p).withDirectEntity(p).build());
        } finally { dealing = before; Attrs.remove(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "pierce"); }
        return true;
    }

    /** 1.5.0: 물 블록에 닿아 있는지 (비는 제외) */
    protected static boolean inWater(Player p) {
        return p.isInWater() || p.getLocation().getBlock().getType() == Material.WATER || p.getEyeLocation().getBlock().getType() == Material.WATER;
    }

    /** 1.5.0: 물에 닿아 있으면 피해 1 (엔더맨·블레이즈·눈 골렘) */
    protected void waterHurt(Player p) {
        if (inWater(p) && !p.isDead() && !plugin().game().invincible(p)) { p.setNoDamageTicks(0); p.damage(1, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.DROWN).build()); }
    }

    /** 1.5.0: 낮·비 안 옴·투구 없음·하늘이 보임이면 몸에 불 (스켈레톤·좀비). 무적 시간에는 안 탐 */
    protected void sunburn(Player p) {
        org.bukkit.World w = p.getWorld();
        if (night(w.getTime()) || w.hasStorm() || w.getEnvironment() != org.bukkit.World.Environment.NORMAL) return;
        var h = p.getInventory().getHelmet();
        if (h != null && !h.getType().isAir()) return;
        if (inWater(p) || plugin().game().invincible(p) || p.getEyeLocation().getBlock().getLightFromSky() < 15) return;
        if (p.getFireTicks() < 40) p.setFireTicks(80);
    }

    /** 1.5.0: 이 능력을 가진(흡수 포함) 패시브가 켜진 플레이어마다 period 틱마다 body (능력마다 한 번만 시작) */
    private static final Set<String> TICKING = new HashSet<>();
    protected void tick(int period, java.util.function.Consumer<Player> body) {
        if (!TICKING.add(id + ":" + period + ":" + body.getClass().getName())) return; // 능력마다 여러 타이머 (부르는 자리마다 하나)
        org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            var owners = plugin().abilities().owners(); // 1.6.1: 능력을 가진 사람만 훑음 (경기 밖에서는 거의 비어 있음)
            if (owners.isEmpty()) return;
            for (UUID u : new ArrayList<>(owners.keySet())) {
                Player q = org.bukkit.Bukkit.getPlayer(u);
                if (q != null && !q.isDead() && plugin().abilities().has(q, this) && plugin().game().passiveOn(q)) body.accept(q);
            }
        }, period, period);
    }

    /** 밀치지 않는 기술 피해 (구역·포탑처럼 여러 번 조금씩 주는 것) */
    protected boolean sting(Player p, LivingEntity t, double damage) {
        Attrs.add(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "sting", 1, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER);
        try { return hurt(p, t, damage); } finally { Attrs.remove(t, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "sting"); }
    }

    /** 타격 기술의 추가 피해. 방금 맞아 무적 시간인 상대는 타격에 더해도 안 들어가므로 바로 다음에 따로 줌 */
    protected void bonus(Player p, LivingEntity t, EntityDamageByEntityEvent hit, double extra) {
        if (hit != null && t.getNoDamageTicks() <= t.getMaximumNoDamageTicks() / 2) hit.setDamage(hit.getDamage() + extra);
        else org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (!t.isDead()) hurt(p, t, extra); });
    }

    /** 직접 때린(기술 아님) 근접 피해인지 */
    protected static boolean melee(EntityDamageEvent e) {
        return !dealing && (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK || e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK);
    }

    protected static double maxHealth(Player p) { return p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue(); }

    protected static void heal(Player p, double amount) {
        if (!p.isDead() && !Fx.noHeal(p)) p.setHealth(Math.min(maxHealth(p), p.getHealth() + amount)); // 1.6.0: 하데스 명계·에인헤랴르는 회복 불가
    }

    protected static void effect(LivingEntity t, PotionEffectType type, double sec, int level) {
        t.addPotionEffect(new PotionEffect(type, (int) (sec * 20), level - 1));
    }

    /** 기술을 못 썼을 때 안내 (쿨타임 안 돎) */
    protected static boolean fail(Player p, String why) { Msg.bar(p, "§7" + why); return false; }

    // ---- 플레이어별 상태. cleanup 에서 모두 정리됨 ----
    private final Map<UUID, Long> until = new HashMap<>();
    private final Map<UUID, List<BukkitTask>> tasks = new HashMap<>();
    private final Map<UUID, Set<PotionEffectType>> buffs = new HashMap<>();
    private final Map<UUID, List<Entity>> spawned = new HashMap<>();

    /** 기술 지속 중인지 */
    protected boolean active(Player p) { return until.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }
    protected void activate(Player p, double sec) { until.put(p.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000)); }
    /** 지속 표시가 남아 있는지 (deactivate 로 일찍 끝났는지 확인용. 시간이 다 된 것은 그대로 true) */
    public boolean flagged(Player p) { return until.containsKey(p.getUniqueId()); }
    protected void deactivate(Player p) { until.remove(p.getUniqueId()); }

    /** 자신에게 거는 효과 (능력이 없어지면 같이 없어짐) */
    protected void buff(Player p, PotionEffectType type, double sec, int level) {
        buffs.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>()).add(type);
        effect(p, type, sec, level);
    }

    /** times 번 반복. body 가 false 를 돌려주면 멈춤. 능력을 잃거나 죽어도 멈춤 */
    protected void repeat(Player p, int period, int times, java.util.function.IntPredicate body) { repeat(p, period, times, body, null); }

    /** 1.6.1: 능력을 잃거나 죽어서 멈출 때 onStop 을 부름 (몸체 안의 정리 코드가 건너뛰어지지 않게) */
    protected void repeat(Player p, int period, int times, java.util.function.IntPredicate body, Runnable onStop) {
        int[] n = {0};
        BukkitTask[] t = new BukkitTask[1];
        int died = p.getStatistic(org.bukkit.Statistic.DEATHS); // 1.6.1: 바로 되살아나도 죽었으면 멈춤
        t[0] = org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (n[0] < times && (!holds(p) || p.isDead() || p.getStatistic(org.bukkit.Statistic.DEATHS) != died)) { t[0].cancel(); Runnable r = stops.remove(t[0]); if (r != null) r.run(); return; }
            if (n[0] >= times || !body.test(n[0]++)) { t[0].cancel(); stops.remove(t[0]); }
        }, 0L, period);
        if (onStop != null) stops.put(t[0], onStop);
        List<BukkitTask> l = tasks.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>());
        l.removeIf(BukkitTask::isCancelled);
        l.add(t[0]);
    }

    /** 기술로 만든 엔티티 (능력이 없어지면 같이 없어짐) */
    protected <T extends Entity> T track(Player p, T e) {
        List<Entity> l = spawned.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>());
        l.removeIf(x -> !x.isValid() && x.getTicksLived() > 1);
        l.add(e);
        e.setMetadata("ya_owner", new org.bukkit.metadata.FixedMetadataValue(plugin(), p.getUniqueId().toString())); // 처치한 사람 찾기용
        return e;
    }

    /** 막은 피해가 투사체였으면 그 투사체를 없앰 (튕겨 나가거나 박혀 남지 않게) */
    protected static void vanish(EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent h) || !(h.getDamager() instanceof Projectile pr) || pr.isDead()) return;
        pr.getWorld().spawnParticle(org.bukkit.Particle.SMOKE, pr.getLocation(), 8, 0.1, 0.1, 0.1, 0.02);
        pr.remove();
    }

    /** 이 능력의 기술 투사체로 표시 (맞으면 onLand) */
    protected <T extends Projectile> T mark(Player p, T proj) {
        proj.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id));
        return track(p, proj);
    }

    /** 1.5.0: 몹 투사체 (위더 해골·드래곤 화염구·작은 불덩이·물약). 능력이 직접 맞힘을 처리하고, 처리 못 한 맞힘은 마크 효과(폭발·숨결·불) 없이 사라짐 */
    protected <T extends Projectile> T ownShot(Player p, T proj) { proj.addScoreboardTag("ya_own"); return mark(p, proj); }

    /** 1.5.0: 투사체가 맞은 자리 (블록에 맞았으면 맞은 면 바로 앞 칸 가운데) */
    protected static Location landedAt(Projectile pr, ProjectileHitEvent e) {
        if (e.getHitBlock() != null && e.getHitBlockFace() != null) return e.getHitBlock().getRelative(e.getHitBlockFace()).getLocation().add(0.5, 0.1, 0.5);
        return e.getHitEntity() != null ? e.getHitEntity().getLocation() : pr.getLocation();
    }

    /** 바라보는 쪽으로 던지는 물건 모양 투사체 */
    protected Snowball throwItem(Player p, Material look, double speed) {
        Snowball s = p.launchProjectile(Snowball.class, p.getEyeLocation().getDirection().multiply(speed));
        s.setItem(new org.bukkit.inventory.ItemStack(look));
        return mark(p, s);
    }

    /** 능력 회수·탈락·경기 종료: 이 플레이어에게 남은 것을 모두 정리 */
    public final void cleanup(Player p) {
        UUID u = p.getUniqueId();
        List<Entity> made = spawned.getOrDefault(u, List.of());
        Set<PotionEffectType> given = buffs.getOrDefault(u, Set.of());
        forget(u);
        for (Entity e : made) e.remove();
        reset(p);
        for (PotionEffectType t : given) p.removePotionEffect(t);
        for (PotionEffectType t : constantFor(p).keySet()) p.removePotionEffect(t);
    }

    /** 1.6.8: 나가 있는 채 탈락하거나 경기가 끝날 때: 기억을 지우고 이 능력이 만든 것(갑옷 거치대·말 등)도 치움 */
    public final void forgetOffline(UUID u) {
        List<Entity> made = new ArrayList<>(spawned.getOrDefault(u, List.of()));
        forget(u);
        for (Entity e : made) if (e != null && e.isValid()) e.remove();
    }

    /** 나가 있는 플레이어의 기억만 지움 */
    public void forget(UUID u) {
        until.remove(u);
        buffs.remove(u);
        spawned.remove(u);
        List<BukkitTask> l = tasks.remove(u);
        if (l != null) for (BukkitTask t : l) { Runnable r = stops.remove(t); boolean live = !t.isCancelled(); t.cancel(); if (live && r != null) r.run(); } // 1.6.1: 멈출 때 정리
    }
    /** 1.6.1: repeat 이 능력 회수·죽음으로 멈출 때 부를 정리 */
    private final java.util.Map<BukkitTask, Runnable> stops = new java.util.HashMap<>();

    /** 1.3.1: 모든 능력이 같이 쓰는 밤 기준 (마크 시간 12300~23850) */
    public static boolean night(long time) { long t = time % 24000; return t >= 12300 && t <= 23850; }

    /** 능력마다 더 정리할 것 */
    public void reset(Player p) {}

    /** 이 방식(우클릭·좌클릭·타격)으로 발동하는지. 기본: 정한 방식 (좌클릭 능력은 타격으로도) */
    /** 기술을 쓸 때 실제로 쓰는 능력 (흡수가 가져온 액티브처럼 다른 능력일 수 있음) */
    public Ability activeFor(Player p) { return this; }

    /** 1.1.1: 지금 쓰는 기술을 부른 클릭 (좌·우클릭 두 기술을 가진 능력용) */
    private static Trigger lastHow;
    public static void usedBy(Trigger how) { lastHow = how; }
    protected static Trigger usedBy() { return lastHow; }

    public boolean triggers(Trigger how) { return trigger == how || (trigger == Trigger.LEFT_CLICK && how == Trigger.HIT); }

    /** 이 아이템을 손에 들고 쓰면 발동하는지 (기본: 정한 아이템 하나) */
    public boolean usesItem(Material m) { return m == item || (hasGold() && secondTrigger() == null && m == Material.GOLD_INGOT); }

    /** 1.5.0: 두 번째 기술(쿨타임 따로)을 부르는 철괴 클릭. null 이면 금괴 우클릭 (예: 철 골렘 = 철괴 좌클릭) */
    public Trigger secondTrigger() { return null; }
    /** 1.5.0: 쿨타임·지속시간 칸에 붙는 이름. 기본 (철괴) / (금괴) */
    public String firstLabel() { return itemName(); }
    public String secondLabel() { return "금괴"; }

    /** 1.3.2: 금괴 우클릭으로 쓰는 두 번째 기술의 쿨타임(초). 0 이면 금괴 기술 없음 (철괴 기술과 쿨타임·지속시간을 따로 셈) */
    public int goldCooldown() { return 0; }
    /** 1.3.2: 금괴 기술 지속시간(초) */
    public int goldDuration() { return 0; }
    public boolean hasGold() { return goldCooldown() > 0 && item != Material.GOLD_INGOT; }
    /** 1.3.2: 금괴 기술 사용. 실제로 썼으면 true (금괴 쿨타임 시작) */
    public boolean useGold(Player p) { return false; }

    /** 활을 쓰는 능력인지 (활·화살 지급, 화살 총 64개 맞추기) */
    public boolean bowUser() { return trigger == Trigger.BOW_SHOOT; }

    public String itemName() { return item == Material.GOLD_INGOT ? "금괴" : item == Material.BOW ? "활" : "철괴"; }

    /** 기술이 이어지는 시간(초). 바로 끝나는 기술은 0 */
    public int duration() { return seconds; }

    /** 이름 옆 분류. 예: [액티브 / 즉발]. 액티브 빨간색, 패시브 연두색, 나머지 금색 */
    public String tag() { return "§7[" + (kind == Kind.PASSIVE ? "§a" : "§c") + kind.label + " §7/ §6" + effect.label + "§7]"; }

    /** 예: L 등급 */
    public String gradeText() { return grade.label + "§f 등급"; }

    /** 예: L Rank (등급 글자와 Rank 모두 등급 색, GOD 은 금색·분홍 번갈아) */
    public String rankText() {
        if (grade == Grade.GOD) return grade.label + " §d§lR§6§la§d§ln§6§lk";
        String c = grade.label.length() >= 4 ? grade.label.substring(0, 4) : "§f";
        return grade.label + " " + c + "Rank";
    }

    /** 쓰는 방법. 예: 철괴 타격 */
    public String usage() { return kind == Kind.PASSIVE ? "없음 (자동)" : itemName() + " " + trigger.label; }

    public String cooldownText() {
        String c = cooldown > 0 ? cooldown + "초" : "없음";
        return hasGold() ? c + "(" + firstLabel() + "), " + goldCooldown() + "초(" + secondLabel() + ")" : c; // 1.3.2: 예) 45초(철괴), 60초(금괴)
    }

    public String durationText() {
        String d = duration() > 0 ? duration() + "초" : "없음";
        if (hasGold() && secondTrigger() != null && duration() <= 0 && goldDuration() <= 0) return "없음"; // 1.5.0: 철 골렘·거미처럼 둘 다 없으면 한 번만
        return hasGold() ? d + "(" + firstLabel() + ") / " + (goldDuration() > 0 ? goldDuration() + "초" : "없음") + "(" + secondLabel() + ")" : d; // 1.3.2: 예) 없음(철괴) / 10초(금괴)
    }

    /** 1.4.1: 능력 설명을 줄로 나눔 (설명 안의 줄바꿈 = 다음 기술). 첫 줄에 first, 다음 줄은 앞 줄 끝 색을 이어 씀 */
    public List<String> skillLines(String first, String color) {
        List<String> out = new ArrayList<>();
        String prev = first;
        for (String part : skill.split("\n")) {
            String line = out.isEmpty() ? first + part : color + org.bukkit.ChatColor.getLastColors(prev).replace(color, "") + part;
            out.add(line); prev = line;
        }
        return out;
    }

    /** 능력 정보 블록 (/ya help, 재추첨 결과, /ya info) */
    public List<String> describe(String title) {
        List<String> l = new ArrayList<>(List.of(
                "§6━━━━━ §e" + title + " §6━━━━━",
                "§f능력: §b" + name() + " " + tag() + " " + rankText(),
                "§f능력 사용: §7" + usage(),
                "§c쿨타임: §f" + cooldownText() + " §7/ §c지속시간: §f" + durationText(),
                "§6━━━━━━━━━━━━━━━━━"));
        List<String> sk = skillLines("§f능력 설명: ", "§f"); // 1.4.1: 기술이 여러 개면 기술마다 새 줄
        l.addAll(3, sk);
        String pl = passiveLine();
        if (pl != null) { String[] ps = pl.split("\n"); for (int k = 0; k < ps.length; k++) l.add(3 + sk.size() + k, (k == 0 ? "§f패시브: §7" : "§7") + ps[k]); } // 능력 설명 바로 아래, 1.4.1: 여러 줄이면 줄마다
        return l;
    }

    /** 철괴·금괴가 아닌 아이템으로 쓰는 능력이 받는 아이템 (도구 1개 + 소모품). 없으면 빈 목록 */
    public List<org.bukkit.inventory.ItemStack> giveItems() {
        List<org.bukkit.inventory.ItemStack> l = new ArrayList<>();
        if (kind == Kind.PASSIVE || item == null || item == org.bukkit.Material.IRON_INGOT || item == org.bukkit.Material.GOLD_INGOT) return l;
        l.add(new org.bukkit.inventory.ItemStack(item, 1));
        org.bukkit.Material ammo = switch (item) { case BOW, CROSSBOW -> org.bukkit.Material.ARROW; default -> null; };
        if (ammo != null) l.add(new org.bukkit.inventory.ItemStack(ammo, ammo.getMaxStackSize()));
        return l;
    }

    /** 1.0.2: 패시브 칸 글. 패시브 설명(없으면 액티브는 "없음") + 따로 받는 아이템 "(활 1, 화살 64)". 쓸 게 없으면 null */
    public String passiveLine() {
        String give = giveText();
        String base = passive != null ? passive : kind != Kind.PASSIVE ? "없음" : null;
        if (give == null) return base;
        if (passive == null) base = null; // 1.1.1: 패시브가 없고 받는 아이템만 있으면 "없음" 없이 "(활 1, 화살 64)"
        return (base != null ? base + " " : "") + "(" + give + ")";
    }

    /** 예: 활 1, 화살 64 */
    public String giveText() {
        List<org.bukkit.inventory.ItemStack> l = giveItems();
        if (l.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (var it : l) b.append(b.length() > 0 ? ", " : "").append(koName(it.getType())).append(" ").append(it.getAmount());
        return b.toString();
    }

    public static String koName(org.bukkit.Material m) {
        return switch (m) { case BOW -> "활"; case CROSSBOW -> "쇠뇌"; case ARROW -> "화살"; case TRIDENT -> "삼지창"; case SNOWBALL -> "눈덩이"; case FISHING_ROD -> "낚싯대"; case SHIELD -> "방패"; case IRON_PICKAXE -> "철 곡괭이"; case IRON_SWORD -> "철 검"; case IRON_AXE -> "철 도끼"; case MACE -> "철퇴"; case DIAMOND -> "다이아몬드"; case OAK_SIGN -> "표지판"; case COOKED_BEEF -> "스테이크"; case IRON_INGOT -> "철괴"; case GOLD_INGOT -> "금괴"; case GOLDEN_SWORD -> "금 검"; case WIND_CHARGE -> "돌풍구"; case ENDER_PEARL -> "엔더 진주"; case EMERALD -> "에메랄드"; default -> m.name().toLowerCase(java.util.Locale.ROOT); };
    }
}
