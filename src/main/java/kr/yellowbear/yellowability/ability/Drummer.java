package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 북치기 (B, 1.6.0): 철괴 우클릭 = 6초 동안 북을 쳐 땅을 울림 (8칸 안), 안의 적 점프 불가 */
public class Drummer extends Ability {
    static final int SEC = 6;

    public Drummer() {
        super("drummer", "북치기", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "6초 동안 북을 쳐 땅을 울림 (8칸 안)\n- 안의 적: 점프 불가",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        repeat(p, 5, SEC * 4, i -> {
            if (i % 4 == 0) { p.getWorld().playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 2f, 0.6f); p.getWorld().spawnParticle(Particle.NOTE, p.getLocation().add(0, 2.2, 0), 3, 0.4, 0.2, 0.4, 1); }
            for (LivingEntity t : enemies(p, 8)) Fx.attr(t, Attribute.GENERIC_JUMP_STRENGTH, "drum_beat", -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1, 0.4);
            return true;
        });
        return true;
    }
}
