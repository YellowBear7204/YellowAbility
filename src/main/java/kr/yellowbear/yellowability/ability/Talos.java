package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 탈로스 (S, 1.6.0): 철괴 우클릭 = 7초 동안 청동 몸, 받는 피해 70% 감소, 이동 불가·밀림 같은 방해 효과에 안 걸림, 이동 속도 20% 감소 */
public class Talos extends Ability {
    static final int SEC = 7;
    private static boolean resisting;

    public Talos() {
        super("talos", "탈로스", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, SEC,
                "7초 동안 청동 몸이 되어 받는 피해 70% 감소\n- 그동안 이동 불가·밀림 같은 방해 효과에 걸리지 않음\n- 이동 속도 20% 감소",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (!resisting) {
            resisting = true;
            Fx.resist((t, kind) -> t instanceof Player q && plugin().abilities().has(q, this) && active(q) && (kind.equals("root") || kind.equals("hold") || kind.equals("knock") || kind.equals("sleep") || kind.equals("control") || kind.equals("fear")) ? 0 : 1);
        }
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        Fx.release(p);
        Fx.unroot(p);
        Fx.attr(p, Attribute.GENERIC_MOVEMENT_SPEED, "talos_bronze", -0.2, AttributeModifier.Operation.MULTIPLY_SCALAR_1, SEC);
        Fx.attr(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "talos_kb", 1, AttributeModifier.Operation.ADD_NUMBER, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_PLACE, 1f, 0.8f);
        repeat(p, 10, SEC * 2, i -> { p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 4, 0.3, 0.6, 0.3, org.bukkit.Material.COPPER_BLOCK.createBlockData()); return active(p); });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (active(p) && e.getCause() != EntityDamageEvent.DamageCause.VOID && e.getCause() != EntityDamageEvent.DamageCause.KILL) e.setDamage(e.getDamage() * 0.3); }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, "talos_bronze"); Fx.unattr(p, "talos_kb"); }
}
