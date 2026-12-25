package kr.yellowbear.yellowability.ability;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;

/** 헤파이스토스 (SS, 1.3.2): 닳은 장비는 수리, 안 닳은 무기·도구·갑옷은 인챈트 +1 (최대 3), 불붙은 무기 */
public class Hephaestus extends Ability {
    /** 1.3.2: 인챈트를 올릴 수 있는 가장 높은 단계 */
    static final int MAX_LEVEL = 3;

    public Hephaestus() {
        super("hephaestus", "헤파이스토스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, 10,
                "장비를 고치고 강화함 + 10초 동안 불 공격\n- 닳은 장비(가방·갑옷): 내구도를 모두 고침\n- 안 닳은 장비: 인챈트 +1 (최대 " + MAX_LEVEL + "단계)\n- 검·도끼 날카로움, 활 힘, 갑옷 보호\n- 곡괭이·삽·괭이 효율, 그 밖은 수리만\n- 근접 공격한 적: 불 3초 (10초 동안)", "불·용암·마그마 블록 피해를 받지 않음");
    }

    /** 1.3.2: 아이템 종류에 맞는 인챈트 (없으면 null = 수리만) */
    static org.bukkit.enchantments.Enchantment enchantFor(Material m) {
        String n = m.name();
        if (n.endsWith("_SWORD") || n.endsWith("_AXE")) return org.bukkit.enchantments.Enchantment.SHARPNESS;
        if (m == Material.BOW) return org.bukkit.enchantments.Enchantment.POWER;
        if (n.endsWith("_PICKAXE") || n.endsWith("_SHOVEL") || n.endsWith("_HOE")) return org.bukkit.enchantments.Enchantment.EFFICIENCY;
        if (n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS")) return org.bukkit.enchantments.Enchantment.PROTECTION;
        return null;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int fixed = 0, up = 0;
        for (ItemStack it : p.getInventory().getContents()) { // 가방·갑옷 칸·왼손 모두
            if (it == null || !(it.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable m)) continue;
            if (m.hasDamage()) { m.setDamage(0); it.setItemMeta(m); fixed++; continue; } // 닳은 것: 수리
            var en = enchantFor(it.getType());
            if (en == null) continue;
            int lv = it.getEnchantmentLevel(en);
            if (lv >= MAX_LEVEL) continue;
            it.addUnsafeEnchantment(en, lv + 1); // 안 닳은 것: 1단계 올림 (최대 3)
            up++;
        }
        kr.yellowbear.yellowability.Msg.send(p, "§6헤파이스토스: §f수리 " + fixed + "개 · 강화 " + up + "개");
        activate(p, duration());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 1f);
        p.getWorld().spawnParticle(Particle.LAVA, p.getLocation().add(0, 1, 0), 15, 0.4, 0.5, 0.4, 0);
        repeat(p, 5, duration() * 4, i -> { p.getWorld().spawnParticle(Particle.SMALL_FLAME, p.getLocation().add(0, 1, 0), 4, 0.4, 0.5, 0.4, 0.01); return true; });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p)) e.getEntity().setFireTicks(Math.max(e.getEntity().getFireTicks(), 60)); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> { e.setCancelled(true); p.setFireTicks(0); } default -> {} }
    }
}
