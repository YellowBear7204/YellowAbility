package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 거미 (A): 적의 발밑에 거미줄 */
public class WebSpider extends Ability {
    public WebSpider() {
        super("spider", "거미", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "바라보는 적(최대 20칸)의 발밑에 거미줄을 침 (8초 뒤 사라짐)", "독에 걸리지 않음");
    }

    private final Map<UUID, List<BlockState>> webs = new HashMap<>();

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 20);
        if (t == null) return fail(p, "20칸 안에 바라보는 적이 없어요");
        Block b = t.getLocation().getBlock();
        if (!b.isEmpty() && b.getType() != Material.SHORT_GRASS && b.getType() != Material.SNOW)
            return fail(p, "그곳에는 거미줄을 칠 수 없어요");
        BlockState before = b.getState();
        plugin().restore().record(b); // 경기 후 복원 대상
        b.setType(Material.COBWEB, false);
        webs.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(before);
        b.getWorld().playSound(b.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1f, 1.4f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            List<BlockState> l = webs.get(p.getUniqueId());
            if (l != null && l.remove(before)) undo(before);
        }, 160L);
        return true;
    }

    private static void undo(BlockState s) { if (s.getBlock().getType() == Material.COBWEB) s.update(true, false); }

    @Override
    public void forget(UUID u) {
        super.forget(u);
        List<BlockState> l = webs.remove(u);
        if (l != null) l.forEach(WebSpider::undo);
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }
}
