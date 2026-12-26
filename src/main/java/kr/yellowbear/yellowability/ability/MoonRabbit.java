package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 달토끼 (C, 1.6.0): 철괴 우클릭 = 떡 2개 (최대 4개). 떡을 우클릭해 먹으면 체력 2 회복 (배고픔 고정 중에도, 누구나). 패시브: 점프 강화 I */
public class MoonRabbit extends Ability {
    static NamespacedKey KEY;
    private static boolean listening;

    public MoonRabbit() {
        super("moonrabbit", "달토끼", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "떡방아를 찧어 떡 2개를 만듦\n- 떡 1개를 먹으면 체력 2 회복\n- 최대 4개까지만 가질 수 있음\n- 적에게 뺏긴 떡은 그 적도 먹을 수 있음",
                "점프 높이 조금 증가 (점프 강화 I)");
    }

    @Override
    public java.util.Map<PotionEffectType, Integer> constant() { return java.util.Map.of(PotionEffectType.JUMP_BOOST, 1); }

    static boolean cake(ItemStack i) { return i != null && KEY != null && i.getType() == Material.PUMPKIN_PIE && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(KEY, PersistentDataType.BYTE); }

    static ItemStack make(int n) {
        ItemStack i = new ItemStack(Material.PUMPKIN_PIE, n);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName("§f떡");
        m.setLore(List.of("§7우클릭해 먹으면 체력 2 회복"));
        m.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE, (byte) 1);
        i.setItemMeta(m);
        return i;
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        KEY = new NamespacedKey(plugin(), "moon_cake");
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.LOW)
            public void onUse(PlayerInteractEvent e) {
                if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
                ItemStack it = e.getItem();
                if (!cake(it)) return;
                e.setCancelled(true);
                Player q = e.getPlayer();
                if (q.getHealth() >= maxHealth(q)) { Msg.bar(q, "§7체력이 가득해요"); return; }
                it.setAmount(it.getAmount() - 1);
                if (e.getHand() == EquipmentSlot.OFF_HAND) q.getInventory().setItemInOffHand(it.getAmount() <= 0 ? null : it); else q.getInventory().setItemInMainHand(it.getAmount() <= 0 ? null : it);
                heal(q, 2);
                q.getWorld().playSound(q.getLocation(), Sound.ENTITY_GENERIC_EAT, 1f, 1.2f);
            }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int have = 0;
        for (ItemStack i : p.getInventory().getContents()) if (cake(i)) have += i.getAmount();
        int n = Math.min(2, 4 - have);
        if (n <= 0) return fail(p, "떡은 4개까지만 가질 수 있어요");
        for (ItemStack left : p.getInventory().addItem(make(n)).values()) p.getWorld().dropItem(p.getLocation(), left);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_WOOD_HIT, 1.5f, 1.2f);
        Msg.bar(p, "§f떡 " + n + "개를 만들었어요");
        return true;
    }
}
