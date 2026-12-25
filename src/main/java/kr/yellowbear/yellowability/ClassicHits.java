package kr.yellowbear.yellowability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.Egg;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

/** 1.8 처럼: 검이 옆 상대까지 때리지 않음 (/ya sweep on|off), 눈덩이·계란에 맞으면 밀려남. 경기 밖에서도 모두에게 적용 */
public class ClassicHits implements Listener {
    private static final Enchantment SWEEP = Enchantment.SWEEPING_EDGE, INSTEAD = Enchantment.UNBREAKING;
    private final YellowAbility plugin;
    public ClassicHits(YellowAbility plugin) { this.plugin = plugin; }

    /** 휩쓸기가 있는지 (원래 마크처럼) */
    public boolean sweep() { return !plugin.getConfig().getBoolean("휩쓸기없음", true); }

    // ---------- 휩쓸기 ----------

    /** 피해를 막으면 밀려나는 것도 없음. 휩쓸기 인챈트로 커진 피해도 같은 종류라 함께 막힘 */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSweep(EntityDamageByEntityEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK && !sweep()) e.setCancelled(true);
    }

    /** 마법 부여대에 보이는 것과 실제로 붙는 것을 똑같이 내구성으로 바꿈 */
    @EventHandler
    public void onOffer(PrepareItemEnchantEvent e) {
        if (sweep()) return;
        for (EnchantmentOffer o : e.getOffers()) if (o != null && o.getEnchantment().equals(SWEEP)) o.setEnchantment(INSTEAD);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        if (sweep()) return;
        Integer lv = e.getEnchantsToAdd().remove(SWEEP);
        if (lv != null) e.getEnchantsToAdd().putIfAbsent(INSTEAD, lv);
    }

    /** 모루로 새로 붙이거나 올릴 수 없음. 이미 붙어 있던 것은 그대로 두지만 효과가 없음 */
    @EventHandler
    public void onAnvil(PrepareAnvilEvent e) {
        ItemStack out = e.getResult(), left = e.getInventory().getItem(0);
        if (sweep() || out == null || left == null || level(out) <= level(left)) return;
        ItemStack r = out.clone();
        set(r, SWEEP, level(left));
        e.setResult(same(r, left) ? null : r); // 휩쓸기 말고 바뀌는 것이 없으면 합치지 않음
    }

    @EventHandler
    public void onLoot(LootGenerateEvent e) { if (!sweep()) for (ItemStack it : e.getLoot()) replace(it); }

    @EventHandler
    public void onTrade(VillagerAcquireTradeEvent e) {
        MerchantRecipe r = e.getRecipe();
        ItemStack out = r.getResult();
        if (sweep() || !replace(out)) return;
        MerchantRecipe n = new MerchantRecipe(out, r.getUses(), r.getMaxUses(), r.hasExperienceReward(), r.getVillagerExperience(), r.getPriceMultiplier());
        n.setIngredients(r.getIngredients());
        e.setRecipe(n);
    }

    private static int level(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return 0;
        return it.getItemMeta() instanceof EnchantmentStorageMeta b ? b.getStoredEnchantLevel(SWEEP) : it.getEnchantmentLevel(SWEEP);
    }

    private static void set(ItemStack it, Enchantment en, int lv) {
        ItemMeta m = it.getItemMeta();
        if (m instanceof EnchantmentStorageMeta b) { b.removeStoredEnchant(en); if (lv > 0) b.addStoredEnchant(en, lv, true); }
        else { m.removeEnchant(en); if (lv > 0) m.addEnchant(en, lv, true); }
        it.setItemMeta(m);
    }

    private static boolean replace(ItemStack it) {
        int lv = level(it);
        if (lv == 0) return false;
        set(it, SWEEP, 0);
        ItemMeta m = it.getItemMeta();
        if (!(m instanceof EnchantmentStorageMeta b ? b.hasStoredEnchant(INSTEAD) : m.hasEnchant(INSTEAD))) set(it, INSTEAD, lv);
        return true;
    }

    /** 모루가 올리는 수리 비용은 빼고 비교 */
    private static boolean same(ItemStack a, ItemStack b) {
        ItemStack x = a.clone(), y = b.clone();
        for (ItemStack it : new ItemStack[]{x, y}) {
            if (!(it.getItemMeta() instanceof org.bukkit.inventory.meta.Repairable r)) continue;
            r.setRepairCost(0);
            it.setItemMeta(r);
        }
        return x.isSimilar(y);
    }

    // ---------- 눈덩이·계란 ----------

    /** 피해 없이 평타처럼 밀려남. 활처럼 내가 던진 것도 몸에서 벗어난 뒤 돌아오면 나도 맞음. 무적·아군이면 앞에서 취소되어 여기 오지 않음. 능력으로 던진 것은 제외 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onThrown(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Snowball || e.getDamager() instanceof Egg) || !(e.getEntity() instanceof Player v)) return;
        Projectile d = (Projectile) e.getDamager();
        if (d.hasMetadata("ya_owner") || !plugin.getConfig().getBoolean("눈덩이넉백", true)) return;
        Vector go = d.getVelocity().setY(0);
        if (go.lengthSquared() < 1.0E-4) go = v.getLocation().toVector().subtract(d.getLocation().toVector()).setY(0);
        Vector push = go.lengthSquared() < 1.0E-4 ? new Vector(0, 0.15, 0) : go.normalize().multiply(0.4).setY(0.15); // 바로 위에서 떨어지면 옆으로는 안 밀림
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!v.isValid() || v.isDead()) return;
            if (!kr.yellowbear.yellowability.ability.Painless.immune(v)) v.setVelocity(push); // 1.4.1: 무통증은 눈덩이에 안 밀림
            v.playHurtAnimation(0);
            v.getWorld().playSound(v.getLocation(), Sound.ENTITY_PLAYER_HURT, SoundCategory.PLAYERS, 1, (float) (0.9 + Math.random() * 0.2));
        });
    }
}
