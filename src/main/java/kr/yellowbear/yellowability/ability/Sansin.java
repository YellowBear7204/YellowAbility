package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 산신령 (A, 1.6.0): 철괴 우클릭 = 20초 동안 금도끼(근접 +3) 또는 은도끼(근접 +1, 때릴 때마다 체력 1 회복) 중 무작위 */
public class Sansin extends Ability {
    static final int SEC = 20;
    private final Map<UUID, Boolean> gold = new HashMap<>();

    public Sansin() {
        super("sansin", "산신령", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "20초 동안 무기에 금도끼·은도끼 중 하나의 힘이 깃듦 (무작위)\n- 금: 근접 피해 +3\n- 은: 근접 피해 +1, 때릴 때마다 체력 1 회복",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        boolean g = ThreadLocalRandom.current().nextBoolean();
        gold.put(p.getUniqueId(), g);
        activate(p, SEC);
        Msg.send(p, g ? "§6금도끼가 나왔어요! §7(근접 피해 +3)" : "§f은도끼가 나왔어요! §7(근접 피해 +1, 때릴 때마다 체력 1 회복)");
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.02);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, g ? 1.4f : 0.9f);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!active(p)) return;
        if (gold.getOrDefault(p.getUniqueId(), true)) e.setDamage(e.getDamage() + 3);
        else { e.setDamage(e.getDamage() + 1); heal(p, 1); }
    }

    @Override
    public void reset(Player p) { deactivate(p); gold.remove(p.getUniqueId()); }
}
