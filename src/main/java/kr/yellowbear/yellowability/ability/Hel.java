package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.List;

/**
 * 헬 (GOD, 1.6.0): 철괴 우클릭 = 이번 경기에서 죽은 플레이어를 망자로 불러냄 (15초, 최대 6명). 망자: 그 플레이어 모습, 체력 10, 피해 5, 가까운 적을 공격.
 * 죽은 플레이어가 없으면 이름 없는 망자 2명
 */
public class Hel extends Ability {
    static final int SEC = 15, MAX = 6;
    static final double HP = 10, HIT = 5;

    public Hel() {
        super("hel", "헬", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 100, SEC,
                "이번 경기에서 죽은 플레이어를 망자로 불러냄 (15초 동안, 최대 6명)\n- 망자: 그 플레이어의 모습, 체력 10, 피해 5, 가까운 적을 공격\n- 죽은 플레이어가 없으면 이름 없는 망자 2명",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Minions.listen();
        List<Fx.Death> dead = Fx.deadPlayers();
        dead.removeIf(d -> d.who().equals(p.getUniqueId()));
        int n = dead.isEmpty() ? 2 : Math.min(MAX, dead.size());
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 1.6f);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            Location at = Fx.free(p.getLocation().clone().add(Math.cos(a) * 2, 0, Math.sin(a) * 2));
            Player look = dead.isEmpty() ? null : Bukkit.getPlayer(dead.get(i).who());
            String shown = dead.isEmpty() ? "망자" : dead.get(i).name();
            Minions.likeness(this, p, at, look, "§7" + shown, HP, HIT, SEC);
            at.getWorld().spawnParticle(Particle.SOUL, at.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        }
        return true;
    }
}
