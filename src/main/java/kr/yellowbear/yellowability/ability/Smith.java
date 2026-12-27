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

/** 대장장이 (F, 1.6.0): 내 장비의 내구도가 절반만 닳음, 플레이어 처치 시 손에 든 무기가 전부 고쳐짐 (내구도 무한이 꺼져 있을 때만). 1.6.6: 처치하면 손에 든 검·도끼 날카로움 +1 (최대 III) */
public class Smith extends Ability {
    private static boolean listening;

    public Smith() {
        super("smith", "대장장이", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "내 장비의 내구도가 절반만 닳음 (내구도 무한이 꺼져 있을 때만)\n- 플레이어를 처치하면 손에 든 무기가 전부 고쳐짐\n- 플레이어를 처치하면 손에 든 검·도끼에 날카로움 +1 (최대 III)", SAME);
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
        ItemStack it = p.getInventory().getItemInMainHand();
        // 1.6.6: 날카로움 +1 (최대 III, 헤파이스토스 강화와 같은 한도). 이미 III 이상이면 그대로
        if (Hephaestus.enchantFor(it.getType()) == org.bukkit.enchantments.Enchantment.SHARPNESS) {
            int lv = it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.SHARPNESS);
            if (lv < Hephaestus.MAX_LEVEL) {
                it.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, lv + 1);
                p.playSound(p.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 1f, 1.2f);
                kr.yellowbear.yellowability.Msg.bar(p, "§6대장장이: 날카로움 " + roman(lv + 1));
            }
        }
        if (plugin().getConfig().getBoolean("내구도무한", true)) return;
        if (it.getItemMeta() instanceof Damageable m && m.getDamage() > 0) {
            m.setDamage(0);
            it.setItemMeta(m);
            p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.4f);
        }
    }
    private static String roman(int n) { return n == 1 ? "I" : n == 2 ? "II" : "III"; }
}
