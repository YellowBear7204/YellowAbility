package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 신데렐라 (SS, 1.6.0): 철괴 우클릭 = 12초 동안 방어력 +10, 근접 피해 +4. 끝나면 5초 동안 방어구가 아무 효과도 없음 */
public class Cinderella extends Ability {
    static final int SEC = 12, AFTER = 5;

    public Cinderella() {
        super("cinderella", "신데렐라", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 55, SEC,
                "12초 동안 마법이 걸림\n- 방어력 +10, 근접 피해 +4\n- 끝나면 5초 동안 방어구가 아무 효과도 없음 (마법이 풀림)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        Fx.attr(p, Attribute.GENERIC_ARMOR, "cinderella_dress", 10, AttributeModifier.Operation.ADD_NUMBER, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 1.6f);
        repeat(p, 10, SEC * 2 + 1, i -> {
            if (i < SEC * 2) { p.getWorld().spawnParticle(Particle.WAX_OFF, p.getLocation().add(0, 1, 0), 4, 0.3, 0.6, 0.3, 0); return true; }
            Fx.armorCut(p, "cinderella_midnight", 1, AFTER);
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.6f);
            Msg.bar(p, "§c자정이 되어 마법이 풀렸어요 (" + AFTER + "초 동안 방어구 효과 없음)");
            return false;
        });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (active(p)) e.setDamage(e.getDamage() + 4); }

    @Override
    public void reset(Player p) { deactivate(p); Fx.unattr(p, "cinderella_dress"); Fx.armorUncut(p, "cinderella_midnight"); }
}
