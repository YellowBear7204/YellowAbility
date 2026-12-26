package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/** 구두쇠 (C, 1.6.0): 활을 쏠 때 30% 확률로 화살이 줄지 않음, 음식을 먹을 때 20% 확률로 음식이 줄지 않음 */
public class Miser extends Ability {
    private static boolean listening;

    public Miser() {
        super("miser", "구두쇠", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "활을 쏠 때 30% 확률로 화살이 줄지 않음\n- 음식을 먹을 때 20% 확률로 음식이 줄지 않음", SAME);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
            public void onEat(PlayerItemConsumeEvent e) {
                Player q = e.getPlayer();
                if (!e.getItem().getType().isEdible() || !plugin().abilities().has(q, Miser.this) || !plugin().game().canUseAbility(q)) return;
                if (ThreadLocalRandom.current().nextDouble() >= 0.2) return;
                ItemStack back = e.getItem().clone();
                back.setAmount(1);
                Bukkit.getScheduler().runTask(plugin(), () -> { if (q.isOnline() && !q.isDead()) for (ItemStack left : q.getInventory().addItem(back).values()) q.getWorld().dropItem(q.getLocation(), left); });
            }
        }, plugin());
    }

    @Override
    public void onShoot(Player p, EntityShootBowEvent e) {
        // 1.6.0: setConsumeItem(false) 는 1.21 에서 화살이 이미 빠진 뒤라 돌아오지 않아, 다음 틱에 1개를 직접 돌려줌 (그 화살은 주울 수 없게)
        if (e.getConsumable() == null || e.getConsumable().getType().isAir() || ThreadLocalRandom.current().nextDouble() >= 0.3) return;
        if (e.getConsumable().getType() == org.bukkit.Material.ARROW && e.getBow() != null && e.getBow().containsEnchantment(org.bukkit.enchantments.Enchantment.INFINITY)) return; // 무한은 원래 안 줄어듦
        ItemStack back = e.getConsumable().clone(); back.setAmount(1);
        if (e.getProjectile() instanceof org.bukkit.entity.AbstractArrow ar) ar.setPickupStatus(org.bukkit.entity.AbstractArrow.PickupStatus.CREATIVE_ONLY);
        Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead()) for (ItemStack left : p.getInventory().addItem(back).values()) p.getWorld().dropItem(p.getLocation(), left); });
    }
}
