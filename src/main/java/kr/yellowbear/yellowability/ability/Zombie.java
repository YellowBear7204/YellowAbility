package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EntityEquipment;

/**
 * 좀비 (B, 1.5.0): 피해를 받으면 25% 확률로 좀비 1마리가 도우러 옴 (체력 10, 피해 3, 15초), 한 번에 최대 3마리.
 * 적을 처치하면 그 자리에서 좀비 1마리가 일어남 (20초). 패시브: 낮에 투구 없이 하늘이 보이면 몸에 불, 받는 피해 5% 감소
 */
public class Zombie extends Ability {
    static final double CHANCE = 0.25, HP = 10, HIT = 3, CUT = 0.05;
    static final int HELP_SEC = 15, RISE_SEC = 20, MAX = 3;

    public Zombie() {
        super("zombie", "좀비", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "피해를 받으면 25% 확률로 좀비 1마리가 도우러 옴\n- 좀비: 체력 10, 피해 3 (보통 난이도 기준, 난이도에 따라 달라짐), 15초 뒤 사라짐\n- 한 번에 최대 3마리\n- 플레이어를 처치하면 그 자리에서 좀비 1마리가 일어남 (20초)",
                "낮에 투구 없이 하늘이 보이는 곳에 있으면 몸에 불이 붙음\n- 받는 피해 5% 감소");
    }

    @Override
    public void onGain(Player p) { Minions.listen(); tick(20, this::sunburn); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        e.setDamage(e.getDamage() * (1 - CUT));
        if (e.getDamage() <= 0 || Math.random() >= CHANCE || plugin().game().invincible(p)) return;
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> { if (p.isOnline() && !p.isDead() && holds(p)) call(p, p.getLocation(), HELP_SEC); });
    }

    @Override
    public void onKill(Player p, Player victim) { call(p, victim.getLocation(), RISE_SEC); }

    private void call(Player p, Location at, int sec) {
        if (Minions.count(p) >= MAX) return;
        org.bukkit.entity.Zombie z = track(p, at.getWorld().spawn(at, org.bukkit.entity.Zombie.class, m -> {
            m.setAdult();
            m.setCanBreakDoors(false);
            m.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(HP);
            m.setHealth(HP);
            m.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE).setBaseValue(HIT);
            m.setCustomName("§2" + p.getName() + "의 좀비");
            m.setCustomNameVisible(true);
            EntityEquipment eq = m.getEquipment();
            if (eq != null) { eq.clear(); eq.setHelmetDropChance(0); eq.setItemInMainHandDropChance(0); }
        }));
        Minions.own(this, p, z, sec);
        at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        at.getWorld().playSound(at, Sound.ENTITY_ZOMBIE_AMBIENT, 1.2f, 1f);
    }
}
