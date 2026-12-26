package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 수르트 (S, 1.6.0): 철괴 우클릭 = 6초 동안 불의 대검: 근접 공격 거리 +2칸, 때린 적 불붙음 3초. 패시브: 화염 피해 50% 감소 */
public class Surtr extends Ability {
    static final int SEC = 6;

    public Surtr() {
        super("surtr", "수르트", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "6초 동안 불의 대검을 듦\n- 근접 공격 거리 +2칸\n- 때린 적에게 불붙음 3초",
                "화염 피해 50% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        Fx.attr(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, "surtr_blade", 2, AttributeModifier.Operation.ADD_NUMBER, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.5f, 0.6f);
        repeat(p, 5, SEC * 4, i -> { p.getWorld().spawnParticle(Particle.FLAME, p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.5)), 4, 0.2, 0.2, 0.2, 0.01); return active(p); });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p)) e.getEntity().setFireTicks(Math.max(e.getEntity().getFireTicks(), 60)); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> e.setDamage(e.getDamage() * 0.5); default -> { } }
    }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, "surtr_blade"); }
}
