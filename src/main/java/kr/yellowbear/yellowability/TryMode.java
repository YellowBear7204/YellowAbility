package kr.yellowbear.yellowability;

import kr.yellowbear.yellowability.ability.Ability;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.*;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;

/**
 * 1.6.4: /ya try <능력> — 관리자가 게임 밖에서 혼자 능력을 써 보기.
 * /ya give 처럼 능력과 능력 아이템을 주고, 써 보는 동안은 쿨타임이 바로 풀림. /ya try off 로 원래 능력·인벤토리·게임 모드로.
 */
public class TryMode implements Listener {
    private final YellowAbility plugin;
    private final Map<UUID, Saved> saved = new HashMap<>();

    private record Saved(Ability ability, ItemStack[] contents, ItemStack[] armor, ItemStack offhand, int level, float exp, GameMode mode) {}

    public TryMode(YellowAbility plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    public boolean trying(Player p) { return saved.containsKey(p.getUniqueId()); }
    public Set<UUID> all() { return Collections.unmodifiableSet(saved.keySet()); }

    /** 능력 써 보기 시작 (이미 써 보는 중이면 능력만 바꿈). 실패하면 이유, 성공하면 null */
    public String start(Player p, Ability a) {
        if (plugin.game().restoring()) return "맵과 플레이어를 되돌리는 중이에요. 끝난 뒤에 써 주세요."; // 1.6.5
        if (plugin.game().running()) return "게임 중에는 써 볼 수 없어요. 게임이 끝난 뒤에 써 주세요.";
        UUID id = p.getUniqueId();
        if (!saved.containsKey(id)) {
            plugin.shield().end(p); // 잠깐 생긴 방패가 아니라 원래 물건을 적음
            PlayerInventory i = p.getInventory();
            Saved s = new Saved(plugin.abilities().of(p), copy(i.getStorageContents()), copy(i.getArmorContents()),
                    i.getItemInOffHand() == null ? null : i.getItemInOffHand().clone(), p.getLevel(), p.getExp(), p.getGameMode());
            if (saved.isEmpty()) plugin.restore().startTrial(); // 1.6.6: 써 보는 동안 바뀐 블록을 기억했다가 끝나면 되돌림
            saved.put(id, s);
            plugin.guard().putPlayer(id, s.contents(), s.armor(), s.offhand(), s.level(), s.exp(), s.mode()); // 서버가 갑자기 꺼져도 다음 접속 때 돌려줌
            plugin.guard().markTrial(id); // 1.6.8
            plugin.guard().save();
        }
        p.setGameMode(GameMode.SURVIVAL);
        PlayerInventory inv = p.getInventory();
        inv.clear();
        plugin.abilities().assign(p, a);
        inv.addItem(new ItemStack(Material.IRON_INGOT, 64), new ItemStack(Material.GOLD_INGOT, 64), new ItemStack(Material.IRON_SWORD));
        plugin.game().giveAbilityItems(p);
        plugin.abilities().resetCooldown(p);
        return null;
    }

    /** 써 보기 끝: 원래 능력·인벤토리·게임 모드로. 써 보는 중이 아니면 false */
    public boolean stop(Player p) {
        Saved s = saved.remove(p.getUniqueId());
        if (s == null) return false;
        plugin.shield().end(p);
        plugin.abilities().clear(p);
        if (s.ability() != null) plugin.abilities().assign(p, s.ability());
        PlayerInventory i = p.getInventory();
        i.clear();
        i.setStorageContents(copy(s.contents())); i.setArmorContents(copy(s.armor())); i.setItemInOffHand(s.offhand());
        p.setLevel(s.level()); p.setExp(s.exp());
        for (var ef : p.getActivePotionEffects()) p.removePotionEffect(ef.getType());
        p.setFireTicks(0);
        p.setGameMode(s.mode());
        plugin.guard().removePlayer(p.getUniqueId());
        plugin.guard().save();
        if (saved.isEmpty()) plugin.restore().endTrial(); // 1.6.6: 마지막 사람이 끝내면 바뀐 블록을 되돌림
        return true;
    }

    /** 게임 시작·서버 종료 때 써 보던 사람 모두 되돌림 */
    public void stopAll() {
        for (UUID id : new ArrayList<>(saved.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && stop(p)) Msg.send(p, "§7능력 써 보기를 끝내고 원래대로 돌려놨어요.");
        }
    }

    private void tick() {
        for (UUID id : saved.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && (plugin.abilities().cooldownLeft(p) > 0 || plugin.abilities().goldCooldownLeft(p) > 0)) plugin.abilities().resetCooldown(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { stop(e.getPlayer()); }

    // ===== 1.6.6: 써 보기 안전장치 (죽어도 안 떨굼, 버리기·상자 넣기 막기) =====

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        if (!trying(e.getEntity())) return;
        e.setKeepInventory(true); e.getDrops().clear();
        e.setKeepLevel(true); e.setDroppedExp(0);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!trying(e.getPlayer())) return;
        e.setCancelled(true);
        Msg.bar(e.getPlayer(), "§7써 보는 중에는 아이템을 버릴 수 없어요");
    }

    /** 상자·화로·엔더 상자·당나귀 등 물건을 넣을 수 있는 곳은 열지 못함 (메뉴는 열림) */
    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !trying(p)) return;
        InventoryHolder h = e.getInventory().getHolder();
        boolean store = e.getInventory().getType() == InventoryType.ENDER_CHEST || h instanceof org.bukkit.block.BlockState || h instanceof org.bukkit.block.DoubleChest
                || h instanceof org.bukkit.entity.Entity && !(h instanceof Player);
        if (!store) return;
        e.setCancelled(true);
        Msg.bar(p, "§7써 보는 중에는 상자에 물건을 넣을 수 없어요");
    }

    /** 액자·갑옷 거치대에 물건 넣기도 막음 */
    @EventHandler(ignoreCancelled = true)
    public void onFrame(PlayerInteractEntityEvent e) {
        if (trying(e.getPlayer()) && (e.getRightClicked() instanceof org.bukkit.entity.ItemFrame || e.getRightClicked() instanceof org.bukkit.entity.ArmorStand)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent e) { if (trying(e.getPlayer())) e.setCancelled(true); }

    // ===== 1.6.8: 써 보기로 바뀐 블록을 되돌릴 때 아이템이 늘어나지 않게 =====

    /** 써 보는 사람이 부순 블록은 아이템을 떨구지 않음. 상자 같은 보관함은 안의 물건을 기억한 뒤 비워서 쏟아지지 않게 (끝나면 그대로 돌아옴) */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(org.bukkit.event.block.BlockBreakEvent e) {
        RestoreManager r = plugin.restore();
        if (!r.trial()) return;
        if (trying(e.getPlayer())) {
            r.record(e.getBlock());
            e.setDropItems(false); e.setExpToDrop(0);
            emptyBox(e.getBlock());
            return;
        }
        if (r.recorded(e.getBlock())) { // 써 보는 사람이 바꾼 칸은 써 보기가 끝날 때 되돌아가니 다른 사람은 바꾸지 못함 (부숴서 얻은 블록이 남는 복제 막기)
            e.setCancelled(true);
            Msg.bar(e.getPlayer(), "§7써 보는 중에 바뀐 칸이라 써 보기가 끝날 때까지 바꿀 수 없어요");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(org.bukkit.event.block.BlockPlaceEvent e) {
        RestoreManager r = plugin.restore();
        if (r.trial() && !trying(e.getPlayer()) && r.recorded(e.getBlockPlaced())) {
            e.setCancelled(true);
            Msg.bar(e.getPlayer(), "§7써 보는 중에 바뀐 칸이라 써 보기가 끝날 때까지 바꿀 수 없어요");
        }
    }

    /** 써 보는 사람 근처의 폭발: 블록·보관함 물건을 떨구지 않음 (블록은 끝나면 되돌아옴) */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent e) { blast(e.blockList()); if (near(e.blockList())) e.setYield(0); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(org.bukkit.event.block.BlockExplodeEvent e) { blast(e.blockList()); if (near(e.blockList())) e.setYield(0); }

    private boolean near(List<org.bukkit.block.Block> l) {
        RestoreManager r = plugin.restore();
        if (!r.trial()) return false;
        for (org.bukkit.block.Block b : l) if (r.trialNear(b)) return true;
        return false;
    }

    private void blast(List<org.bukkit.block.Block> l) {
        RestoreManager r = plugin.restore();
        if (!r.trial()) return;
        for (org.bukkit.block.Block b : l) if (r.trialNear(b)) { r.record(b); emptyBox(b); }
    }

    private static void emptyBox(org.bukkit.block.Block b) {
        org.bukkit.block.BlockState s = b.getState();
        if (s instanceof org.bukkit.block.Chest ch) ch.getBlockInventory().clear(); // 큰 상자는 이 칸 몫만 (다른 칸은 기억하지 않았으니 건드리지 않음)
        else if (s instanceof org.bukkit.block.Container c) c.getInventory().clear();
    }

    /** 써 보는 사람 근처의 액자·그림·갑옷 거치대는 써 보는 사람·폭발로 부서지지 않음 (블록과 달리 되돌릴 수 없어서) */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingBreak(org.bukkit.event.hanging.HangingBreakEvent e) {
        RestoreManager r = plugin.restore();
        if (!r.trial() || !r.trialNear(e.getEntity().getLocation().getBlock())) return;
        if (e instanceof org.bukkit.event.hanging.HangingBreakByEntityEvent be) {
            org.bukkit.entity.Entity by = be.getRemover();
            if (by instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) by = s;
            if (by instanceof Player q && !trying(q)) return; // 다른 사람이 직접 부순 것은 그대로
        } else if (e.getCause() != org.bukkit.event.hanging.HangingBreakEvent.RemoveCause.EXPLOSION) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDecorHit(org.bukkit.event.entity.EntityDamageEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Hanging || e.getEntity() instanceof org.bukkit.entity.ArmorStand)) return;
        RestoreManager r = plugin.restore();
        if (!r.trial() || !r.trialNear(e.getEntity().getLocation().getBlock())) return;
        if (e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent be) {
            org.bukkit.entity.Entity by = be.getDamager();
            if (by instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) by = s;
            if (by instanceof Player q && !trying(q)) return;
            if (!(by instanceof Player) && e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) return;
        } else if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) return;
        e.setCancelled(true);
    }


    // ===== 1.6.9: 써 보는 사람이 만든 불·용암·마그마·선인장·가루눈·TNT 는 다른 사람을 다치게 하지 않음 (다른 사람이 놓은 것은 그대로) =====

    private static final String TRIAL_TNT = "ya_trial_tnt";

    /** 써 보는 동안 바뀐 칸 (써 보는 사람 근처에서 되돌릴 목록에 든 칸). 끝나면 되돌아가서 더는 해당 없음 */
    private boolean trialBlock(org.bukkit.block.Block b) { RestoreManager r = plugin.restore(); return r.trial() && r.trialNear(b) && r.recorded(b); }

    /** 몸이 닿은 칸(발밑 포함) 중 써 보는 동안 바뀐 칸이 있는지 */
    private boolean touchesTrial(org.bukkit.entity.Entity v) {
        org.bukkit.util.BoundingBox bb = v.getBoundingBox();
        org.bukkit.World w = v.getWorld();
        for (int x = (int) Math.floor(bb.getMinX() - 0.05); x <= (int) Math.floor(bb.getMaxX() + 0.05); x++)
            for (int y = (int) Math.floor(bb.getMinY() - 0.2); y <= (int) Math.floor(bb.getMaxY()); y++)
                for (int z = (int) Math.floor(bb.getMinZ() - 0.05); z <= (int) Math.floor(bb.getMaxZ() + 0.05); z++)
                    if (trialBlock(w.getBlockAt(x, y, z))) return true;
        return false;
    }

    private boolean otherPlayer(org.bukkit.entity.Entity v) { return v instanceof Player q && !trying(q) && !saved.isEmpty() && plugin.restore().trial(); }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHazard(org.bukkit.event.entity.EntityDamageEvent e) {
        if (!otherPlayer(e.getEntity())) return;
        boolean stop = switch (e.getCause()) {
            case FIRE, LAVA, HOT_FLOOR, CONTACT, CAMPFIRE, FREEZE, FIRE_TICK -> touchesTrial(e.getEntity());
            case ENTITY_EXPLOSION, BLOCK_EXPLOSION -> e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent d && d.getDamager().getScoreboardTags().contains(TRIAL_TNT);
            default -> false;
        };
        if (!stop) return;
        e.setCancelled(true);
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.FREEZE && e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.CONTACT) e.getEntity().setFireTicks(0);
        else if (e.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FREEZE) e.getEntity().setFreezeTicks(0);
    }

    /** 써 보는 사람의 불·용암·불붙은 화살로 불이 붙지 않음 */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCombust(org.bukkit.event.entity.EntityCombustEvent e) {
        if (!otherPlayer(e.getEntity())) return;
        boolean stop;
        if (e instanceof org.bukkit.event.entity.EntityCombustByEntityEvent c) {
            org.bukkit.entity.Entity by = c.getCombuster();
            if (by instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) by = s;
            stop = by instanceof Player q && trying(q);
        } else if (e instanceof org.bukkit.event.entity.EntityCombustByBlockEvent b && b.getCombuster() != null) stop = trialBlock(b.getCombuster()) || touchesTrial(e.getEntity());
        else stop = touchesTrial(e.getEntity());
        if (stop) e.setCancelled(true);
    }

    /** 써 보는 사람이 붙인 TNT (또는 써 보는 동안 놓인 TNT) 표시 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTnt(org.bukkit.event.entity.EntitySpawnEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.TNTPrimed t) || saved.isEmpty()) return;
        org.bukkit.entity.Entity src = t.getSource();
        if (src instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) src = s;
        if (src instanceof Player q && trying(q) || trialBlock(t.getLocation().getBlock())) t.addScoreboardTag(TRIAL_TNT);
    }

    /** 1.6.9: 써 보는 사람의 사망 문구는 본인에게만 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeathText(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!trying(p)) return;
        try { // Paper: 원래 문구(받는 사람 언어로 보이는 문구)를 그대로 본인에게
            Class<?> comp = Class.forName("net.kyori.adventure.text.Component");
            Object msg = PlayerDeathEvent.class.getMethod("deathMessage").invoke(e);
            PlayerDeathEvent.class.getMethod("deathMessage", comp).invoke(e, new Object[]{null});
            if (msg != null) p.getClass().getMethod("sendMessage", comp).invoke(p, msg);
            return;
        } catch (ReflectiveOperationException | LinkageError ignored) { } // Spigot: 아래
        String m = e.getDeathMessage();
        e.setDeathMessage(null);
        if (m != null && !m.isEmpty()) p.sendMessage("§7" + m);
    }

    private static ItemStack[] copy(ItemStack[] a) {
        ItemStack[] r = new ItemStack[a.length];
        for (int k = 0; k < a.length; k++) r[k] = a[k] == null ? null : a[k].clone();
        return r;
    }
}
