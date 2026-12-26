package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.concurrent.ThreadLocalRandom;

/** 대장장이 (C, 1.6.0): 내 장비의 내구도가 절반만 닳음, 플레이어 처치 시 손에 든 무기가 전부 고쳐짐. 내구도 무한이 꺼져 있을 때만 */
public class Smith extends Ability {
    private static boolean listening;

    public Smith() {
        super("smith", "대장장이", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "내 장비의 내구도가 절반만 닳음 (내구도 무한이 꺼져 있을 때만)\n- 플레이어를 처치하면 손에 든 무기가 전부 고쳐짐", SAME);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
            public void onWear(PlayerItemDamageEvent e) {
                if (!plugin().abilities().has(e.getPlayer(), Smith.this) || !plugin().game().canUseAbility(e.getPlayer())) return;
                int d = e.getDamage(), half = d / 2 + (d % 2 == 1 && ThreadLocalRandom.current().nextBoolean() ? 1 : 0);
                if (half <= 0) e.setCancelled(true); else e.setDamage(half);
            }
        }, plugin());
    }

    @Override
    public void onKill(Player p, Player victim) {
        if (plugin().getConfig().getBoolean("내구도무한", true)) return;
        ItemStack it = p.getInventory().getItemInMainHand();
        if (it.getItemMeta() instanceof Damageable m && m.getDamage() > 0) {
            m.setDamage(0);
            it.setItemMeta(m);
            p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.4f);
        }
    }
}
