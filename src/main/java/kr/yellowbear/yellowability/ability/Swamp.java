package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 늪 (A, 1.6.0, 새 능력): 철괴 우클릭 = 바라보는 곳(15칸)에 반경 5칸 늪 (8초), 안의 적 구속 III + 점프 불가. 나는 영향 없음 */
public class Swamp extends Ability {
    static final int RANGE = 15, SEC = 8;
    static final double R = 5;
    static final Particle.DustOptions MUD = new Particle.DustOptions(Color.fromRGB(70, 90, 40), 1.6f);

    public Swamp() {
        super("swamp", "늪", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30, SEC,
                "바라보는 곳에 늪을 만듦 (최대 " + RANGE + "칸, 반경 5칸, 8초 동안)\n- 안의 적: 구속 III + 점프 불가\n- 나는 영향 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), RANGE, org.bukkit.FluidCollisionMode.ALWAYS, true);
        if (r == null) return fail(p, RANGE + "칸 안의 바닥을 바라봐 주세요");
        Location c = r.getHitPosition().toLocation(p.getWorld()).add(0, 0.2, 0);
        c.getWorld().playSound(c, Sound.BLOCK_MUD_PLACE, 2f, 0.6f);
        repeat(p, 10, SEC * 2, i -> {
            for (int k = 0; k < 25; k++) { double a = Math.random() * Math.PI * 2, d = Math.sqrt(Math.random()) * R; c.getWorld().spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * d, c.getY(), c.getZ() + Math.sin(a) * d, 1, 0, 0, 0, 0, MUD); }
            for (LivingEntity t : enemies(p, c, R)) {
                if (Math.abs(t.getLocation().getY() - c.getY()) > 3) continue;
                effect(t, PotionEffectType.SLOWNESS, 0.8, 3);
                Fx.attr(t, Attribute.GENERIC_JUMP_STRENGTH, "swamp_mud", -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1, 0.6);
            }
            return true;
        });
        return true;
    }
}
