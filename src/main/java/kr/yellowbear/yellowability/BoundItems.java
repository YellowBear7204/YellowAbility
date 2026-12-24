package kr.yellowbear.yellowability;

import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * 1.2.1: 능력으로 받은 묶인 아이템 (도박사 다이아몬드). 태그로 구분해서 광부 등으로 얻은 보통 아이템은 그대로.
 * 버리기(Q·창 밖으로 끌기)·상자 같은 보관함에 넣기를 막고, 죽어도 떨어지지 않음 (부활하면 다시 받음).
 */
public class BoundItems implements Listener {
    private static NamespacedKey key;

    public BoundItems(YellowAbility plugin) { key = new NamespacedKey(plugin, "bound"); }

    /** 묶인 아이템으로 표시한 복사본 */
    public static ItemStack bind(ItemStack it) {
        ItemStack c = it.clone();
        ItemMeta m = c.getItemMeta();
        if (m == null || key == null) return c;
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        m.setLore(java.util.List.of("§7능력 아이템: 버릴 수 없고 죽어도 떨어지지 않아요"));
        c.setItemMeta(m);
        return c;
    }

    public static boolean bound(ItemStack it) {
        if (it == null || key == null || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) { if (bound(e.getItemDrop().getItemStack())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        ItemStack cur = e.getCurrentItem(), cursor = e.getCursor();
        ItemStack hot = e.getHotbarButton() >= 0 ? e.getWhoClicked().getInventory().getItem(e.getHotbarButton()) : null;
        if (!bound(cur) && !bound(cursor) && !bound(hot) && !(e.getClick() == org.bukkit.event.inventory.ClickType.SWAP_OFFHAND && bound(e.getWhoClicked().getInventory().getItemInOffHand()))) return;
        if (e.getRawSlot() < 0 || e.getSlotType() == InventoryType.SlotType.OUTSIDE) { e.setCancelled(true); return; } // 창 밖으로 버리기
        switch (e.getAction()) { case DROP_ALL_CURSOR, DROP_ONE_CURSOR, DROP_ALL_SLOT, DROP_ONE_SLOT -> { e.setCancelled(true); return; } default -> {} }
        InventoryType top = e.getView().getTopInventory().getType();
        if (top == InventoryType.CRAFTING || top == InventoryType.CREATIVE) return; // 내 가방 안에서 옮기기는 됨
        // 보관함이 열려 있으면: 위 칸에 넣기, Shift 로 올리기, 숫자 키로 위 칸과 바꾸기를 막음
        boolean inTop = e.getRawSlot() < e.getView().getTopInventory().getSize();
        if (inTop || e.isShiftClick() || e.getAction() == org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!bound(e.getOldCursor())) return;
        int top = e.getView().getTopInventory().getSize();
        InventoryType t = e.getView().getTopInventory().getType();
        if (t == InventoryType.CRAFTING || t == InventoryType.CREATIVE) { for (int s : e.getRawSlots()) if (s < top) { e.setCancelled(true); return; } return; }
        for (int s : e.getRawSlots()) if (s < top) { e.setCancelled(true); return; }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) { e.getDrops().removeIf(BoundItems::bound); }
}
