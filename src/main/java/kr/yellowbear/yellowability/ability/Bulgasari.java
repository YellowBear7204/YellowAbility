package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EquipmentSlot;

/** 불가사리 (S, 1.6.0): 철괴 우클릭 = 8초 동안 받는 근접 피해 40% 감소 + 나를 때린 무기 내구도 10 더 닳음 (내구도 무한이 꺼져 있을 때만). 패시브: 화살 피해 30% 감소 */
public class Bulgasari extends Ability {
    static final int SEC = 8;

    public Bulgasari() {
        super("bulgasari", "불가사리", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "8초 동안 쇠를 먹는 몸이 됨\n- 받는 근접 피해 40% 감소\n- 나를 때린 무기의 내구도가 10씩 더 닳음 (내구도 무한이 꺼져 있을 때만)",
                "화살 피해 30% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 0.6f);
        repeat(p, 10, SEC * 2, i -> { p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(0, 1, 0), 5, 0.3, 0.6, 0.3, org.bukkit.Material.IRON_BLOCK.createBlockData()); return active(p); });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent b)) return;
        if (b.getDamager() instanceof AbstractArrow) { e.setDamage(e.getDamage() * 0.7); return; }
        if (!active(p) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return;
        e.setDamage(e.getDamage() * 0.6);
        if (b.getDamager() instanceof Player a) Fx.wear(a, EquipmentSlot.HAND, 10);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
