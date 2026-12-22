package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * 시간 정지에 걸린 상대를 그 자리·그 자세로 붙잡음. 공중이면 공중에 그대로, 시선도 고정, 행동도 모두 막음.
 * 플레이어의 중력·걷는 속도는 저장 파일에 남는 값이라, 서버가 갑자기 꺼졌을 때를 위해 꼬리표(TAG)를 붙여 두고 접속할 때 되돌림.
 */
public final class TimeLock implements Listener {
    private static final String TAG = "ya_timelock";
    private static final Map<UUID, Lock> LOCKS = new HashMap<>();
    private static BukkitTask task;

    private static final class Lock {
        final LivingEntity who; UUID by; Location at; long end; // end: 남은 틱
        final boolean gravity, ai; final float walk;
        Lock(LivingEntity who) {
            this.who = who; at = who.getLocation(); gravity = who.hasGravity(); ai = who.hasAI();
            walk = who instanceof Player p ? p.getWalkSpeed() : 0;
        }
    }

    public static boolean locked(org.bukkit.entity.Entity e) { return !LOCKS.isEmpty() && LOCKS.containsKey(e.getUniqueId()); }

    public static void lock(Player by, List<LivingEntity> targets, int ticks) {
        for (LivingEntity t : targets) {
            if (t.isInsideVehicle()) t.leaveVehicle();
            Lock l = LOCKS.computeIfAbsent(t.getUniqueId(), k -> new Lock(t));
            l.by = by.getUniqueId();
            l.end = Math.max(l.end, ticks);
            t.addScoreboardTag(TAG);
            t.setGravity(false);
            t.setVelocity(new Vector());
            if (t instanceof Player p) {
                p.setGliding(false);
                p.setWalkSpeed(0); // 화면 떨림을 줄임 (속도 0 이면 시야가 좁아지지도 않음)
                Attrs.add(p, Attribute.GENERIC_JUMP_STRENGTH, "timelock_jump", -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            } else t.setAI(false);
            t.getWorld().spawnParticle(Particle.END_ROD, t.getLocation().add(0, 1, 0), 20, 0.4, 0.8, 0.4, 0);
        }
        if (task == null && !LOCKS.isEmpty()) task = Bukkit.getScheduler().runTaskTimer(YellowAbility.get(), TimeLock::tick, 1L, 1L);
    }

    private static void tick() {
        for (Lock l : new ArrayList<>(LOCKS.values())) {
            if (--l.end < 0 || l.who.isDead() || !l.who.isValid()) { free(l.who); continue; }
            Location now = l.who.getLocation();
            if (!same(now, l.at)) l.who.teleport(l.at);
        }
        if (LOCKS.isEmpty() && task != null) { task.cancel(); task = null; }
    }

    private static boolean same(Location a, Location b) {
        return a.getWorld() == b.getWorld() && a.distanceSquared(b) < 1.0E-4
                && Math.abs(Math.IEEEremainder(a.getYaw() - b.getYaw(), 360)) < 0.1 && Math.abs(a.getPitch() - b.getPitch()) < 0.1;
    }

    /** 이 상대를 풀어 줌 */
    public static void free(LivingEntity t) {
        Lock l = LOCKS.remove(t.getUniqueId());
        if (l == null) return;
        t.removeScoreboardTag(TAG);
        t.setGravity(l.gravity);
        t.setVelocity(new Vector());
        t.setFallDistance(0); // 떨어지는 피해는 멈춰 있던 높이부터 새로 셈
        if (t instanceof Player p) {
            p.setWalkSpeed(l.walk);
            Attrs.remove(p, Attribute.GENERIC_JUMP_STRENGTH, "timelock_jump");
        } else t.setAI(l.ai);
    }

    /** 이 사람이 멈춘 상대를 모두 풀어 줌 */
    public static void release(UUID by) { for (Lock l : new ArrayList<>(LOCKS.values())) if (l.by.equals(by)) free(l.who); }

    public static void freeAll() { for (Lock l : new ArrayList<>(LOCKS.values())) free(l.who); }

    // ---------- 멈춘 동안 막는 것 ----------
    private static void stop(Cancellable e, org.bukkit.entity.Entity who) { if (locked(who)) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent) return;
        Lock l = LOCKS.get(e.getPlayer().getUniqueId());
        if (l != null && e.getTo() != null && !same(e.getTo(), l.at)) e.setTo(l.at.clone());
    }

    /** 최종 구역 이동·자리바꿈처럼 남이 옮기면 옮긴 곳에서 계속 멈춤 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Lock l = LOCKS.get(e.getPlayer().getUniqueId());
        if (l != null && e.getTo() != null && !same(e.getTo(), l.at)) l.at = e.getTo().clone();
    }

    @EventHandler(ignoreCancelled = true) public void onVelocity(PlayerVelocityEvent e) { if (locked(e.getPlayer())) e.setVelocity(new Vector()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onInteract(PlayerInteractEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onInteractEntity(PlayerInteractEntityEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onBreak(BlockBreakEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onPlace(BlockPlaceEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDig(BlockDamageEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onEat(PlayerItemConsumeEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDrop(PlayerDropItemEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onSwap(PlayerSwapHandItemsEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onSlot(PlayerItemHeldEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onClick(InventoryClickEvent e) { stop(e, e.getWhoClicked()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDrag(InventoryDragEvent e) { stop(e, e.getWhoClicked()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onBow(EntityShootBowEvent e) {
        if (!locked(e.getEntity())) return;
        e.setCancelled(true);
        // 막아도 화살은 이미 빠진 뒤라 돌려줌 (무한 활·크리에이티브는 원래 안 빠짐)
        var arrow = e.getConsumable();
        if (!(e.getEntity() instanceof Player p) || arrow == null || arrow.getType().isAir() || p.getGameMode() == org.bukkit.GameMode.CREATIVE) return;
        if (e.getBow() == null || e.getBow().getType() != org.bukkit.Material.BOW) return;
        if (arrow.getType() == org.bukkit.Material.ARROW && e.getBow().containsEnchantment(org.bukkit.enchantments.Enchantment.INFINITY)) return;
        var back = arrow.clone();
        back.setAmount(1);
        Bukkit.getScheduler().runTask(YellowAbility.get(), () -> p.getInventory().addItem(back));
    }
    @EventHandler(priority = EventPriority.LOWEST) public void onGlide(EntityToggleGlideEvent e) { stop(e, e.getEntity()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onSneak(PlayerToggleSneakEvent e) { stop(e, e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onThrow(ProjectileLaunchEvent e) {
        if (e.getEntity() instanceof Projectile pr && pr.getShooter() instanceof Player p) stop(e, p);
    }
    /** 직접 때리는 것만. 멈추기 전에 쏜 화살은 그대로 날아감 */
    @EventHandler(priority = EventPriority.LOWEST) public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof LivingEntity l && !Ability.dealing()) stop(e, l);
    }

    @EventHandler(priority = EventPriority.LOWEST) public void onQuit(PlayerQuitEvent e) { free(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDeath(EntityDeathEvent e) { free(e.getEntity()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.getScoreboardTags().contains(TAG) || locked(p)) return;
        p.removeScoreboardTag(TAG);
        p.setGravity(true);
        p.setWalkSpeed(0.2f);
    }
}
