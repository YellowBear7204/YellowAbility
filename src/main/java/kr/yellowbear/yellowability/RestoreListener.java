package kr.yellowbear.yellowability;

import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Hanging;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.InventoryHolder;

/** 경기 중 블록이 바뀌기 직전 상태를 RestoreManager 에 기록 (MONITOR: 취소되지 않은 변화만) */
public class RestoreListener implements Listener {
    private final RestoreManager r;
    public RestoreListener(YellowAbility plugin) { this.r = plugin.restore(); }

    /** 1.6.7: 월드 저장(자동 저장·save-all) 때 되돌릴 목록도 함께 저장 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldSave(org.bukkit.event.world.WorldSaveEvent e) { r.flushNow(); }

    private boolean on() { return r.tracking(); }
    /** 1.6.5: 경기 월드에서만 막음 (다른 월드의 엔더 상자·액자·거치대는 그대로) */
    /** 1.6.6: 써 보기 중에는 써 보는 사람이 바꾼 것만 (다른 사람이 지은 것은 되돌리지 않음) */
    private boolean by(org.bukkit.entity.Entity p) { return !r.trial() || (p instanceof org.bukkit.entity.Player q && YellowAbility.get().tryMode().trying(q)); }
    private boolean on(org.bukkit.World w) { if (!r.tracking() || r.trial()) return false; org.bukkit.World g = YellowAbility.get().game() == null ? null : YellowAbility.get().game().world(); return g == null || w == g; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (on() && by(e.getPlayer())) r.recordWithNeighbours(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!on() || !by(e.getPlayer())) return;
        if (e instanceof BlockMultiPlaceEvent m) for (BlockState s : m.getReplacedBlockStates()) r.record(s);
        r.record(e.getBlockReplacedState());
        // 줄기를 잎 옆에 놓아도 잎의 거리 값이 바뀜
        if (Tag.LOGS.isTagged(e.getBlockPlaced().getType())) r.recordWithNeighbours(e.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (on()) for (Block b : e.blockList()) r.recordWithNeighbours(b);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (!on()) return;
        r.recordWithNeighbours(e.getBlock());
        for (Block b : e.blockList()) r.recordWithNeighbours(b);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { if (on()) r.recordWithNeighbours(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (!on()) return;
        if (r.trial()) { // 1.6.9: 써 보는 중에는 써 보는 사람이 붙였거나 그 사람이 만든 불·용암에서 번진 불만 (다른 사람이 붙인 불은 그 사람 것)
            org.bukkit.entity.Entity by = e.getIgnitingEntity();
            if (by instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity s) by = s;
            boolean mine = by instanceof org.bukkit.entity.Player && by(by) || e.getIgnitingBlock() != null && r.recorded(e.getIgnitingBlock());
            if (!mine) return;
        }
        r.record(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { if (on() && (!r.trial() || r.recorded(e.getBlock()))) r.record(e.getToBlock()); } // 1.6.9: 써 보는 중에는 써 보는 사람이 만든 물·용암에서 흐른 것만

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTntPrime(TNTPrimeEvent e) { if (on()) r.record(e.getBlock()); }

    /** 1.3.1: 경기 중에는 엔더 상자를 못 염 (경기장 상자 아이템을 넣어 두면 복원 뒤 복사되던 것) */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEnder(InventoryOpenEvent e) {
        if (!on(e.getPlayer().getWorld()) || e.getInventory().getType() != org.bukkit.event.inventory.InventoryType.ENDER_CHEST) return;
        e.setCancelled(true);
        kr.yellowbear.yellowability.Msg.bar((org.bukkit.entity.Player) e.getPlayer(), "§c경기 중에는 엔더 상자를 열 수 없어요");
    }

    /** 상자 등을 열면 내용물을 꺼내기 전 상태로 기억 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (!on() || !by(e.getPlayer())) return;
        InventoryHolder h = e.getInventory().getHolder();
        if (h instanceof DoubleChest d) {
            if (d.getLeftSide() instanceof BlockState l) r.record(l.getBlock());
            if (d.getRightSide() instanceof BlockState l) r.record(l.getBlock());
        } else if (h instanceof BlockState s) r.record(s.getBlock());
    }

    /** 손으로 여닫는 문, 가마솥·케이크, 밟힌 밭 등. 레버·버튼은 이어진 회로와 어긋나지 않게 그대로 둠 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUse(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (!on() || b == null || e.useInteractedBlock() == Event.Result.DENY || !by(e.getPlayer())) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.PHYSICAL) return;
        if (b.getBlockData() instanceof Powerable && !(b.getBlockData() instanceof Openable)) return;
        r.record(b);
        r.record(b.getRelative(BlockFace.UP)); // 문의 다른 반쪽, 밭 위의 작물
        r.record(b.getRelative(BlockFace.DOWN));
    }

    /** 그림·액자·갑옷 거치대는 블록이 아니라 되돌릴 수 없으므로 경기 중에는 안 부서지게 함 */
    @EventHandler(ignoreCancelled = true)
    public void onHanging(HangingBreakEvent e) { if (on(e.getEntity().getWorld())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onHangingDamage(EntityDamageEvent e) { if (on(e.getEntity().getWorld()) && (e.getEntity() instanceof Hanging || e.getEntity() instanceof ArmorStand)) e.setCancelled(true); }

    /** 액자·갑옷 거치대에 물건을 넣거나 빼는 것도 막음 */
    @EventHandler(ignoreCancelled = true)
    public void onHangingUse(PlayerInteractEntityEvent e) { if (on(e.getRightClicked().getWorld()) && e.getRightClicked() instanceof Hanging) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent e) { if (on(e.getRightClicked().getWorld())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent e) {
        if (!on()) return;
        r.record(e.getBlock());
        for (BlockState s : e.getBlocks()) r.record(s.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTree(StructureGrowEvent e) {
        if (on()) for (BlockState s : e.getBlocks()) r.record(s.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) { if (on()) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonOut(BlockPistonExtendEvent e) {
        if (!on()) return;
        r.record(e.getBlock());
        r.record(e.getBlock().getRelative(e.getDirection()));
        for (Block b : e.getBlocks()) { r.record(b); r.record(b.getRelative(e.getDirection())); }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonIn(BlockPistonRetractEvent e) {
        if (!on()) return;
        r.record(e.getBlock());
        BlockFace d = e.getDirection();
        r.record(e.getBlock().getRelative(d.getOppositeFace()));
        for (Block b : e.getBlocks()) { r.record(b); r.record(b.getRelative(d)); }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) { if (on() && by(e.getPlayer())) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) { if (on() && by(e.getPlayer())) r.record(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSponge(SpongeAbsorbEvent e) {
        if (!on()) return;
        r.record(e.getBlock());
        for (BlockState s : e.getBlocks()) r.record(s.getBlock());
    }
}
