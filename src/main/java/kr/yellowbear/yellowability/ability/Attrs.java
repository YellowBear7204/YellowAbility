package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.YellowAbility;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.ArrayList;

/** 최대 체력·넉백 저항 같은 속성을 이 플러그인 이름표를 붙여 더하고, 나중에 그것만 골라 되돌림 */
public final class Attrs {
    private Attrs() {}

    public static void add(LivingEntity e, Attribute at, String key, double amount, AttributeModifier.Operation op) {
        AttributeInstance in = e.getAttribute(at);
        if (in == null) return;
        remove(e, at, key);
        in.addModifier(new AttributeModifier(new NamespacedKey(YellowAbility.get(), key), amount, op, EquipmentSlotGroup.ANY));
    }

    public static void remove(LivingEntity e, Attribute at, String key) {
        AttributeInstance in = e.getAttribute(at);
        if (in == null) return;
        NamespacedKey k = new NamespacedKey(YellowAbility.get(), key);
        for (AttributeModifier m : new ArrayList<>(in.getModifiers())) if (k.equals(m.getKey())) in.removeModifier(m);
        clampHealth(e, at, in);
    }

    /** 서버가 갑자기 꺼졌을 때 등 남아 있는 이 플러그인의 속성을 모두 지움 */
    public static void strip(LivingEntity e) {
        String ns = new NamespacedKey(YellowAbility.get(), "x").getNamespace();
        for (Attribute at : new Attribute[]{Attribute.GENERIC_MAX_HEALTH, Attribute.GENERIC_KNOCKBACK_RESISTANCE, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE, Attribute.GENERIC_JUMP_STRENGTH,
                Attribute.GENERIC_SCALE, Attribute.GENERIC_MOVEMENT_SPEED, Attribute.GENERIC_ATTACK_SPEED,
                Attribute.GENERIC_ARMOR, Attribute.GENERIC_ARMOR_TOUGHNESS, Attribute.GENERIC_ATTACK_DAMAGE, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, Attribute.GENERIC_GRAVITY,
                Attribute.GENERIC_SAFE_FALL_DISTANCE, Attribute.GENERIC_FALL_DAMAGE_MULTIPLIER, Attribute.PLAYER_SNEAKING_SPEED, Attribute.GENERIC_STEP_HEIGHT, Attribute.GENERIC_MAX_ABSORPTION}) {
            AttributeInstance in = e.getAttribute(at);
            if (in == null) continue;
            for (AttributeModifier m : new ArrayList<>(in.getModifiers())) if (ns.equals(m.getKey().getNamespace())) in.removeModifier(m);
            clampHealth(e, at, in);
        }
    }

    private static void clampHealth(LivingEntity e, Attribute at, AttributeInstance in) {
        if (at == Attribute.GENERIC_MAX_HEALTH && !e.isDead() && e.getHealth() > in.getValue()) e.setHealth(in.getValue());
    }
}
