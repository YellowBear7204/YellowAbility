package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/**
 * 1.6.0: 새 능력 200개가 같이 쓰는 상태와 기록.
 * 이동 불가·꼼짝 못함·공격 불가·출혈·방어구 감소·시간 제한 속성·경기 동안 속성·나에게만 보이는 표시·회복 불가·이름표 숨김,
 * 죽은 자리와 받은 피해 기록. 걸린 사람이 없으면 타이머는 아무것도 하지 않음. 경기가 끝나면(AbilityManager.clearAll) 모두 풀림.
 */
public final class Fx implements Listener {
    private Fx() {}
    private static boolean listening;
    private static long tick;

    private static YellowAbility pl() { return YellowAbility.get(); }

    /** 처음 쓸 때 한 번 리스너·타이머 등록 */
    public static void listen() {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Fx(), pl());
        Bukkit.getScheduler().runTaskTimer(pl(), Fx::run, 1L, 1L);
    }

    // ===================== 막는 능력 (탈로스·끈기·불면증·면역 등) =====================

    /** kind: root(이동 불가) · hold(꼼짝 못함) · sleep(잠) · knock(밀림) · potion:<효과 이름 소문자>. 돌려주는 값 = 걸리는 시간 비율 (0 이면 안 걸림) */
    public interface Resist { double factor(LivingEntity t, String kind); }
    private static final List<Resist> RESIST = new ArrayList<>();
    public static void resist(Resist r) { RESIST.add(r); }
    public static double factor(LivingEntity t, String kind) {
        double f = 1;
        for (Resist r : RESIST) { f = Math.min(f, r.factor(t, kind)); if (f <= 0) return 0; }
        return f;
    }

    /** 나쁜 효과 */
    public static final Set<PotionEffectType> BAD = Set.of(PotionEffectType.SLOWNESS, PotionEffectType.MINING_FATIGUE, PotionEffectType.INSTANT_DAMAGE,
            PotionEffectType.NAUSEA, PotionEffectType.BLINDNESS, PotionEffectType.HUNGER, PotionEffectType.WEAKNESS, PotionEffectType.POISON,
            PotionEffectType.WITHER, PotionEffectType.LEVITATION, PotionEffectType.UNLUCK, PotionEffectType.DARKNESS, PotionEffectType.BAD_OMEN,
            PotionEffectType.INFESTED, PotionEffectType.OOZING, PotionEffectType.WEAVING, PotionEffectType.WIND_CHARGED);
    public static boolean bad(PotionEffectType t) { return BAD.contains(t); }
    public static String key(PotionEffectType t) { return "potion:" + t.getKey().getKey(); }

    private static boolean reapplying;

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (reapplying || !(e.getEntity() instanceof LivingEntity t) || RESIST.isEmpty()) return;
        PotionEffect n = e.getNewEffect();
        if (n == null || (e.getAction() != EntityPotionEffectEvent.Action.ADDED && e.getAction() != EntityPotionEffectEvent.Action.CHANGED)) return;
        double f = factor(t, key(n.getType()));
        if (f >= 1) return;
        e.setCancelled(true);
        if (f <= 0 || n.isInfinite()) return;
        int d = (int) Math.max(1, Math.round(n.getDuration() * f));
        Bukkit.getScheduler().runTask(pl(), () -> {
            if (!t.isValid() || t.isDead()) return;
            reapplying = true;
            try { t.addPotionEffect(new PotionEffect(n.getType(), d, n.getAmplifier(), n.isAmbient(), n.hasParticles(), n.hasIcon())); } finally { reapplying = false; }
        });
    }

    // ===================== 이동 불가 =====================

    private static final Map<UUID, Long> ROOT = new HashMap<>();
    private static final String ROOT_SPEED = "fx_root_speed", ROOT_JUMP = "fx_root_jump";

    /** 이동·점프 불가 (고개는 돌릴 수 있음). 걸린 시간을 돌려줌 (막혔으면 0) */
    public static double root(LivingEntity t, double sec) {
        listen();
        sec *= factor(t, "root");
        if (sec <= 0 || t.isDead()) return 0;
        long until = System.currentTimeMillis() + (long) (sec * 1000);
        ROOT.merge(t.getUniqueId(), until, Math::max);
        SRC_ROOT.add(t.getUniqueId(), src(), until); // 1.6.6
        Attrs.add(t, Attribute.GENERIC_MOVEMENT_SPEED, ROOT_SPEED, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        Attrs.add(t, Attribute.GENERIC_JUMP_STRENGTH, ROOT_JUMP, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        org.bukkit.util.Vector v = t.getVelocity();
        t.setVelocity(new org.bukkit.util.Vector(0, Math.min(0, v.getY()), 0));
        return sec;
    }
    public static boolean rooted(Entity t) { return ROOT.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis(); }
    public static void unroot(LivingEntity t) { ROOT.remove(t.getUniqueId()); Attrs.remove(t, Attribute.GENERIC_MOVEMENT_SPEED, ROOT_SPEED); Attrs.remove(t, Attribute.GENERIC_JUMP_STRENGTH, ROOT_JUMP); }

    // ===================== 꼼짝 못함 (그 자리 고정, 고개만) =====================

    private record Hold(Location at, long until, boolean safe) {}
    private static final Map<UUID, Hold> HOLD = new HashMap<>();

    /** 그 자리에 고정 + 공격 불가. safe 면 그동안 피해도 받지 않음. 걸린 시간을 돌려줌 */
    public static double hold(LivingEntity t, double sec, boolean safe) {
        listen();
        sec *= factor(t, "hold");
        if (sec <= 0 || t.isDead()) return 0;
        long until = System.currentTimeMillis() + (long) (sec * 1000);
        Hold old = HOLD.get(t.getUniqueId());
        HOLD.put(t.getUniqueId(), new Hold(old != null ? old.at : t.getLocation().clone(), Math.max(until, old != null ? old.until : 0), safe || (old != null && old.safe)));
        SRC_HOLD.add(t.getUniqueId(), src(), until); // 1.6.6
        disarm(t, sec);
        t.setVelocity(new org.bukkit.util.Vector());
        return sec;
    }
    public static boolean held(Entity t) { Hold h = HOLD.get(t.getUniqueId()); return h != null && h.until > System.currentTimeMillis(); }
    public static void release(Entity t) { HOLD.remove(t.getUniqueId()); DISARM.remove(t.getUniqueId()); }

    /** 피해를 받지 않는 상태 (황금 동상·정지장·삼켜짐·유령·빙의 등). 기술 대상에서도 빠짐 */
    private static final Map<UUID, Long> SAFE = new HashMap<>();
    public static void safe(Entity t, double sec) { listen(); long u = System.currentTimeMillis() + (long) (sec * 1000); SAFE.merge(t.getUniqueId(), u, Math::max); SRC_SAFE.add(t.getUniqueId(), src(), u); }
    public static void unsafe(Entity t) { SAFE.remove(t.getUniqueId()); }
    public static boolean untouchable(Entity t) {
        if (SAFE.isEmpty() && HOLD.isEmpty()) return false;
        long now = System.currentTimeMillis();
        if (SAFE.getOrDefault(t.getUniqueId(), 0L) > now) return true;
        Hold h = HOLD.get(t.getUniqueId());
        return h != null && h.safe && h.until > now;
    }

    // ===================== 공격 불가 =====================

    private static final Map<UUID, Long> DISARM = new HashMap<>();
    public static void disarm(LivingEntity t, double sec) { listen(); long u = System.currentTimeMillis() + (long) (sec * 1000); DISARM.merge(t.getUniqueId(), u, Math::max); SRC_DISARM.add(t.getUniqueId(), src(), u); }
    public static boolean disarmed(Entity t) { return !DISARM.isEmpty() && DISARM.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** 기술 봉인 (= 침묵) */
    public static void seal(LivingEntity t, double sec) { if (t instanceof Player q) { pl().abilities().silence(q, sec); SRC_SEAL.add(q.getUniqueId(), src(), System.currentTimeMillis() + (long) (sec * 1000)); } }

    // ===================== 1.6.6: 누가 건 상태인지 (효과를 지우는 능력이 자기가 건 것만 지우게) =====================

    /** 같은 상태를 여러 곳에서 걸 때 건 곳마다 끝나는 시각 */
    private static final class Sources {
        private final Map<UUID, Map<String, Long>> m = new HashMap<>();
        void add(UUID t, String src, long until) { m.computeIfAbsent(t, k -> new HashMap<>()).merge(src, until, Math::max); }
        /** src 가 건 것을 빼고 남은 가장 늦은 끝 시각 (남은 것이 없으면 0) */
        long remove(UUID t, String src) {
            Map<String, Long> s = m.get(t);
            if (s == null) return 0;
            s.remove(src);
            long now = System.currentTimeMillis();
            s.values().removeIf(u -> u <= now);
            if (s.isEmpty()) { m.remove(t); return 0; }
            return Collections.max(s.values());
        }
        void clear() { m.clear(); }
    }
    private static final Sources SRC_ROOT = new Sources(), SRC_HOLD = new Sources(), SRC_SAFE = new Sources(), SRC_DISARM = new Sources(), SRC_SEAL = new Sources();
    /** 지금 상태를 거는 곳 (as 안에서만 바뀜). 따로 정하지 않은 것은 "?" */
    private static String curSrc = "?";
    private static String src() { return curSrc; }

    /** src 이름으로 상태를 검 (이동 불가·꼼짝 못함·피해 무시·공격 불가·봉인). 나중에 clearFrom(t, src) 로 이것만 풀 수 있음 */
    public static void as(String src, Runnable r) {
        String before = curSrc; curSrc = src;
        try { r.run(); } finally { curSrc = before; }
    }

    /** src 가 건 피해 무시만 풂 */
    public static void unsafeFrom(Entity t, String src) {
        long sf = SRC_SAFE.remove(t.getUniqueId(), src);
        if (sf <= System.currentTimeMillis()) SAFE.remove(t.getUniqueId()); else SAFE.put(t.getUniqueId(), sf);
    }

    /** src 가 건 이동 불가·꼼짝 못함·피해 무시·공격 불가·봉인만 풂. 다른 곳에서 건 것은 남은 시간 그대로 */
    public static void clearFrom(LivingEntity t, String src) {
        UUID id = t.getUniqueId();
        long now = System.currentTimeMillis();
        long r = SRC_ROOT.remove(id, src);
        if (r <= now) unroot(t); else ROOT.put(id, r);
        long h = SRC_HOLD.remove(id, src);
        Hold old = HOLD.get(id);
        if (h <= now) HOLD.remove(id); else if (old != null) HOLD.put(id, new Hold(old.at, h, old.safe));
        long sf = SRC_SAFE.remove(id, src);
        if (sf <= now) SAFE.remove(id); else SAFE.put(id, sf);
        long d = SRC_DISARM.remove(id, src);
        if (d <= now) DISARM.remove(id); else DISARM.put(id, d);
        long sl = SRC_SEAL.remove(id, src);
        if (t instanceof Player q) { pl().abilities().silence(q, 0); if (sl > now) pl().abilities().silence(q, (sl - now) / 1000.0); }
    }

    /** 건 효과 기록: 세기·끝 시각, 걸기 전에 다른 곳에서 걸어 둔 같은 효과 */
    private record Stamp(int amp, long until, PotionEffect before, long beforeAt) {}
    private static final Map<String, Stamp> STAMPS = new HashMap<>();
    private static String stampKey(String src, Entity t, PotionEffectType type) { return src + "|" + t.getUniqueId() + "|" + type.getKey().getKey(); }

    /** src 이름으로 효과를 검. 나중에 clearEffect 로 이것만 지울 수 있음 (다른 곳에서 걸어 둔 같은 효과는 남은 시간대로 되돌아옴) */
    public static void effectFrom(String src, LivingEntity t, PotionEffectType type, double sec, int level) {
        String k = stampKey(src, t, type);
        Stamp old = STAMPS.get(k);
        PotionEffect cur = t.getPotionEffect(type);
        PotionEffect before; long at;
        if (old != null && cur != null && mine(cur, old)) { before = old.before; at = old.beforeAt; } // 내가 건 것을 다시 걸면 처음 기록 그대로
        else { before = cur; at = System.currentTimeMillis(); }
        int ticks = (int) (sec * 20);
        t.addPotionEffect(new PotionEffect(type, ticks, level - 1));
        STAMPS.put(k, new Stamp(level - 1, System.currentTimeMillis() + ticks * 50L, before, at));
    }

    private static boolean mine(PotionEffect cur, Stamp s) {
        if (cur.isInfinite() || cur.getAmplifier() != s.amp) return false;
        return Math.abs(cur.getDuration() * 50L - (s.until - System.currentTimeMillis())) <= 1500;
    }

    /** src 가 건 효과만 지움. 그 뒤에 다른 곳에서 덮어 건 효과면 그대로 둠 */
    public static void clearEffect(String src, LivingEntity t, PotionEffectType type) {
        Stamp s = STAMPS.remove(stampKey(src, t, type));
        if (s == null) return;
        PotionEffect cur = t.getPotionEffect(type);
        if (cur == null || !mine(cur, s)) return;
        t.removePotionEffect(type);
        PotionEffect b = s.before;
        if (b == null) return;
        if (b.isInfinite()) { t.addPotionEffect(b); return; }
        int left = b.getDuration() - (int) ((System.currentTimeMillis() - s.beforeAt) / 50);
        if (left > 0) t.addPotionEffect(new PotionEffect(b.getType(), left, b.getAmplifier(), b.isAmbient(), b.hasParticles(), b.hasIcon()));
    }

    // ===================== 출혈 =====================

    /** 1.6.0: 건 때부터 1초마다 정확히 sec 번 (전역 1초 박자에 맞추면 3번이 4번이 될 때가 있었음) */
    private static final class Bleed { final UUID by; final double perSec; long next; int left; Bleed(UUID by, double perSec, long next, int left) { this.by = by; this.perSec = perSec; this.next = next; this.left = left; } }
    private static final Map<UUID, Bleed> BLEED = new HashMap<>();
    /** 1초마다 perSec 피해, sec 초 동안 (다시 걸면 시간만 새로) */
    public static void bleed(Player by, LivingEntity t, double perSec, double sec) {
        listen();
        Bleed old = BLEED.get(t.getUniqueId()); // 다시 걸면 시간만 새로 (도는 박자는 그대로)
        BLEED.put(t.getUniqueId(), new Bleed(by.getUniqueId(), perSec, old != null && old.left > 0 ? old.next : System.currentTimeMillis() + 1000, (int) Math.round(sec)));
    }

    // ===================== 시간 제한 속성 · 경기 동안 속성 =====================

    private record Mod(Attribute at, double amount, AttributeModifier.Operation op, long until) {}
    private static final Map<UUID, Map<String, Mod>> MODS = new HashMap<>();

    /** sec 초 동안 속성 (sec <= 0 이면 경기가 끝날 때까지, 재접속·부활 뒤에도 다시 걸림) */
    public static void attr(LivingEntity t, Attribute at, String key, double amount, AttributeModifier.Operation op, double sec) {
        listen();
        Attrs.add(t, at, key, amount, op);
        MODS.computeIfAbsent(t.getUniqueId(), k -> new HashMap<>()).put(key, new Mod(at, amount, op, sec <= 0 ? Long.MAX_VALUE : System.currentTimeMillis() + (long) (sec * 1000)));
    }
    public static void unattr(LivingEntity t, String key) {
        Map<String, Mod> m = MODS.get(t.getUniqueId());
        Mod x = m != null ? m.remove(key) : null;
        if (x != null) Attrs.remove(t, x.at, key);
    }
    /** 지금 걸린 값 (없으면 0) */
    public static double attrAmount(Entity t, String key) {
        Map<String, Mod> m = MODS.get(t.getUniqueId());
        Mod x = m != null ? m.get(key) : null;
        return x == null ? 0 : x.amount;
    }

    /** 방어구 효과를 frac(0~1) 만큼 줄임 (1 = 아무 효과 없음) */
    public static void armorCut(LivingEntity t, String key, double frac, double sec) {
        attr(t, Attribute.GENERIC_ARMOR, key, -frac, AttributeModifier.Operation.MULTIPLY_SCALAR_1, sec);
        attr(t, Attribute.GENERIC_ARMOR_TOUGHNESS, key + "_t", -frac, AttributeModifier.Operation.MULTIPLY_SCALAR_1, sec);
    }
    public static void armorUncut(LivingEntity t, String key) { unattr(t, key); unattr(t, key + "_t"); }

    /** 접속·부활 뒤 (Attrs.strip 다음): 남은 시간이 있는 속성·상태를 다시 걸기 */
    public static void reapply(Player p) {
        Map<String, Mod> m = MODS.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        if (m != null) for (Map.Entry<String, Mod> e : new ArrayList<>(m.entrySet())) {
            if (e.getValue().until <= now) { m.remove(e.getKey()); continue; }
            Attrs.add(p, e.getValue().at, e.getKey(), e.getValue().amount, e.getValue().op);
        }
        if (rooted(p)) {
            Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, ROOT_SPEED, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            Attrs.add(p, Attribute.GENERIC_JUMP_STRENGTH, ROOT_JUMP, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        }
        if (HIDDEN.containsKey(p.getUniqueId())) applyHide(p);
    }

    // ===================== 회복 불가 =====================

    private static final Map<UUID, Long> NOHEAL = new HashMap<>();
    /** sec 초 동안 어떤 방법으로도 회복 안 됨 */
    public static void noHeal(LivingEntity t, double sec) { listen(); NOHEAL.merge(t.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000), Math::max); }
    public static void allowHeal(Entity t) { NOHEAL.remove(t.getUniqueId()); }
    public static boolean noHeal(Entity t) { return !NOHEAL.isEmpty() && NOHEAL.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** 자연 회복만 막는 조건 (놀부) */
    private static final List<java.util.function.Predicate<Player>> NO_REGEN = new ArrayList<>();
    public static void noRegen(java.util.function.Predicate<Player> rule) { listen(); NO_REGEN.add(rule); }
    /** 자연 회복(플러그인 자연 회복·배부름 회복)을 막을지 */
    public static boolean blockRegen(Player p) {
        if (noHeal(p)) return true;
        for (var r : NO_REGEN) if (r.test(p)) return true;
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (noHeal(e.getEntity())) { e.setCancelled(true); return; }
        if (e.getEntity() instanceof Player p && (e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED || e.getRegainReason() == EntityRegainHealthEvent.RegainReason.REGEN) && blockRegen(p)) e.setCancelled(true);
    }

    // ===================== 나에게만 보이는 표시 =====================

    private static final Map<UUID, Map<UUID, Long>> GLOW = new HashMap<>();
    /** viewer 에게만 target 주위에 노란 입자 테두리 (Spigot 은 한 사람에게만 발광을 줄 수 없음) */
    public static void glowFor(Player viewer, Entity target, double sec) {
        listen();
        GLOW.computeIfAbsent(viewer.getUniqueId(), k -> new HashMap<>()).merge(target.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000), Math::max);
    }
    public static void unglow(Player viewer, Entity target) { Map<UUID, Long> m = GLOW.get(viewer.getUniqueId()); if (m != null) m.remove(target.getUniqueId()); }
    private static final Particle.DustOptions MARK = new Particle.DustOptions(Color.YELLOW, 1.0f);
    private static void drawMark(Player v, Entity t) {
        Location b = t.getLocation();
        double h = t.getHeight();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            v.spawnParticle(Particle.DUST, b.getX() + Math.cos(a) * 0.45, b.getY() + h + 0.25, b.getZ() + Math.sin(a) * 0.45, 1, 0, 0, 0, 0, MARK);
        }
        for (double y = 0.1; y < h; y += 0.45) v.spawnParticle(Particle.DUST, b.getX(), b.getY() + y, b.getZ(), 1, 0.3, 0, 0.3, 0, MARK);
    }

    // ===================== 이름표 숨김 =====================

    private static final Map<UUID, String> HIDDEN = new HashMap<>(); // 원래 팀 이름 ("" = 팀 없음)
    private static final Map<UUID, Long> HIDE_UNTIL = new HashMap<>();
    /** 이름표를 다른 사람에게 안 보이게 (sec <= 0 이면 직접 풀 때까지) */
    public static void hideName(Player p, double sec) {
        listen();
        if (!HIDDEN.containsKey(p.getUniqueId())) {
            Team now = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(p.getName());
            HIDDEN.put(p.getUniqueId(), now == null ? "" : now.getName());
        }
        HIDE_UNTIL.put(p.getUniqueId(), sec <= 0 ? Long.MAX_VALUE : Math.max(HIDE_UNTIL.getOrDefault(p.getUniqueId(), 0L), System.currentTimeMillis() + (long) (sec * 1000)));
        applyHide(p);
    }
    private static void applyHide(Player p) {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        String base = HIDDEN.getOrDefault(p.getUniqueId(), "");
        Team orig = base.isEmpty() ? null : sb.getTeam(base);
        String name = orig != null && base.startsWith("ya_") ? "ya_h" + base.substring(3) : "ya_hide";
        Team h = sb.getTeam(name);
        if (h == null) {
            h = sb.registerNewTeam(name);
            if (orig != null) {
                h.setColor(orig.getColor()); h.setPrefix(orig.getPrefix()); h.setSuffix(orig.getSuffix());
                h.setAllowFriendlyFire(orig.allowFriendlyFire()); h.setCanSeeFriendlyInvisibles(orig.canSeeFriendlyInvisibles());
                h.setOption(Team.Option.COLLISION_RULE, orig.getOption(Team.Option.COLLISION_RULE));
            }
            h.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        }
        if (!h.hasEntry(p.getName())) h.addEntry(p.getName());
    }
    public static void showName(Player p) {
        String base = HIDDEN.remove(p.getUniqueId());
        HIDE_UNTIL.remove(p.getUniqueId());
        if (base == null) return;
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team now = sb.getEntryTeam(p.getName());
        if (now != null && (now.getName().startsWith("ya_h"))) now.removeEntry(p.getName());
        Team orig = base.isEmpty() ? null : sb.getTeam(base);
        if (orig != null) orig.addEntry(p.getName());
    }
    public static boolean nameHidden(Player p) { return HIDDEN.containsKey(p.getUniqueId()); }

    // ===================== 기록: 죽은 자리 · 받은 피해 · 죽은 플레이어 =====================

    public record Death(Location at, long time, UUID who, String name, boolean player) {}
    private static final List<Death> DEATHS = new ArrayList<>();
    /** 최근 ms 안에 죽은 자리 (플레이어·몹) */
    public static List<Death> deathsSince(long ms) {
        long from = System.currentTimeMillis() - ms;
        List<Death> l = new ArrayList<>();
        for (Death d : DEATHS) if (d.time >= from) l.add(d);
        return l;
    }
    /** 이번 경기에서 죽은 플레이어 (같은 사람은 한 번, 마지막 자리) */
    public static List<Death> deadPlayers() {
        Map<UUID, Death> m = new LinkedHashMap<>();
        for (Death d : DEATHS) if (d.player) m.put(d.who, d);
        return new ArrayList<>(m.values());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent e) {
        if (!pl().game().running()) return;
        LivingEntity t = e.getEntity();
        if (t instanceof ArmorStand) return;
        noteDeath(t);
    }

    /** 1.6.9: 죽은 자리 기록 (싸우다 나가 탈락한 사람은 나간 자리) */
    public static void noteDeath(LivingEntity t) {
        DEATHS.add(new Death(t.getLocation().clone(), System.currentTimeMillis(), t.getUniqueId(), t.getName(), t instanceof Player));
        if (DEATHS.size() > 400) DEATHS.remove(0);
    }

    private record Hurt(long time, double amount) {}
    private static final Map<UUID, Deque<Hurt>> HURT = new HashMap<>();
    /** 최근 ms 동안 p 가 실제로 받은 피해 합 */
    public static double damageTaken(Player p, long ms) {
        Deque<Hurt> d = HURT.get(p.getUniqueId());
        if (d == null) return 0;
        long from = System.currentTimeMillis() - ms;
        double s = 0;
        for (Hurt h : d) if (h.time >= from) s += h.amount;
        return s;
    }

    /** 피해 기록 (받은 피해를 쓰는 능력이 켰을 때만) */
    private static final Set<UUID> WATCH_HURT = new HashSet<>();
    public static void watchHurt(Player p) { listen(); WATCH_HURT.add(p.getUniqueId()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !WATCH_HURT.contains(p.getUniqueId())) return;
        Deque<Hurt> d = HURT.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
        d.addLast(new Hurt(System.currentTimeMillis(), Math.min(e.getFinalDamage(), p.getHealth() + p.getAbsorptionAmount())));
        while (d.size() > 60) d.removeFirst();
    }

    // ===================== 막기 (피해·공격·이동) =====================

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSafe(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        if (untouchable(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent e) {
        if (DISARM.isEmpty()) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
        if (d != e.getEntity() && disarmed(d) && !Ability.dealing()) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBow(EntityShootBowEvent e) { if (disarmed(e.getEntity())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent) return;
        if (!ROOT.isEmpty() && e.getTo() != null) { // 1.6.0: 이동 불가 = 옆으로 못 움직임 (떨어지는 것은 됨). 속성만으로는 막히지 않는 클라이언트도 막음
            Long r = ROOT.get(e.getPlayer().getUniqueId());
            if (r != null && r > System.currentTimeMillis() && (e.getFrom().getX() != e.getTo().getX() || e.getFrom().getZ() != e.getTo().getZ())) {
                Location to = e.getTo().clone(); to.setX(e.getFrom().getX()); to.setZ(e.getFrom().getZ()); if (to.getY() > e.getFrom().getY()) to.setY(e.getFrom().getY()); e.setTo(to);
            }
        }
        if (HOLD.isEmpty()) return;
        Hold h = HOLD.get(e.getPlayer().getUniqueId());
        if (h == null || h.until <= System.currentTimeMillis() || e.getTo() == null) return;
        Location b = e.getTo();
        if (b.getWorld() != h.at.getWorld() || b.distanceSquared(h.at) > 1.0E-4)
            e.setTo(new Location(h.at.getWorld(), h.at.getX(), h.at.getY(), h.at.getZ(), b.getYaw(), b.getPitch()));
    }

    // ===================== 타이머 =====================

    private static void run() {
        tick++;
        long now = System.currentTimeMillis();
        if (!ROOT.isEmpty()) ROOT.entrySet().removeIf(en -> {
            if (en.getValue() > now) return false;
            Entity t = Bukkit.getEntity(en.getKey());
            if (t instanceof LivingEntity l) { Attrs.remove(l, Attribute.GENERIC_MOVEMENT_SPEED, ROOT_SPEED); Attrs.remove(l, Attribute.GENERIC_JUMP_STRENGTH, ROOT_JUMP); }
            return true;
        });
        if (!HOLD.isEmpty()) HOLD.entrySet().removeIf(en -> {
            if (en.getValue().until <= now) return true;
            Entity t = Bukkit.getEntity(en.getKey());
            if (t == null || t.isDead()) return true;
            if (!(t instanceof Player) && t.getLocation().distanceSquared(en.getValue().at) > 0.01) t.teleport(en.getValue().at);
            t.setVelocity(new org.bukkit.util.Vector());
            return false;
        });
        if (!DISARM.isEmpty() && tick % 20 == 0) DISARM.values().removeIf(u -> u <= now);
        if (!SAFE.isEmpty() && tick % 20 == 0) SAFE.values().removeIf(u -> u <= now);
        if (!NOHEAL.isEmpty() && tick % 20 == 0) NOHEAL.values().removeIf(u -> u <= now);
        if (!BLEED.isEmpty()) BLEED.entrySet().removeIf(en -> {
            Bleed b = en.getValue();
            Entity t = Bukkit.getEntity(en.getKey());
            Player by = Bukkit.getPlayer(b.by);
            if (b.left <= 0 || !(t instanceof LivingEntity l) || l.isDead() || by == null) return true;
            if (now < b.next - 25) return false;
            b.next += 1000; b.left--;
            l.getWorld().spawnParticle(Particle.BLOCK, l.getLocation().add(0, 1, 0), 10, 0.25, 0.4, 0.25, 0, Material.REDSTONE_BLOCK.createBlockData());
            Ability.skillHurt(by, l, b.perSec, false);
            return b.left <= 0;
        });
        if (!MODS.isEmpty() && tick % 5 == 0) MODS.values().removeIf(Map::isEmpty); // 1.6.2: 빈 칸이 쌓이지 않게
        if (!MODS.isEmpty() && tick % 5 == 0) for (Map.Entry<UUID, Map<String, Mod>> en : MODS.entrySet()) {
            Map<String, Mod> m = en.getValue();
            if (m.isEmpty()) continue;
            Entity t = Bukkit.getEntity(en.getKey());
            m.entrySet().removeIf(x -> {
                if (x.getValue().until > now) return false;
                if (t instanceof LivingEntity l) Attrs.remove(l, x.getValue().at, x.getKey());
                return true;
            });
        }
        if (!GLOW.isEmpty() && tick % 5 == 0) GLOW.entrySet().removeIf(en -> {
            Player v = Bukkit.getPlayer(en.getKey());
            if (v == null) return true;
            en.getValue().entrySet().removeIf(x -> {
                Entity t = Bukkit.getEntity(x.getKey());
                if (x.getValue() <= now || t == null || t.isDead() || (t instanceof Player q && q.getGameMode() == GameMode.SPECTATOR)) return true;
                if (t.getWorld() == v.getWorld()) drawMark(v, t);
                return false;
            });
            return en.getValue().isEmpty();
        });
        if (!HIDE_UNTIL.isEmpty() && tick % 10 == 0) for (UUID u : new ArrayList<>(HIDE_UNTIL.keySet())) {
            if (HIDE_UNTIL.get(u) > now) continue;
            Player p = Bukkit.getPlayer(u);
            if (p != null) showName(p); else HIDE_UNTIL.remove(u);
        }
    }

    // ===================== 공격 대기시간 =====================

    /** 공격 딜레이 없음(옛날전투, 기본) 설정인지 */
    public static boolean noDelay() { return pl().getConfig().getBoolean("옛날전투", true); }

    /**
     * 1.6.0 공격 대기시간 줄이기 (과부하·전투 자극제·잰손·베오울프). 공격 딜레이 없음이면 방금 맞은 적의 무적 시간(0.5초)을 frac 만큼 줄임
     * (0.5 = 절반). 공격 딜레이가 있으면 아무것도 안 함 (그때는 attackSpeed 로 공격 속도를 올림)
     */
    public static void quickHit(LivingEntity t, double frac) {
        if (!noDelay() || frac <= 0) return;
        int left = 10 + (int) Math.ceil(10 * (1 - Math.min(1, frac))) - 1; // 무적 시간이 10틱(0.5초) 넘게 남아 있는 동안 피해가 막힘
        Bukkit.getScheduler().runTask(pl(), () -> { if (t.isValid() && t.getNoDamageTicks() > left) t.setNoDamageTicks(left); });
    }

    /** 공격 딜레이가 있을 때만 sec 초 동안 공격 속도 +frac (1 이상이면 대기시간 없음) */
    public static void attackSpeed(Player p, String key, double frac, double sec) {
        if (noDelay()) return;
        if (frac >= 1) attr(p, Attribute.GENERIC_ATTACK_SPEED, key, 1024, AttributeModifier.Operation.ADD_NUMBER, sec);
        else attr(p, Attribute.GENERIC_ATTACK_SPEED, key, frac, AttributeModifier.Operation.MULTIPLY_SCALAR_1, sec);
    }

    /** 경기 종료·/ya stop·능력 모두 회수: 모두 풀기 */
    public static void clearAll() {
        for (UUID u : ROOT.keySet()) if (Bukkit.getEntity(u) instanceof LivingEntity l) { Attrs.remove(l, Attribute.GENERIC_MOVEMENT_SPEED, ROOT_SPEED); Attrs.remove(l, Attribute.GENERIC_JUMP_STRENGTH, ROOT_JUMP); }
        ROOT.clear(); HOLD.clear(); SAFE.clear(); DISARM.clear(); BLEED.clear(); NOHEAL.clear(); GLOW.clear();
        SRC_ROOT.clear(); SRC_HOLD.clear(); SRC_SAFE.clear(); SRC_DISARM.clear(); SRC_SEAL.clear(); STAMPS.clear(); // 1.6.6
        for (Map.Entry<UUID, Map<String, Mod>> en : MODS.entrySet())
            if (Bukkit.getEntity(en.getKey()) instanceof LivingEntity l) for (Map.Entry<String, Mod> x : en.getValue().entrySet()) Attrs.remove(l, x.getValue().at, x.getKey());
        MODS.clear();
        STARVE.clear(); // 1.6.2
        for (UUID u : new ArrayList<>(HIDDEN.keySet())) { Player p = Bukkit.getPlayer(u); if (p != null) showName(p); }
        HIDDEN.clear(); HIDE_UNTIL.clear();
        DEATHS.clear(); HURT.clear(); WATCH_HURT.clear();
        for (Runnable r : CLEAR) try { r.run(); } catch (RuntimeException ex) { pl().getLogger().warning("정리 중 오류: " + ex); }
    }

    /** 능력이 경기 종료 때 따로 정리할 것 (경기 동안 쌓인 값 등) */
    private static final List<Runnable> CLEAR = new ArrayList<>();
    public static void onClear(Runnable r) { CLEAR.add(r); }

    /** 1.6.1: 경기 진행이 옮기는 순간이동(최종 구역·자기장·부활·관리자). 닻·사신 결투장이 막지 않음 */
    private static boolean systemTp;
    public static boolean systemTeleporting() { return systemTp; }
    public static boolean systemTeleport(org.bukkit.entity.Entity e, Location to) {
        boolean before = systemTp; systemTp = true;
        try { return e.teleport(to); } finally { systemTp = before; }
    }

    /** 1.6.0: 블록을 되돌린 뒤 c 근처에서 블록 속에 낀 엔티티를 가장 가까운 빈 곳으로 */
    public static void unstick(Location c, double r) {
        for (Entity e : c.getWorld().getNearbyEntities(c, r + 1, r + 2, r + 1)) {
            if (!(e instanceof LivingEntity l)) continue;
            Location at = l.getLocation();
            if (at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable()) continue;
            Location to = free(at.getBlock().getLocation().add(0.5, 0, 0.5));
            to.setYaw(at.getYaw()); to.setPitch(at.getPitch());
            l.teleport(to);
        }
    }

    /** 1.6.0: 내구도 무한이 꺼져 있을 때만 아이템 내구도를 n 더 닳게 (대장장이·불가사리). 부서지면 없어짐. 바뀌었으면 true */
    public static boolean wear(Player owner, org.bukkit.inventory.EquipmentSlot slot, int n) {
        if (pl().getConfig().getBoolean("내구도무한", true) || n == 0) return false;
        org.bukkit.inventory.ItemStack it = owner.getInventory().getItem(slot);
        if (it == null || !(it.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable d) || it.getType().getMaxDurability() <= 0 || d.isUnbreakable()) return false;
        int dmg = Math.max(0, d.getDamage() + n);
        if (dmg >= it.getType().getMaxDurability()) { owner.getInventory().setItem(slot, null); owner.playSound(owner.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f); return true; }
        d.setDamage(dmg);
        it.setItemMeta(d);
        return true;
    }

    /** 1.6.0: 탄탈로스·판도라 허기를 받은 동안은 배고픔 고정에서 뺌 (끝나면 keepFood 가 다시 맞춤) */
    private static final Map<UUID, Long> STARVE = new HashMap<>();
    public static void starve(Player p, double sec) { STARVE.merge(p.getUniqueId(), System.currentTimeMillis() + (long) (sec * 1000), Math::max); }
    public static boolean starving(Player p) { Long u = STARVE.get(p.getUniqueId()); if (u == null) return false; if (u < System.currentTimeMillis()) { STARVE.remove(p.getUniqueId()); return false; } return true; }
    public static void unstarve(Player p) { STARVE.remove(p.getUniqueId()); }

    /** 1.6.0: viewer 기준 target 쪽 화살표 (↑ = 앞) */
    public static String arrow(Player viewer, Location target) {
        org.bukkit.util.Vector d = target.toVector().subtract(viewer.getLocation().toVector());
        double ang = Math.toDegrees(Math.atan2(-d.getX(), d.getZ())) - viewer.getLocation().getYaw();
        ang = ((ang % 360) + 360 + 22.5) % 360;
        return new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"}[(int) (ang / 45) % 8];
    }

    /** 1.6.0: 땅 위 빈 곳 (블록 속이면 위·옆으로 가장 가까운 빈 곳) */
    /** 1.6.2: 능력으로 옮기기. 플레이어는 순간이동 검사(GameListener)가 따로 있고, 몹은 여기서 자기장 안쪽으로 맞춤 */
    public static boolean move(Entity e, Location to) {
        if (!(e instanceof Player)) { Location in = pl().arena().keepInsideMob(to); if (in != null) to = in; }
        return e.teleport(to);
    }

    public static Location free(Location at) {
        World w = at.getWorld();
        for (int r = 0; r <= 4; r++) for (int dy = 0; dy <= 6; dy++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            Location l = at.clone().add(dx, dy, dz);
            if (l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable() && w.getWorldBorder().isInside(l)) return l;
        }
        // 1.6.2: 근처에 빈 곳이 없으면 원래 자리(블록 속)를 돌려주지 않고 그 위치 맨 위 블록 위로
        Location top = at.clone(); top.setY(w.getHighestBlockYAt(at.getBlockX(), at.getBlockZ()) + 1);
        return top.getBlock().isPassable() && top.clone().add(0, 1, 0).getBlock().isPassable() ? top : at;
    }
}
