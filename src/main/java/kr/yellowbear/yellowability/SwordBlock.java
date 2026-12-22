package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * 검을 들고 우클릭하는 동안만 왼손에 방패가 생김 (/ya shield on|off).
 * 왼손에 있던 물건은 기억해 두었다가 돌려주고, 서버가 갑자기 꺼져도 찾을 수 있게 방패 안에도 적어 둠
 */
public class SwordBlock implements Listener {
    /** 우클릭을 누르고 있으면 클라이언트가 4틱마다 다시 누르므로, 그보다 조금 더 기다림 */
    private static final int WAIT = 7;
    private static final class Hold {
        final ItemStack orig; // 왼손에 있던 물건 (없으면 null)
        long last;            // 마지막으로 누르고 있던 틱
        boolean raised;       // 방패를 든 적이 있는지
        Hold(ItemStack orig, long last) { this.orig = orig; this.last = last; }
    }

    private final YellowAbility plugin;
    private final NamespacedKey mark;
    private final Map<UUID, Hold> held = new HashMap<>();
    private long now;

    public SwordBlock(YellowAbility plugin) {
        this.plugin = plugin;
        mark = new NamespacedKey(plugin, "sword_shield");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public boolean on() { return plugin.getConfig().getBoolean("우클릭방패", false); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.useItemInHand() == Event.Result.DENY || !on()) return;
        Player p = e.getPlayer();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block b = e.getClickedBlock();
            if (b != null && !p.isSneaking() && opens(b.getType())) return; // 상자·문 등은 원래대로
        } else if (e.getAction() != Action.RIGHT_CLICK_AIR) return;
        if (p.getGameMode() == GameMode.SPECTATOR || !sword(p)) return;
        Hold h = held.get(p.getUniqueId());
        if (h != null) { h.last = now; return; }
        ItemStack off = p.getInventory().getItemInOffHand();
        if (off.getType() == Material.SHIELD || p.hasCooldown(Material.SHIELD)) return; // 진짜 방패가 있거나 도끼에 막힘이 풀린 동안
        ItemStack orig = off.getType() == Material.AIR ? null : off.clone();
        ItemStack s = shield(orig);
        if (s == null) return;
        held.put(p.getUniqueId(), new Hold(orig, now));
        p.getInventory().setItemInOffHand(s);
    }

    /** isInteractable 은 계단·울타리도 true 라서 뺌 */
    private static boolean opens(Material m) {
        String n = m.name();
        return m.isInteractable() && !n.endsWith("_STAIRS") && !n.endsWith("_FENCE") && !n.endsWith("REDSTONE_ORE") && !n.startsWith("IRON_") && m != Material.PUMPKIN;
    }

    private static boolean sword(Player p) { return p.getInventory().getItemInMainHand().getType().name().endsWith("_SWORD"); }

    private void tick() {
        now++;
        for (UUID id : new ArrayList<>(held.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Hold h = held.get(id);
            if (p == null) { held.remove(id); continue; }
            boolean up = p.isHandRaised();
            if (up) { h.raised = true; h.last = now; }
            if (!on() || !sword(p) || kr.yellowbear.yellowability.ability.TimeLock.locked(p) || p.hasCooldown(Material.SHIELD) || !up && (h.raised || now - h.last > WAIT)) end(p);
        }
    }

    /** 방패를 없애고 왼손을 원래대로. 방패가 없으면 아무것도 안 함 */
    public void end(HumanEntity p) {
        Hold h = held.remove(p.getUniqueId());
        if (h == null) return;
        PlayerInventory inv = p.getInventory();
        ItemStack off = inv.getItemInOffHand();
        if (isMark(off) || off.getType() == Material.AIR) inv.setItemInOffHand(h.orig);
        else if (h.orig != null) // 그 사이 다른 물건이 왼손에 들어왔으면 가방으로, 꽉 찼으면 발밑에
            for (ItemStack rest : inv.addItem(h.orig).values()) p.getWorld().dropItem(p.getLocation(), rest);
    }

    public void endAll() { for (UUID id : new ArrayList<>(held.keySet())) { Player p = Bukkit.getPlayer(id); if (p != null) end(p); } }

    // ---------- 방패를 버리거나 옮기거나 늘릴 수 없게 ----------

    @EventHandler public void onSlot(PlayerItemHeldEvent e) { end(e.getPlayer()); }
    @EventHandler public void onOpen(InventoryOpenEvent e) { end(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onQuit(PlayerQuitEvent e) { end(e.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onSwap(PlayerSwapHandItemsEvent e) { if (held.containsKey(e.getPlayer().getUniqueId())) { e.setCancelled(true); end(e.getPlayer()); } }
    @EventHandler(priority = EventPriority.LOWEST) public void onInv(InventoryClickEvent e) { stop(e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onDrag(InventoryDragEvent e) { stop(e); }
    @EventHandler(priority = EventPriority.LOWEST) public void onItem(ItemSpawnEvent e) { if (isMark(e.getEntity().getItemStack())) e.setCancelled(true); }

    private void stop(InventoryInteractEvent e) {
        if (!held.containsKey(e.getWhoClicked().getUniqueId())) return;
        e.setCancelled(true);
        end(e.getWhoClicked());
        if (e.getWhoClicked() instanceof Player p) Bukkit.getScheduler().runTask(plugin, p::updateInventory);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        Hold h = held.get(e.getEntity().getUniqueId());
        if (h == null) return;
        end(e.getEntity());
        if (e.getKeepInventory()) return;
        e.getDrops().removeIf(this::isMark);
        if (h.orig != null && !h.orig.containsEnchantment(Enchantment.VANISHING_CURSE)) e.getDrops().add(h.orig);
    }

    /** 방패를 든 채 서버가 갑자기 꺼졌으면 방패 안에 적어 둔 물건을 돌려줌 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        PlayerInventory inv = e.getPlayer().getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (isMark(inv.getItem(i))) inv.setItem(i, read(inv.getItem(i)));
    }

    // ---------- 표시한 방패 ----------

    private boolean isMark(ItemStack it) {
        return it != null && it.getType() == Material.SHIELD && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(mark, PersistentDataType.BYTE_ARRAY);
    }

    private ItemStack shield(ItemStack orig) {
        byte[] data = new byte[0];
        if (orig != null) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (BukkitObjectOutputStream o = new BukkitObjectOutputStream(out)) { o.writeObject(orig); }
            catch (Exception ex) { plugin.getLogger().log(Level.WARNING, "왼손 물건을 적어 두지 못해 방패를 주지 않았어요.", ex); return null; }
            data = out.toByteArray();
        }
        ItemStack s = new ItemStack(Material.SHIELD);
        ItemMeta m = s.getItemMeta();
        m.setUnbreakable(true);
        m.setLore(List.of("§7우클릭을 떼면 사라져요."));
        m.getPersistentDataContainer().set(mark, PersistentDataType.BYTE_ARRAY, data);
        s.setItemMeta(m);
        return s;
    }

    private ItemStack read(ItemStack s) {
        byte[] data = s.getItemMeta().getPersistentDataContainer().get(mark, PersistentDataType.BYTE_ARRAY);
        if (data == null || data.length == 0) return null;
        try (BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(data))) { return (ItemStack) in.readObject(); }
        catch (Exception ex) { plugin.getLogger().log(Level.WARNING, "방패에 적어 둔 왼손 물건을 읽지 못했어요.", ex); return null; }
    }
}
