package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 일격필살 (L, 1.6.0): 철괴 우클릭 = 3초 동안 기를 모음 (구속 II, 공격 불가, 모두에게 보임). 맞으면 실패 (쿨타임 절반). 다 모은 뒤 6초 안의 근접 타격 피해 20 */
public class DecisiveBlow extends Ability {
    static final int CHARGE = 3, WINDOW = 6;
    private final Map<UUID, Long> charging = new HashMap<>(), ready = new HashMap<>();

    public DecisiveBlow() {
        super("decisiveblow", "일격필살", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, 0,
                "3초 동안 기를 모아 다음 근접 타격을 피해 20으로 만듦\n- 모으는 동안 나: 구속 II, 공격 불가\n- 모으다가 피해를 받으면 실패 (쿨타임 절반)\n- 다 모은 뒤 6초 안에 때려야 함\n- 기를 모으는 모습은 모두에게 보임",
                null);
    }

    @Override
    public String usage() { return "철괴 우클릭 후 근접 타격"; }

    boolean charging(Player p) { return charging.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    @Override
    public boolean cannotAttack(Player p) { return charging(p); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        long t0 = System.currentTimeMillis();
        charging.put(p.getUniqueId(), t0 + CHARGE * 1000L);
        ready.remove(p.getUniqueId());
        Fx.effectFrom("decisiveblow", p, PotionEffectType.SLOWNESS, CHARGE, 2); // 1.6.6
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.4f);
        repeat(p, 2, CHARGE * 10 + 1, i -> {
            Long c = charging.get(p.getUniqueId());
            if (c == null || c != t0 + CHARGE * 1000L) return false;
            if (i < CHARGE * 10) { p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 1, 0), 8, 0.4, 0.6, 0.4, 0.05); return true; }
            charging.remove(p.getUniqueId());
            ready.put(p.getUniqueId(), System.currentTimeMillis() + WINDOW * 1000L);
            p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1f, 1.6f);
            Msg.bar(p, "§c기를 다 모았어요! " + WINDOW + "초 안에 근접 타격");
            return false;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!charging(p) || e.getFinalDamage() <= 0) return;
        charging.remove(p.getUniqueId());
        Fx.clearEffect("decisiveblow", p, PotionEffectType.SLOWNESS); // 1.6.6: 다른 사람이 건 구속은 그대로
        plugin().abilities().cutCooldown(p, 0.5);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 1.2f);
        Msg.bar(p, "§7기를 모으다 맞아서 실패했어요 (쿨타임 절반)");
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        Long r = ready.remove(p.getUniqueId());
        if (r == null || r < System.currentTimeMillis()) return;
        e.setDamage(20);
        e.getEntity().getWorld().spawnParticle(Particle.SWEEP_ATTACK, e.getEntity().getLocation().add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0);
        e.getEntity().getWorld().playSound(e.getEntity().getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 2f, 0.6f);
    }

    @Override
    public void reset(Player p) { charging.remove(p.getUniqueId()); ready.remove(p.getUniqueId()); }
}
