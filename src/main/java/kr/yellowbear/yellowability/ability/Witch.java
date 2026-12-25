package kr.yellowbear.yellowability.ability;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 마녀 (A, 1.5.0): 철괴 우클릭 = 바라보는 쪽으로 물약을 던짐 (맞은 곳 3칸 안). 던질 때 가장 가까운 적과의 거리로 종류가 정해짐:
 * 8칸보다 멀면 구속 II 4초, 3칸 안이면 나약함 I 5초, 그 사이면 피해 5 + 독 I 4초. 패시브: 독에 걸리지 않음, 체력이 절반 이하면 재생 II 4초 (20초에 한 번)
 */
public class Witch extends Ability {
    static final double SPLASH = 3, HURT = 5, FAR = 8, NEAR = 3, SEARCH = 40;
    static final long REGEN_GAP = 20_000;
    private final Map<UUID, Integer> kind = new HashMap<>();
    private final Map<UUID, Long> drank = new HashMap<>();

    public Witch() {
        super("witch", "마녀", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 12, 0,
                "상황에 맞는 물약을 던짐 (맞은 곳 3칸 안)\n- 8칸보다 먼 적: 구속 II 4초\n- 3칸 안의 가까운 적: 나약함 I 5초\n- 그 사이의 적: 피해 5 + 독 I 4초\n- 던질 때 가장 가까운 적과의 거리로 정해짐",
                "독에 걸리지 않음\n- 체력이 절반 이하면 재생 II 4초 (20초에 한 번)");
    }

    @Override
    public void onGain(Player p) { tick(5, this::drink); }

    private void drink(Player p) {
        if (p.getHealth() > maxHealth(p) / 2) return;
        long now = System.currentTimeMillis();
        if (now - drank.getOrDefault(p.getUniqueId(), 0L) < REGEN_GAP) return;
        drank.put(p.getUniqueId(), now);
        effect(p, PotionEffectType.REGENERATION, 4, 2);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1f, 1f);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        double near = Double.MAX_VALUE;
        for (LivingEntity t : enemies(p, SEARCH)) near = Math.min(near, t.getLocation().distance(p.getLocation()));
        if (near == Double.MAX_VALUE) return fail(p, SEARCH + "칸 안에 적이 없어요");
        int k = near > FAR ? 0 : near <= NEAR ? 1 : 2; // 0 구속, 1 나약함, 2 독
        ItemStack it = new ItemStack(Material.SPLASH_POTION);
        PotionMeta m = (PotionMeta) it.getItemMeta();
        m.setBasePotionType(k == 0 ? PotionType.SLOWNESS : k == 1 ? PotionType.WEAKNESS : PotionType.POISON);
        it.setItemMeta(m);
        ThrownPotion tp = p.launchProjectile(ThrownPotion.class, p.getEyeLocation().getDirection().multiply(0.8));
        tp.setItem(it);
        ownShot(p, tp);
        kind.put(tp.getUniqueId(), k);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_THROW, 1f, 1f);
        return true;
    }

    @Override
    public void onLand(Player p, Projectile pr, ProjectileHitEvent e) {
        if (!(pr instanceof ThrownPotion)) return;
        e.setCancelled(true); // 마크 물약 대신 능력이 직접 (나·아군에게는 안 걸림)
        if (e.getHitEntity() != null && !hostile(p, e.getHitEntity())) { pr.setMetadata("ya_skill", new org.bukkit.metadata.FixedMetadataValue(plugin(), id)); return; }
        Integer k = kind.remove(pr.getUniqueId());
        Location at = landedAt(pr, e);
        pr.remove();
        if (k == null) return;
        Color c = k == 0 ? Color.fromRGB(0x8BAFE0) : k == 1 ? Color.fromRGB(0x484D48) : Color.fromRGB(0x87A363);
        at.getWorld().spawnParticle(Particle.ENTITY_EFFECT, at, 60, 1.2, 0.5, 1.2, 1, c);
        at.getWorld().playSound(at, Sound.ENTITY_SPLASH_POTION_BREAK, 1f, 1f);
        for (LivingEntity t : enemies(p, at, SPLASH)) {
            if (!hostile(p, t)) continue;
            switch (k) {
                case 0 -> effect(t, PotionEffectType.SLOWNESS, 4, 2);
                case 1 -> effect(t, PotionEffectType.WEAKNESS, 5, 1);
                default -> { if (hurt(p, t, HURT)) effect(t, PotionEffectType.POISON, 4, 1); }
            }
        }
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON); }

    @Override
    public void reset(Player p) { drank.remove(p.getUniqueId()); }
}
