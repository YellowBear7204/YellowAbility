package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.*;

/** 양치기 소년 (B, 1.6.0): 철괴 우클릭 = "늑대가 나타났다!" (3번째마다 진짜). 1·2번째: 15칸 안 적에게 늑대 소리만. 3번째: 진짜 늑대 4마리 (15초), 가장 가까운 적을 공격 */
public class ShepherdBoy extends Ability {
    private final Map<UUID, Integer> cries = new HashMap<>();

    public ShepherdBoy() {
        super("shepherdboy", "양치기 소년", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "\"늑대가 나타났다!\"를 외침 (3번째마다 진짜)\n- 1·2번째: 15칸 안의 적에게 늑대 소리만 들림\n- 3번째: 진짜 늑대 4마리가 나옴 (15초 동안)\n- 늑대: 가장 가까운 적을 공격",
                null);
        Fx.onClear(cries::clear);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        int n = cries.merge(p.getUniqueId(), 1, Integer::sum);
        tellAll(p, "§e" + p.getName() + ": §f늑대가 나타났다!");
        for (LivingEntity t : enemies(p, 15)) if (t instanceof Player q) q.playSound(p.getLocation(), Sound.ENTITY_WOLF_HOWL, 1.5f, 1f);
        p.playSound(p.getLocation(), Sound.ENTITY_WOLF_HOWL, 0.6f, 1f);
        if (n % 3 != 0) return true;
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i;
            Location at = Fx.free(p.getLocation().add(Math.cos(a) * 1.5, 0, Math.sin(a) * 1.5));
            Wolf w = track(p, at.getWorld().spawn(at, Wolf.class, x -> { x.setAngry(true); x.setCustomName("§7" + p.getName() + "의 늑대"); }));
            Minions.own(this, p, w, 15);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1.5f, 0.8f);
        return true;
    }

    @Override
    public void reset(Player p) { cries.remove(p.getUniqueId()); }
}
