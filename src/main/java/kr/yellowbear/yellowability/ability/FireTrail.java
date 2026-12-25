package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 불 발자국 (B): 지나간 자리에 진짜 불 */
public class FireTrail extends Ability {
    public FireTrail() {
        super("firetrail", "불 발자국", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 28, 6,
                "달리며 지나간 자리에 불을 놓음 (6초 동안)\n- 나: 신속 II\n- 나: 불·용암 피해 0 (끝난 뒤 3초까지)\n- 불은 3초 뒤 꺼짐, 번지거나 블록을 태우지 않음", "불·용암 피해 30% 감소");
    }

    /** 이 능력이 놓은 불 → 놓은 사람 */
    private static final Map<Block, UUID> FIRES = new HashMap<>();
    private static boolean listening;
    private final Map<UUID, Long> safeUntil = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Guard(), plugin()); }
        activate(p, duration());
        safeUntil.put(p.getUniqueId(), System.currentTimeMillis() + (duration() + 3) * 1000L); // 1.1.1: 끝난 뒤 3초까지 불 피해 없음
        buff(p, PotionEffectType.SPEED, duration(), 2);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1f, 1.2f);
        repeat(p, 2, duration() * 10, i -> {
            Block b = p.getLocation().getBlock();
            if (b.getType() == Material.AIR && b.getRelative(0, -1, 0).getType().isSolid() && !FIRES.containsKey(b)) {
                plugin().restore().record(b); // 1.3.1: 서버가 갑자기 꺼져도 불이 남지 않게
                b.setType(Material.FIRE, false);
                FIRES.put(b, p.getUniqueId());
                Bukkit.getScheduler().runTaskLater(plugin(), () -> out(b), 60L); // 3초 뒤 꺼짐
            }
            return true;
        });
        return true;
    }

    private static void out(Block b) {
        if (FIRES.remove(b) != null && b.getType() == Material.FIRE) b.setType(Material.AIR, false);
    }

    @Override
    public void reset(Player p) { // 경기 끝: 남은 불 끄기
        safeUntil.remove(p.getUniqueId());
        for (Block b : new ArrayList<>(FIRES.keySet())) if (p.getUniqueId().equals(FIRES.get(b))) out(b);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> { if (active(p) || System.currentTimeMillis() < safeUntil.getOrDefault(p.getUniqueId(), 0L)) e.setCancelled(true); else e.setDamage(e.getDamage() * 0.7); } default -> {} }
    }

    /** 이 불은 번지거나 블록을 태우지 않음 */
    static final class Guard implements Listener {
        @EventHandler(ignoreCancelled = true)
        public void spread(BlockSpreadEvent e) { if (FIRES.containsKey(e.getSource())) e.setCancelled(true); }
        @EventHandler(ignoreCancelled = true)
        public void burn(BlockBurnEvent e) { if (e.getIgnitingBlock() != null && FIRES.containsKey(e.getIgnitingBlock())) e.setCancelled(true); }
        @EventHandler(ignoreCancelled = true)
        public void ignite(BlockIgniteEvent e) { if (e.getCause() == BlockIgniteEvent.IgniteCause.SPREAD && e.getIgnitingBlock() != null && FIRES.containsKey(e.getIgnitingBlock())) e.setCancelled(true); }
    }
}
