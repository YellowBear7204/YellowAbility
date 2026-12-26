package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** 그렘린 (A, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 장비 하나를 6초 동안 고장: 무작위로 방어구 1개(효과 없음) 또는 손에 든 무기(피해 절반) */
public class Gremlin extends Ability {
    static final int SEC = 6;
    record Broken(Material weapon, long until) {}
    static final Map<UUID, Broken> WEAPON = new HashMap<>();
    private static boolean listening;

    public Gremlin() {
        super("gremlin", "그렘린", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "바라보는 적의 장비 하나를 고장 냄 (최대 15칸, 6초 동안)\n- 무작위로 방어구 1개(효과 없음) 또는 손에 든 무기(피해 절반)\n- 고장 낼 장비가 없어도 쿨타임이 돎",
                null);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Jam(), plugin()); Fx.onClear(WEAPON::clear); } }

    static double value(ItemStack it, EquipmentSlot slot, Attribute a) {
        if (it == null || it.getType().isAir()) return 0;
        double v = 0;
        var mods = it.getItemMeta() != null && it.getItemMeta().hasAttributeModifiers() ? it.getItemMeta().getAttributeModifiers(a) : it.getType().getDefaultAttributeModifiers(slot).get(a);
        if (mods != null) for (AttributeModifier m : mods) if (m.getOperation() == AttributeModifier.Operation.ADD_NUMBER) v += m.getAmount();
        return v;
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null || t.getEquipment() == null) return fail(p, "바라보는 적이 없어요");
        List<EquipmentSlot> armor = new ArrayList<>();
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (value(t.getEquipment().getItem(s), s, Attribute.GENERIC_ARMOR) > 0) armor.add(s);
        ItemStack hand = t.getEquipment().getItemInMainHand();
        boolean weapon = !hand.getType().isAir() && value(hand, EquipmentSlot.HAND, Attribute.GENERIC_ATTACK_DAMAGE) > 0;
        int pick = new Random().nextInt(armor.size() + (weapon ? 1 : 0) + (armor.isEmpty() && !weapon ? 1 : 0));
        t.getWorld().spawnParticle(Particle.SMOKE, t.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 0.8f);
        if (pick < armor.size()) {
            EquipmentSlot s = armor.get(pick);
            ItemStack it = t.getEquipment().getItem(s);
            Fx.attr(t, Attribute.GENERIC_ARMOR, "gremlin_armor", -value(it, s, Attribute.GENERIC_ARMOR), AttributeModifier.Operation.ADD_NUMBER, SEC);
            Fx.attr(t, Attribute.GENERIC_ARMOR_TOUGHNESS, "gremlin_tough", -value(it, s, Attribute.GENERIC_ARMOR_TOUGHNESS), AttributeModifier.Operation.ADD_NUMBER, SEC);
            if (t instanceof Player q) Msg.bar(q, "§c" + (switch (s) { case HEAD -> "투구"; case CHEST -> "갑옷"; case LEGS -> "바지"; default -> "신발"; }) + "이(가) 고장 났어요! (" + SEC + "초)");
        } else if (weapon) {
            WEAPON.put(t.getUniqueId(), new Broken(hand.getType(), System.currentTimeMillis() + SEC * 1000L));
            if (t instanceof Player q) Msg.bar(q, "§c손에 든 무기가 고장 났어요! 피해 절반 (" + SEC + "초)");
        }
        return true;
    }

    static final class Jam implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHit(EntityDamageByEntityEvent e) {
            if (WEAPON.isEmpty() || !(e.getDamager() instanceof LivingEntity a) || a.getEquipment() == null) return;
            Broken b = WEAPON.get(a.getUniqueId());
            if (b == null) return;
            if (b.until() < System.currentTimeMillis()) { WEAPON.remove(a.getUniqueId()); return; }
            if (a.getEquipment().getItemInMainHand().getType() == b.weapon()) e.setDamage(e.getDamage() * 0.5);
        }
    }
}
