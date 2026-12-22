package kr.yellowbear.yellowability;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 서버가 켜진 동안 늘(경기 밖에서도) 검·도끼·곡괭이·삽·괭이 피해를 정한 값으로. 아이템의 공격 피해 속성을 바꾸므로 설명에 보이는 숫자와 실제 피해가 같고,
 * 날카로움·치명타·힘·능력 추가 피해는 원래처럼 그 위에 더해짐
 */
public class Axes implements Listener {
    /** 맨손 1을 포함한 피해 = 설명에 보이는 값. 도끼·괭이는 Minecraft 1.8 값, 검·삽·곡괭이는 Minecraft 1.8 값보다 1 낮게 (사용자 요청). 네더라이트는 다이아몬드 + 1 */
    private static final Map<Material, Integer> DAMAGE = new java.util.HashMap<>();
    static {
        Object[] t = {Material.WOODEN_SWORD, 4, Material.GOLDEN_SWORD, 4, Material.STONE_SWORD, 5, Material.IRON_SWORD, 6, Material.DIAMOND_SWORD, 7, Material.NETHERITE_SWORD, 8,
            Material.WOODEN_SHOVEL, 1, Material.GOLDEN_SHOVEL, 1, Material.STONE_SHOVEL, 2, Material.IRON_SHOVEL, 3, Material.DIAMOND_SHOVEL, 4, Material.NETHERITE_SHOVEL, 5,
            Material.WOODEN_PICKAXE, 2, Material.GOLDEN_PICKAXE, 2, Material.STONE_PICKAXE, 3, Material.IRON_PICKAXE, 4, Material.DIAMOND_PICKAXE, 5, Material.NETHERITE_PICKAXE, 6,
            Material.WOODEN_AXE, 3, Material.GOLDEN_AXE, 3, Material.STONE_AXE, 4, Material.IRON_AXE, 5, Material.DIAMOND_AXE, 6, Material.NETHERITE_AXE, 7};
        DAMAGE.clear();
        for (int i = 0; i < t.length; i += 2) DAMAGE.put((Material) t[i], (Integer) t[i + 1]);
        for (Material m : Material.values()) if (m.name().endsWith("_HOE") && !m.isLegacy()) DAMAGE.put(m, 1); // 1.8 괭이는 맨손과 같음
    }
    private final YellowAbility plugin;
    private final NamespacedKey mark, loreKey;
    public Axes(YellowAbility plugin) {
        this.plugin = plugin;
        mark = new NamespacedKey(plugin, "axe");
        loreKey = new NamespacedKey(plugin, "weapon_lore");
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { // 상자에서 꺼내거나 명령어로 받은 도끼까지
            for (Player p : Bukkit.getOnlinePlayers()) apply(p);
        }, 5L, 5L);
    }

    private boolean on(HumanEntity h) {
        return h instanceof Player && plugin.weaponOld();
    }

    /** 가방 안의 도끼를 모두 1.8 값으로 */
    public void apply(Player p) {
        boolean weapons = on(p);
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            boolean ch = weapons && convert(it);
            ch |= decorate(it);
            if (ch) inv.setItem(i, it);
        }
    }

    /** 인챈트로 늘어나는 피해를 설명 줄로 (실제 적용값 그대로). 바뀐 게 없으면 false */
    public boolean decorate(ItemStack it) {
        if (it == null) return false;
        Integer d = DAMAGE.get(it.getType());
        boolean armor = armor(it.getType());
        if (d == null && !armor) return false;
        ItemMeta m = it.getItemMeta();
        List<String> add = new ArrayList<>();
        int sh = m.getEnchantLevel(org.bukkit.enchantments.Enchantment.SHARPNESS);
        if (d != null && plugin.weaponOld() && sh > 0) { double b = SHARP_18 * sh; add.add("§9날카로움 " + roman(sh) + ": +" + trim2(b) + " 피해 (합계 " + trim2(d + b) + ")"); }
        int pl = m.getEnchantLevel(org.bukkit.enchantments.Enchantment.PROTECTION);
        if (armor && protectOld() && pl > 0) add.add("§9보호 " + roman(pl) + ": " + points18(pl) + "점 (Minecraft 1.8)");
        List<String> want = ours(m);
        want.addAll(add);
        List<String> cur = m.hasLore() ? m.getLore() : List.of();
        Integer had = m.getPersistentDataContainer().get(loreKey, PersistentDataType.INTEGER);
        if (want.equals(cur) && (had == null ? 0 : had) == add.size()) return false;
        m.setLore(want.isEmpty() ? null : want);
        if (add.isEmpty()) m.getPersistentDataContainer().remove(loreKey); else m.getPersistentDataContainer().set(loreKey, PersistentDataType.INTEGER, add.size());
        it.setItemMeta(m);
        return true;
    }

    private static String trim2(double v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(Math.round(v * 100) / 100.0); }

    /** Minecraft 1.8 날카로움: 단계당 +1.25 */
    private static final double SHARP_18 = 1.25;

    /** 갑옷 방어력 + 보호 인챈트를 Minecraft 1.8 방식으로 (/ya armor) */
    public boolean protectOld() { return plugin.getConfig().getBoolean("방어1_8", true); }

    private static boolean armor(Material t) { String n = t.name(); return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS"); }

    /** Minecraft 1.8 보호 점수: I 1, II 2, III 3, IV 5 */
    static int points18(int level) { return (int) Math.floor((6 + level * level) * 0.75 / 3); }

    /** 날카로움 추가 피해를 Minecraft 1.8 값으로 (지금 마크 값 0.5 × 단계 + 0.5 를 빼고 1.25 × 단계) */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK || !plugin.weaponOld()) return;
        if (kr.yellowbear.yellowability.ability.Ability.dealing()) return; // 능력 기술 피해는 숫자 그대로 (칼 날카로움 안 더함)
        ItemStack it = p.getInventory().getItemInMainHand();
        if (!DAMAGE.containsKey(it.getType())) return;
        int sh = it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.SHARPNESS);
        if (sh <= 0) return;
        float charge = p.getAttackCooldown(); // 게이지가 덜 찼으면 지금 마크처럼 인챈트 피해도 줄어듦
        e.setDamage(Math.max(0, e.getDamage() + (SHARP_18 * sh - (0.5 * sh + 0.5)) * charge));
    }

    /**
     * 갑옷 방어력: Minecraft 1.8 처럼 1점마다 4% (최대 20점), 공격 세기·방어 강도 상관없음. 그다음
     * 보호(일반 보호)를 Minecraft 1.8 방식으로: 조각 점수(I 1, II 2, III 3, IV 5) 합 최대 25, 맞을 때마다 50~100% 무작위 곱해 올림,
     * 다른 보호(화염·폭발·발사체·가벼운 착지)의 지금 마크 점수와 합쳐 최대 20, 1점당 4% 감소. 갑옷 방어력 계산은 그대로
     */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHurt(org.bukkit.event.entity.EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !protectOld()) return;
        // 능력 기술 피해는 지금 마크(1.21.1) 갑옷·보호 계산 그대로 → 방어 방식을 바꿔도 능력 세기는 같음
        if (kr.yellowbear.yellowability.ability.Ability.dealing()) return;
        var M = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.class;
        var MAGIC = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.MAGIC;
        org.bukkit.event.entity.EntityDamageEvent.DamageModifier AR = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.ARMOR, BASE = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.BASE, BLOCK = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.BLOCKING, HAT = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.HARD_HAT;
        boolean hasAr = e.isApplicable(AR), hasMg = e.isApplicable(MAGIC);
        double vAr = hasAr ? e.getDamage(AR) : 0, vMg = hasMg ? e.getDamage(MAGIC) : 0; // 지금 마크가 계산한 값
        double a18 = vAr, m18 = vMg;
        if (hasAr && vAr != 0) { // 갑옷이 막는 피해일 때만: 1점마다 4%
            var at = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_ARMOR);
            double pts = Math.min(20, at == null ? 0 : at.getValue()), raw = e.getDamage(BASE) + (e.isApplicable(BLOCK) ? e.getDamage(BLOCK) : 0) + (e.isApplicable(HAT) ? e.getDamage(HAT) : 0);
            a18 = -Math.max(0, raw) * pts * 0.04;
        }
        // 저항 효과는 갑옷 다음에 깎이므로 1.8 갑옷 결과에 같은 비율로
        var RES = org.bukkit.event.entity.EntityDamageEvent.DamageModifier.RESISTANCE;
        boolean hasRes = e.isApplicable(RES);
        double pre = e.getDamage(BASE) + (e.isApplicable(BLOCK) ? e.getDamage(BLOCK) : 0) + (e.isApplicable(HAT) ? e.getDamage(HAT) : 0);
        double vRes = hasRes ? e.getDamage(RES) : 0, rr = pre + vAr > 0 ? vRes / (pre + vAr) : 0, r18 = rr * Math.max(0, pre + a18);
        int gen = 0, gen18 = 0;
        for (ItemStack it : p.getInventory().getArmorContents()) {
            if (it == null) continue;
            int l = it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.PROTECTION);
            gen += l; gen18 += l > 0 ? points18(l) : 0;
        }
        if (hasMg && vMg != 0 && gen > 0) { // 보호 인챈트가 막는 피해일 때만
            int other = 0;
            for (ItemStack it : p.getInventory().getArmorContents()) {
                if (it == null) continue;
                switch (e.getCause()) {
                    case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> other += 2 * it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.FIRE_PROTECTION);
                    case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> other += 2 * it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.BLAST_PROTECTION);
                    case PROJECTILE -> other += 2 * it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.PROJECTILE_PROTECTION);
                    case FALL -> other += 3 * it.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.FEATHER_FALLING);
                    default -> {}
                }
            }
            int p18 = (int) Math.ceil(Math.min(25, gen18) * (0.5 + java.util.concurrent.ThreadLocalRandom.current().nextDouble() * 0.5));
            int epf = Math.min(20, Math.min(20, p18) + other);
            double before = a18 + r18; // 갑옷(1.8)·저항까지 깎인 피해
            for (var mod : M.getEnumConstants())
                if (mod != MAGIC && mod != AR && mod != RES && mod != org.bukkit.event.entity.EntityDamageEvent.DamageModifier.ABSORPTION && e.isApplicable(mod)) before += e.getDamage(mod);
            m18 = -Math.max(0, before) * epf / 25.0;
        }
        // 평타에 더해진 능력 추가 피해(예: +4)는 그 몫만 지금 마크 계산으로
        double base = e.getDamage(BASE), extra = Math.min(base, kr.yellowbear.yellowability.ability.Ability.extra(e)), k = base > 0 ? extra / base : 0;
        if (hasAr) e.setDamage(AR, a18 * (1 - k) + vAr * k);
        if (hasRes) e.setDamage(RES, r18 * (1 - k) + vRes * k);
        if (hasMg) e.setDamage(MAGIC, m18 * (1 - k) + vMg * k);
    }

    private static String roman(int n) { String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"}; return n >= 0 && n < r.length ? r[n] : String.valueOf(n); }

    /** 바꿨으면 true. 이미 바꾼 도끼는 그대로 (다이아몬드 → 네더라이트처럼 재료가 달라지면 다시 바꿈) */
    private boolean convert(ItemStack it) {
        Integer d = it == null ? null : DAMAGE.get(it.getType());
        if (d == null) return false;
        ItemMeta m = it.getItemMeta();
        Integer old = m.getPersistentDataContainer().get(mark, PersistentDataType.INTEGER);
        boolean speed = !plugin.getConfig().getBoolean("옛날전투", true);
        int code = (speed ? d + 100 : d) + 2000; // 1.3.3: 검·삽·곡괭이 값을 바꿈 // 공격 딜레이 설정이 바뀌면 다시 바꿈
        if (old != null && old == code || old == null && m.hasAttributeModifiers()) return false; // 다른 곳에서 속성을 정한 특별한 도끼는 안 건드림
        Multimap<Attribute, AttributeModifier> a = LinkedHashMultimap.create();
        a.put(Attribute.GENERIC_ATTACK_DAMAGE, new AttributeModifier(NamespacedKey.minecraft("base_attack_damage"), d - 1, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        if (speed) // 게이지가 있으면 원래 도끼 속도, 1.8 방식이면 1.8 처럼 속도 줄이 없음
            it.getType().getDefaultAttributeModifiers(org.bukkit.inventory.EquipmentSlot.HAND).get(Attribute.GENERIC_ATTACK_SPEED).forEach(x -> a.put(Attribute.GENERIC_ATTACK_SPEED, x));
        m.setAttributeModifiers(a);
        m.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES); // 1.3.3 시험판이 숨긴 속성 줄 다시 보이게
        m.getPersistentDataContainer().set(mark, PersistentDataType.INTEGER, code);
        it.setItemMeta(m);
        return true;
    }

    /** 전에 적어 둔 우리 줄을 뺀 설명 */
    private List<String> ours(ItemMeta m) {
        List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
        Integer n = m.getPersistentDataContainer().get(loreKey, PersistentDataType.INTEGER);
        if (n != null) for (int i = 0; i < n && !lore.isEmpty(); i++) lore.remove(lore.size() - 1);
        return lore;
    }

    private static String trim(double v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(Math.round(v * 10) / 10.0); }

    /** 끄면 모두의 가방·엔더 상자 무기를 원래대로 */
    public void revertAll() { for (Player p : Bukkit.getOnlinePlayers()) { revert(p.getInventory()); revert(p.getEnderChest()); } }

    /** 바꾼 무기를 원래대로 */
    public void revert(Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || !DAMAGE.containsKey(it.getType())) continue;
            ItemMeta m = it.getItemMeta();
            if (!m.getPersistentDataContainer().has(mark, PersistentDataType.INTEGER)) continue;
            m.setAttributeModifiers(null);
            List<String> lore = ours(m);
            m.setLore(lore.isEmpty() ? null : lore);
            m.getPersistentDataContainer().remove(loreKey);
            m.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            m.getPersistentDataContainer().remove(mark);
            it.setItemMeta(m);
            inv.setItem(i, it);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !on(p)) return;
        ItemStack it = e.getItem().getItemStack();
        boolean ch = convert(it);
        if (decorate(it) || ch) e.getItem().setItemStack(it);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        ItemStack it = e.getInventory().getResult();
        if (it != null && on(e.getView().getPlayer()) && (convert(it) | decorate(it))) e.getInventory().setResult(it);
    }

    /** 모루 결과물에도 바로 */
    @EventHandler
    public void onAnvil(org.bukkit.event.inventory.PrepareAnvilEvent e) {
        ItemStack it = e.getResult();
        if (it != null && on(e.getView().getPlayer()) && (convert(it) | decorate(it))) e.setResult(it);
    }

    /** 마법 부여대: 인챈트가 붙은 다음 틱에 */
    @EventHandler(ignoreCancelled = true)
    public void onEnchant(org.bukkit.event.enchantment.EnchantItemEvent e) {
        var inv = e.getInventory();
        Bukkit.getScheduler().runTask(plugin, () -> { ItemStack it = inv.getItem(0); if (it != null && on(e.getEnchanter()) && (convert(it) | decorate(it))) inv.setItem(0, it); });
    }
}
