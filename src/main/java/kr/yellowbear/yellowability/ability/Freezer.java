package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * 상대를 잠시 멈춰 세움 (빙결). 구속만으로는 돌진이나 점프 이동을 못 막아서
 * AbilityListener.onMove 가 플레이어의 위치도 붙잡음.
 */
public final class Freezer {
    private Freezer() {}
    private static final Map<UUID, List<LivingEntity>> FROZEN = new HashMap<>(); // 쓴 사람 → 멈춘 상대

    /** 얼음으로 꽁꽁 (빙결): 시간 정지처럼 자리에 고정, 고개 돌리기·능력은 됨. 얼음 소리·파티클 */
    private static final Map<UUID, org.bukkit.Location> ICE = new HashMap<>(); // 얼린 상대 → 고정 자리
    private static final Map<UUID, Boolean> GRAV = new HashMap<>();
    public static final String ICE_TAG = "ya_ice";
    /** 1.3.1: 지금 얼어 있는지 */
    public static boolean iced(UUID id) { return ICE.containsKey(id); }
    private static org.bukkit.scheduler.BukkitTask iceTask;
    private static int iceTick;
    private static boolean selfTp; // 붙잡으려고 스스로 옮기는 중

    public static void freezeIce(Player by, List<LivingEntity> targets, int ticks) {
        freeze(by, targets, ticks);
        for (LivingEntity t : targets) {
            ICE.put(t.getUniqueId(), t.getLocation());
            GRAV.putIfAbsent(t.getUniqueId(), t.hasGravity());
            if (t instanceof Player && GRAV.get(t.getUniqueId())) t.addScoreboardTag(ICE_TAG); // 1.3.1: 나가거나 서버가 꺼져도 접속할 때 중력을 되돌리게
            t.setGravity(false);
            t.setVelocity(new Vector());
            t.getWorld().playSound(t.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 0.8f);
            t.getWorld().playSound(t.getLocation(), org.bukkit.Sound.BLOCK_GLASS_PLACE, 1f, 0.6f);
        }
        if (iceTask == null) iceTask = Bukkit.getScheduler().runTaskTimer(kr.yellowbear.yellowability.YellowAbility.get(), Freezer::iceTick, 1L, 1L);
    }

    private static void iceTick() {
        iceTick++;
        for (var en : new ArrayList<>(ICE.entrySet())) {
            org.bukkit.entity.Entity e = Bukkit.getEntity(en.getKey());
            if (!(e instanceof LivingEntity t) || t.isDead() || !t.isValid() || !isFrozen(t)) { unIce(en.getKey(), e); continue; }
            org.bukkit.Location at = en.getValue(), now = t.getLocation();
            if (now.getWorld() != at.getWorld() || now.distanceSquared(at) > 1.0E-4) {
                org.bukkit.Location back = at.clone(); back.setYaw(now.getYaw()); back.setPitch(now.getPitch());
                selfTp = true; try { t.teleport(back); } finally { selfTp = false; }
            }
            t.setVelocity(new Vector());
            if (iceTick % 5 == 0) {
                t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 12, 0.35, 0.7, 0.35, 0, org.bukkit.Material.ICE.createBlockData());
                t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 6, 0.4, 0.8, 0.4, 0.01);
            }
            if (iceTick % 20 == 0) t.getWorld().playSound(t.getLocation(), org.bukkit.Sound.BLOCK_POWDER_SNOW_STEP, 0.8f, 0.7f);
        }
        if (ICE.isEmpty() && iceTask != null) { iceTask.cancel(); iceTask = null; }
    }

    private static void unIce(UUID id, org.bukkit.entity.Entity e) {
        ICE.remove(id);
        Boolean g = GRAV.remove(id);
        if (e instanceof LivingEntity t && t.isValid()) {
            t.setGravity(g == null || g);
            t.removeScoreboardTag(ICE_TAG);
            t.setFallDistance(0);
            t.getWorld().playSound(t.getLocation(), org.bukkit.Sound.BLOCK_GLASS_BREAK, 1f, 1.2f);
            t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0, org.bukkit.Material.ICE.createBlockData());
        }
    }

    /** 얼음 고정 중인지 (이동 막기용) */
    public static org.bukkit.Location iceAt(org.bukkit.entity.Entity e) { return ICE.isEmpty() ? null : ICE.get(e.getUniqueId()); }

    /** 남이 옮기면(능력 순간이동·최종 구역 이동) 옮긴 곳에서 계속 얼어 있음 */
    public static void moved(org.bukkit.entity.Entity e, org.bukkit.Location to) { if (!selfTp && ICE.containsKey(e.getUniqueId())) ICE.put(e.getUniqueId(), to.clone()); }

    public static void freeze(Player by, List<LivingEntity> targets, int ticks) {
        release(by);
        List<LivingEntity> list = new ArrayList<>(targets);
        for (LivingEntity t : list) {
            t.setVelocity(new Vector(0, Math.min(0, t.getVelocity().getY()), 0));
            t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 9));
            t.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, ticks, 4));
            Attrs.add(t, Attribute.GENERIC_JUMP_STRENGTH, "freeze_jump", -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            t.getWorld().spawnParticle(Particle.END_ROD, t.getLocation().add(0, 1, 0), 20, 0.4, 0.8, 0.4, 0);
        }
        FROZEN.put(by.getUniqueId(), list);
        Bukkit.getScheduler().runTaskLater(kr.yellowbear.yellowability.YellowAbility.get(), () -> {
            if (FROZEN.get(by.getUniqueId()) == list) release(by);
        }, ticks);
    }

    public static void release(Player by) {
        List<LivingEntity> list = FROZEN.remove(by.getUniqueId());
        if (list == null) return;
        for (LivingEntity t : list) {
            if (isFrozen(t)) continue; // 다른 사람이 아직 멈춰 두고 있음
            if (ICE.containsKey(t.getUniqueId())) unIce(t.getUniqueId(), t);
            Attrs.remove(t, Attribute.GENERIC_JUMP_STRENGTH, "freeze_jump");
            t.removePotionEffect(PotionEffectType.SLOWNESS);
            t.removePotionEffect(PotionEffectType.MINING_FATIGUE);
        }
    }

    public static boolean isFrozen(LivingEntity t) {
        if (FROZEN.isEmpty()) return false;
        for (List<LivingEntity> l : FROZEN.values()) for (LivingEntity x : l) if (x.getUniqueId().equals(t.getUniqueId())) return true;
        return false;
    }
}
