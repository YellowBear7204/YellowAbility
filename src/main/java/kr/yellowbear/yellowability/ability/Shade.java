package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 은신 (B): 철괴 우클릭으로 5초간 완전히 숨음 */
public class Shade extends Ability {
    private final Set<UUID> hidden = new HashSet<>();

    public Shade() {
        super("stealth", "은신", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 30,
                "5초 동안 다른 플레이어에게 완전히 안 보임\n- 같은 팀에게도 안 보임 (갑옷 포함)\n- 나: 신속 II 5초\n- 숨은 동안 첫 타격: 추가 피해 5\n- 때리면 바로 모습이 드러남",
                null);
    }

    @Override
    public int duration() { return 5; }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        hidden.add(p.getUniqueId());
        for (Player o : Bukkit.getOnlinePlayers()) if (o != p) o.hidePlayer(plugin(), p);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 1));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> reveal(p), 100L);
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (hidden.contains(p.getUniqueId())) {
            e.setDamage(e.getDamage() + 5);
            reveal(p);
        }
    }

    private void reveal(Player p) {
        if (!hidden.remove(p.getUniqueId())) return;
        for (Player o : Bukkit.getOnlinePlayers()) o.showPlayer(plugin(), p);
    }

    @Override
    public void reset(Player p) { reveal(p); }
}
