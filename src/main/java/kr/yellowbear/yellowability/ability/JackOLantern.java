package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 잭 오 랜턴 (B, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸) 머리에 호박 (5초, 벗을 수 없음), 끝나면 원래 투구가 돌아옴 */
public class JackOLantern extends Ability {
    static final int SEC = 5;
    record Kept(ItemStack helmet) {}
    static final Map<UUID, Kept> HEAD = new HashMap<>();
    private static boolean listening;

    public JackOLantern() {
        super("jackolantern", "잭 오 랜턴", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "바라보는 적의 머리에 호박을 씌움 (최대 12칸, 5초 동안)\n- 대상: 호박 구멍으로만 보임, 그동안 벗을 수 없음\n- 끝나면 원래 투구가 돌아옴",
                null);
        Fx.onClear(() -> { for (UUID u : new java.util.HashSet<>(HEAD.keySet())) { Player q = Bukkit.getPlayer(u); if (q != null) off(q); } HEAD.clear(); });
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Lock(), plugin()); } }

    static void off(Player q) {
        Kept k = HEAD.remove(q.getUniqueId());
        if (k == null) return;
        ItemStack now = q.getInventory().getHelmet();
        if (now != null && now.getType() == Material.CARVED_PUMPKIN) { q.getInventory().setHelmet(k.helmet()); return; }
        // 1.6.3: 핫바 우클릭으로 호박과 다른 투구를 바꿔 썼으면 호박을 거두고 원래 투구를 가방에 돌려줌 (예전엔 원래 투구가 사라짐)
        q.getInventory().removeItem(new ItemStack(Material.CARVED_PUMPKIN, 1));
        if (k.helmet() != null) for (ItemStack left : q.getInventory().addItem(k.helmet()).values()) q.getWorld().dropItemNaturally(q.getLocation(), left);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (!(t instanceof Player q)) return fail(p, "바라보는 적 플레이어가 없어요");
        if (HEAD.containsKey(q.getUniqueId())) return fail(p, "이미 호박을 쓰고 있어요");
        ItemStack old = q.getInventory().getHelmet();
        HEAD.put(q.getUniqueId(), new Kept(old == null ? null : old.clone()));
        q.getInventory().setHelmet(new ItemStack(Material.CARVED_PUMPKIN));
        q.getWorld().playSound(q.getLocation(), Sound.BLOCK_PUMPKIN_CARVE, 1.5f, 1f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> off(q), SEC * 20L);
        return true;
    }

    static final class Lock implements Listener {
        @EventHandler(priority = EventPriority.LOWEST)
        public void onClick(InventoryClickEvent e) {
            if (!(e.getWhoClicked() instanceof Player q) || !HEAD.containsKey(q.getUniqueId())) return;
            if (e.getSlotType() == InventoryType.SlotType.ARMOR || e.getClick().isShiftClick()) e.setCancelled(true);
        }

        @EventHandler(priority = EventPriority.LOWEST) // 1.6.3: 핫바에서 투구를 우클릭해 호박과 바꿔 쓰는 것도 막음
        public void onWear(org.bukkit.event.player.PlayerInteractEvent e) {
            if (HEAD.containsKey(e.getPlayer().getUniqueId()) && e.getItem() != null && e.getItem().getType().getEquipmentSlot() == org.bukkit.inventory.EquipmentSlot.HEAD) e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) { off(e.getPlayer()); }

        @EventHandler(priority = EventPriority.LOWEST)
        public void onDeath(PlayerDeathEvent e) {
            Kept k = HEAD.remove(e.getEntity().getUniqueId());
            if (k == null) return;
            ItemStack now = e.getEntity().getInventory().getHelmet();
            if (now != null && now.getType() == Material.CARVED_PUMPKIN) {
                e.getEntity().getInventory().setHelmet(k.helmet());
                e.getDrops().removeIf(i -> i.getType() == Material.CARVED_PUMPKIN && i.getAmount() == 1);
                if (!e.getKeepInventory() && k.helmet() != null) e.getDrops().add(k.helmet());
            }
        }
    }
}
