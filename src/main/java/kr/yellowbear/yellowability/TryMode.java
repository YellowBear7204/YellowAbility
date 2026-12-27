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

    private static ItemStack[] copy(ItemStack[] a) {
        ItemStack[] r = new ItemStack[a.length];
        for (int k = 0; k < a.length; k++) r[k] = a[k] == null ? null : a[k].clone();
        return r;
    }
}
