package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import kr.yellowbear.yellowability.ability.Freezer;
import kr.yellowbear.yellowability.ability.Trigger;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;

/** 능력 발동(철괴·금괴 + 타격/좌클릭/우클릭)과 패시브 연결 */
public class AbilityListener implements Listener {
    private final YellowAbility plugin;
    private static AbilityListener INSTANCE; // 1.6.9: 싸우다 나감 처치에서 처치 효과를 부르려고
    public static AbilityListener get() { return INSTANCE; }
    public AbilityListener(YellowAbility plugin) { this.plugin = plugin; INSTANCE = this; }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Ability a = plugin.abilities().skillOf(p);
        if (a == null || !a.usesItem(p.getInventory().getItemInMainHand().getType())) return;
        Action act = e.getAction();
        if (act == Action.LEFT_CLICK_AIR || act == Action.LEFT_CLICK_BLOCK)
            plugin.abilities().tryUse(p, Trigger.LEFT_CLICK, null, null);
        else if (act == Action.RIGHT_CLICK_AIR || act == Action.RIGHT_CLICK_BLOCK) {
            plugin.abilities().tryUse(p, Trigger.RIGHT_CLICK, null, null);
            if (act == Action.RIGHT_CLICK_BLOCK && a.trigger == Trigger.RIGHT_CLICK) e.setCancelled(true);
        }
    }

    /**
     * 가까운 상대를 겨누고 휘둘렀는데 타격이 안 들어가면(방금 맞은 직후 등) 서버는 좌클릭도 타격도 알려 주지 않음.
     * 그때도 좌클릭·타격 능력이 나가게 휘두르기를 직접 확인. 타격·좌클릭과 겹치면 tryUse 가 한 번만 처리
     */
    @EventHandler(ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent e) {
        Player p = e.getPlayer();
        Ability a = plugin.abilities().skillOf(p);
        boolean left2 = a != null && a.trigger != Trigger.LEFT_CLICK && a.trigger != Trigger.HIT && (a.triggers(Trigger.LEFT_CLICK) || a.secondTrigger() == Trigger.LEFT_CLICK); // 1.5.0: 좌클릭이 두 번째 기술인 능력(거미·위더)
        if (a == null || (a.trigger != Trigger.LEFT_CLICK && a.trigger != Trigger.HIT && !left2) || !a.usesItem(p.getInventory().getItemInMainHand().getType())) return;
        Location eye = p.getEyeLocation();
        if (a.trigger == Trigger.HIT) { // 손이 닿는 거리의 적이 방금 맞아 무적 시간일 때만 (아니면 onHit 이 처리)
            var r = p.getWorld().rayTrace(eye, eye.getDirection(), 3, org.bukkit.FluidCollisionMode.NEVER, true, 0.1,
                    t -> t != p && t instanceof LivingEntity l && !(t instanceof ArmorStand) && !l.isDead()
                            && !(t instanceof Player q && q.getGameMode() == GameMode.SPECTATOR) && plugin.game().canHarm(p, l));
            if (r != null && r.getHitEntity() instanceof LivingEntity t && t.getNoDamageTicks() > t.getMaximumNoDamageTicks() / 2)
                plugin.abilities().tryUse(p, Trigger.HIT, t, null);
            return;
        }
        boolean web = false; // 1.5.0: 거미에게는 가까운 거미줄이 공기로 보여, 거미줄을 겨눈 좌클릭을 서버가 블록 치기로 보고 알려 주지 않음
        if (left2) { var b = p.getTargetBlockExact(5, org.bukkit.FluidCollisionMode.NEVER); web = b != null && b.getType() == org.bukkit.Material.COBWEB; }
        if (web || p.getWorld().rayTraceEntities(eye, eye.getDirection(), 6, 0.2, t -> t != p && t instanceof LivingEntity) != null)
            plugin.abilities().tryUse(p, Trigger.LEFT_CLICK, null, null);
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        LivingEntity t = e.getRightClicked() instanceof LivingEntity le ? le : null;
        plugin.abilities().tryUse(e.getPlayer(), Trigger.RIGHT_CLICK, t, null);
    }

    /** 빙결로 얼어 있으면 일반 근접 공격은 막음 (타격으로 쓰는 능력을 능력 아이템으로 쓰는 것만 됨) */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onIcedHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || Freezer.iceAt(p) == null || kr.yellowbear.yellowability.ability.Ability.dealing()) return;
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        Ability a = plugin.abilities().skillOf(p);
        boolean skill = a != null && (a.trigger == Trigger.HIT || a.trigger == Trigger.LEFT_CLICK) && a.usesItem(p.getInventory().getItemInMainHand().getType()) && plugin.abilities().cooldownLeft(p) <= 0;
        if (!skill) e.setCancelled(true);
    }

    /** 빙결로 얼어 있으면 일반 활 쏘기는 막고 화살을 돌려줌 (활 능력을 쿨타임이 아닐 때 쏘는 것만 됨) */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onIcedShoot(org.bukkit.event.entity.EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || Freezer.iceAt(p) == null) return;
        Ability a = plugin.abilities().skillOf(p);
        if (a != null && a.trigger == Trigger.BOW_SHOOT && plugin.abilities().cooldownLeft(p) <= 0) return;
        e.setCancelled(true);
        var arrow = e.getConsumable();
        if (arrow == null || arrow.getType().isAir() || p.getGameMode() == GameMode.CREATIVE) return;
        if (e.getBow() != null && arrow.getType() == org.bukkit.Material.ARROW && e.getBow().containsEnchantment(org.bukkit.enchantments.Enchantment.INFINITY)) return;
        var back = arrow.clone(); back.setAmount(1);
        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) p.getInventory().addItem(back); });
    }

    /** 타격 발동 + 공격 패시브. 무적·아군 판정(LOW) 뒤에 실행 */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t)) return;
        if (Ability.dealing() || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        Ability a = plugin.abilities().of(p);
        if (a == null || !plugin.game().canUseAbility(p)) return;
        if (!plugin.game().canHarm(p, t)) return;
        double was = e.getDamage();
        plugin.abilities().tryUse(p, Trigger.HIT, t, e);
        a.onAttack(p, e);
        if (e.getDamage() > was) Ability.addExtra(e, e.getDamage() - was); // 능력이 평타에 더한 피해: 갑옷은 지금 마크 계산으로
    }

    /** 피해가 확정된 뒤 공격 패시브 (흡혈 등) */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDealt(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t) || t instanceof ArmorStand || t == p) return;
        if (Ability.dealing()) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        Ability a = plugin.abilities().of(p);
        if (a == null || t.isDead() || !plugin.game().canUseAbility(p) || !plugin.game().canHarm(p, t)) return;
        a.onDealt(p, t, Math.min(e.getFinalDamage(), t.getHealth()));
    }

    /** 빙결: 옆으로·위로 못 움직임. 떨어지는 것과 고개 돌리기는 그대로 */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e instanceof org.bukkit.event.player.PlayerTeleportEvent) return;
        Location ice = Freezer.iceAt(e.getPlayer());
        if (ice != null && e.getTo() != null) { // 빙결: 완전히 고정, 고개만 돌림
            Location b = e.getTo();
            if (b.getWorld() != ice.getWorld() || b.distanceSquared(ice) > 1.0E-4) e.setTo(new Location(ice.getWorld(), ice.getX(), ice.getY(), ice.getZ(), b.getYaw(), b.getPitch()));
            return;
        }
        if (!Freezer.isFrozen(e.getPlayer())) return;
        Location a = e.getFrom(), b = e.getTo();
        if (b == null || (a.getX() == b.getX() && a.getZ() == b.getZ() && b.getY() <= a.getY())) return;
        e.setTo(new Location(a.getWorld(), a.getX(), Math.min(a.getY(), b.getY()), a.getZ(), b.getYaw(), b.getPitch()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFrozenTeleport(org.bukkit.event.player.PlayerTeleportEvent e) { if (e.getTo() != null && Freezer.iceAt(e.getPlayer()) != null) Freezer.moved(e.getPlayer(), e.getTo()); }

    /** 받는 피해 패시브 */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Ability a = plugin.abilities().of(p);
        if (a == null || !plugin.game().canUseAbility(p)) return;
        a.onDamaged(p, e);
    }

    /** 패시브가 켜진 플레이어의 능력 (준비 시간부터, 아니면 null) */
    private Ability passive(Player p) {
        Ability a = plugin.abilities().of(p);
        return a != null && plugin.game().passiveOn(p) ? a : null;
    }

    /** 지금 능력을 쓸 수 있는 플레이어의 능력 (아니면 null) */
    private Ability usable(Player p) {
        Ability a = plugin.abilities().of(p);
        return a != null && plugin.game().canUseAbility(p) ? a : null;
    }

    /** 다른 패시브가 피해를 바꾼 뒤, 죽을 피해인지 확인 */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFatal(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getFinalDamage() < p.getHealth()) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.KILL || e.getCause() == EntityDamageEvent.DamageCause.VOID) return;
        Ability a = usable(p);
        if (a == null) return;
        // 1.6.1: 토템을 들고 있으면 토템이 먼저 살림 (한 번의 죽음에 되살아나기는 하나만)
        var inv = p.getInventory();
        if (inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING) return;
        // 1.6.1: 같은 사람의 죽음 처리 안에서 다시 들어오면(자폭끼리 등) 건너뜀
        if (!FATAL.add(p.getUniqueId())) return;
        try { a.onFatal(p, e); } finally { FATAL.remove(p.getUniqueId()); }
    }
    private static final java.util.Set<java.util.UUID> FATAL = new java.util.HashSet<>();

    /** 공격할 수 없는 상태(수호천사)면 근접·투사체 공격을 막음 */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockedAttack(EntityDamageByEntityEvent e) {
        Player p = GameListener.attacker(e.getDamager());
        if (p == null || p == e.getEntity()) return;
        if (plugin.abilities().pacified(p)) { e.setCancelled(true); return; } // 매혹
        Ability a = usable(p);
        if (a != null && a.cannotAttack(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onShotDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Projectile pr) || !(pr.getShooter() instanceof Player p) || p == e.getEntity()) return;
        Ability a = usable(p);
        if (a == null) return;
        double was = e.getDamage();
        a.onShotDamage(p, pr, e);
        // 능력 화살(저격 등)이 정한 피해는 통째로, 보통 화살에 더한 몫은 그 몫만 갑옷을 지금 마크 계산으로
        if (pr.hasMetadata("ya_skill") || pr.hasMetadata("ya_snipe")) { if (e.getDamage() != was) Ability.addExtra(e, e.getDamage()); }
        else if (e.getDamage() > was) Ability.addExtra(e, e.getDamage() - was);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && e.getBow() != null && e.getBow().getType() == Material.BOW) plugin.abilities().tryBow(p, e);
    }

    /** 1.5.0: 몹 능력 투사체가 능력 처리 없이 맞으면(능력이 바뀜·침묵 등) 마크 효과 없이 사라짐 */
    /** 1.5.0: 몹 능력 투사체가 블록에 맞으면 서버가 맞음 취소와 상관없이 마크 효과(드래곤 숨결 구름·위더 해골 폭발·불)를 내므로 그것들을 막음. 효과는 능력이 직접 냄 */
    @EventHandler(ignoreCancelled = true)
    public void onOwnCloud(org.bukkit.event.entity.EntitySpawnEvent e) {
        if (e.getEntity() instanceof org.bukkit.entity.AreaEffectCloud c && c.getParticle() == org.bukkit.Particle.DRAGON_BREATH && c.getSource() instanceof Player) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onOwnBoom(org.bukkit.event.entity.ExplosionPrimeEvent e) {
        java.util.Set<String> t = e.getEntity().getScoreboardTags();
        if (t.contains("ya_own") || t.contains("ya_ghast")) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onOwnFire(org.bukkit.event.block.BlockIgniteEvent e) {
        if (e.getIgnitingEntity() != null && e.getIgnitingEntity().getScoreboardTags().contains("ya_own")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOwnShot(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        if (!pr.getScoreboardTags().contains("ya_own")) return;
        e.setCancelled(true);
        if (e.getHitEntity() != null && pr.getShooter() instanceof Player p && e.getHitEntity().equals(p)) return; // 쏜 사람 몸은 지나감
        pr.remove();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOwnSplash(org.bukkit.event.entity.PotionSplashEvent e) { if (e.getEntity().getScoreboardTags().contains("ya_own")) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onLand(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        if (!pr.hasMetadata("ya_skill") || !(pr.getShooter() instanceof Player p)) return;
        String id = pr.getMetadata("ya_skill").get(0).asString();
        Ability a = usable(p);
        if (a == null) return;
        if (!a.id.equals(id)) { // 1.3.1: 흡수가 가져온 능력의 화살도 맞았을 때 효과가 나가게
            Ability f = plugin.abilities().find(id);
            if (f == null || !plugin.abilities().has(p, f)) return;
            a = f;
        }
        pr.removeMetadata("ya_skill", plugin); // 한 번만
        a.onLand(p, pr, e);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(PlayerDeathEvent e) { killed(GameListener.killer(e.getEntity()), e.getEntity()); }

    /** 처치한 사람의 처치 효과 (1.6.9: 싸우다 나가 탈락시킨 것도 여기로) */
    public void killed(Player k, Player victim) {
        if (k == null || k.isDead() || !k.isOnline()) return;
        Ability a = usable(k);
        if (a != null) a.onKill(k, victim);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        Ability a = passive(e.getPlayer());
        if (a != null && e.getItem().getType().isEdible()) a.onEat(e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Ability a = passive(p);
        if (a != null) a.onHunger(p, e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMine(BlockBreakEvent e) {
        Ability a = passive(e.getPlayer());
        if (a != null && e.getPlayer().getGameMode() == GameMode.SURVIVAL) a.onMine(e.getPlayer(), e.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getNewEffect() == null) return;
        Ability a = passive(p);
        if (a != null && a.immuneFor(p).contains(e.getNewEffect().getType())) e.setCancelled(true);
    }
}
