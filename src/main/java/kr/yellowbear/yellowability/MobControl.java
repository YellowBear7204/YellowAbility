package kr.yellowbear.yellowability;

import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

import java.util.Collection;

/** 몹: 시작할 때 경기장 안의 몹을 없애고, 저절로 나오는 몹을 경기 밖에서도 막음 (/ya mob on|off) */
public class MobControl implements Listener {
    private final YellowAbility plugin;
    public MobControl(YellowAbility plugin) { this.plugin = plugin; }

    /**
     * 능력(플러그인)이 소환하는 것(CUSTOM)과 관리자가 /summon 한 것만 허용.
     * 소환 능력을 새로 만들 때는 world.spawn(...) 을 쓰면 CUSTOM 이라 그대로 통과함
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!on() || e.getEntity() instanceof ArmorStand) return;
        switch (e.getSpawnReason()) {
            case CUSTOM, COMMAND, SHOULDER_ENTITY -> {} // 어깨의 앵무새는 막으면 사라지므로 허용
            default -> e.setCancelled(true);
        }
    }

    /** 막는 중인지. 예전 config.yml 에는 게임중몹스폰막기 로 적혀 있음 */
    public boolean on() { return plugin.getConfig().getBoolean("몹스폰막기", plugin.getConfig().getBoolean("게임중몹스폰막기", true)); }

    /** 멀어서 안 불러왔던 곳의 몹도 불러올 때 없앰 */
    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        if (plugin.game().mobsCleared() && e.getWorld() == plugin.game().world()) clear(e.getEntities());
    }

    /** 경기장 안의 몹을 없앰. 길들인 동물·이름표 붙은 몹은 남김. 없앤 수를 돌려줌 */
    public int clear(Collection<Entity> list) {
        if (!plugin.getConfig().getBoolean("게임시작때몹제거", true)) return 0;
        int n = 0;
        for (Entity x : list) {
            if (!(x instanceof Mob) || x.getCustomName() != null || (x instanceof Tameable t && t.isTamed())) continue;
            Location l = x.getLocation();
            if (!plugin.arena().inArena(l)) continue;
            x.remove();
            n++;
        }
        return n;
    }
}
