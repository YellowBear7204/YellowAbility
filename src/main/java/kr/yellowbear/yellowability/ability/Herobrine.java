package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 히로빈 (GOD, 1.5.0 새로 만듦): 철괴 우클릭 = 6초 동안 모습이 완전히 사라짐 (갑옷·손 아이템·이름표도, 첫 근접 공격 추가 피해 6 + 어둠 3초, 때리면 드러남).
 * 금괴 우클릭 = 40칸 안의 적 플레이어마다 등 뒤에 그 적에게만 보이는 환영 (3초 안에 뒤돌아보면 사라짐, 못 찾으면 피해 10 + 어둠 4초).
 * 패시브: 최대 체력 +6, 어둠·실명에 안 걸림, 밤에 힘 I + 신속 I
 */
public class Herobrine extends Ability {
    static final int HIDE = 6, LOOK = 3, RANGE = 40;
    static final double SNEAK = 6, CAUGHT = 10, HP = 6;
    static final String HEALTH = "herobrine_health", TAG = "ya_phantom";
    private final Set<UUID> hidden = new HashSet<>();

    public Herobrine() {
        super("herobrine", "히로빈", Grade.GOD, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 45, HIDE,
                "철괴 우클릭: 모습이 완전히 사라짐 (" + HIDE + "초 동안)\n- 갑옷, 손에 든 아이템, 이름표도 안 보임\n- 첫 근접 공격: 추가 피해 6 + 어둠 3초\n- 공격하면 바로 모습이 드러남\n금괴 우클릭: " + RANGE + "칸 안의 적마다 등 뒤에 환영이 나타남\n- 환영은 그 적에게만 보이고, 나타날 때 소리가 남\n- 적: " + LOOK + "초 안에 뒤돌아 환영을 바라보면 사라짐\n- 못 찾은 적: 피해 10 + 어둠 4초\n- 두 기술은 쿨타임을 따로 씀",
                "최대 체력 +6\n- 어둠과 실명에 걸리지 않음\n- 밤에는 힘 I + 신속 I");
    }

    @Override public String usage() { return "철괴 우클릭 / 금괴 우클릭"; }
    @Override public int goldCooldown() { return 70; }
    @Override public int goldDuration() { return LOOK; }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HEALTH, HP, AttributeModifier.Operation.ADD_NUMBER);
        tick(20, q -> { if (night(q.getWorld().getTime())) { buff(q, PotionEffectType.STRENGTH, 2.5, 1); buff(q, PotionEffectType.SPEED, 2.5, 1); } });
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.DARKNESS, PotionEffectType.BLINDNESS); }

    // ---- 철괴: 사라지기 ----
    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        hidden.add(p.getUniqueId());
        Vis.hideAll(p, "herobrine"); // 1.6.1: 숨김은 Vis 에서 함께 셈 (관전자에게는 보임)
        p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 30, 0.3, 0.7, 0.3, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.AMBIENT_CAVE, 1.5f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> reveal(p), HIDE * 20L);
        return true;
    }

    /** 1.6.5: 활을 쏴도 공격이라 바로 드러남 (예전엔 근접만) */
    @Override
    public void onShoot(Player p, org.bukkit.event.entity.EntityShootBowEvent e) { reveal(p); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!melee(e) || !hidden.contains(p.getUniqueId()) || !(e.getEntity() instanceof LivingEntity t)) return;
        e.setDamage(e.getDamage() + SNEAK);
        Bukkit.getScheduler().runTask(plugin(), () -> { if (t.isValid() && !t.isDead() && hostile(p, t)) effect(t, PotionEffectType.DARKNESS, 3, 1); });
        reveal(p);
    }

    private void reveal(Player p) {
        if (!hidden.remove(p.getUniqueId())) return;
        Vis.showAll(p, "herobrine");
        if (p.isOnline()) p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 15, 0.3, 0.7, 0.3, 0.02);
    }

    // ---- 금괴: 환영 ----
    @Override
    public boolean useGold(Player p) {
        int n = 0;
        for (LivingEntity t : enemies(p, RANGE)) if (t instanceof Player q) { phantom(p, q); n++; }
        if (n == 0) return fail(p, RANGE + "칸 안에 적 플레이어가 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.AMBIENT_CAVE, 1f, 0.5f);
        return true;
    }

    private void phantom(Player p, Player q) {
        Vector back = q.getLocation().getDirection().setY(0);
        if (back.lengthSquared() < 0.01) back = new Vector(0, 0, 1);
        back.normalize().multiply(-2.5);
        Location at = q.getLocation().add(back);
        at.setY(q.getLocation().getY());
        at.setDirection(q.getLocation().toVector().subtract(at.toVector()));
        ArmorStand s = track(p, q.getWorld().spawn(at, ArmorStand.class, a -> {
            a.setVisible(true);
            a.setGravity(false);
            a.setInvulnerable(true);
            a.setArms(true);
            a.setBasePlate(false);
            a.setPersistent(false);
            a.setMarker(false);
            a.addScoreboardTag(TAG);
            EntityEquipment eq = a.getEquipment();
            if (eq != null) {
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta sm = (SkullMeta) head.getItemMeta();
                sm.setOwningPlayer(p);
                head.setItemMeta(sm);
                eq.setHelmet(head);
                eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, 0x00AAAA));
                eq.setLeggings(dyed(Material.LEATHER_LEGGINGS, 0x3333AA));
                eq.setBoots(dyed(Material.LEATHER_BOOTS, 0x444444));
            }
        }));
        for (Player o : Bukkit.getOnlinePlayers()) if (o != q) o.hideEntity(plugin(), s); // 그 적에게만 보임
        q.playSound(at, Sound.AMBIENT_CAVE, 1.5f, 0.7f);
        q.playSound(at, Sound.ENTITY_ENDERMAN_STARE, 0.6f, 0.5f);
        int[] t = {0};
        org.bukkit.scheduler.BukkitTask[] task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin(), () -> {
            if (!s.isValid()) { task[0].cancel(); return; }
            if (!q.isOnline() || q.isDead() || q.getWorld() != s.getWorld()) { s.remove(); task[0].cancel(); return; }
            if (sees(q, s)) { // 찾음
                q.spawnParticle(Particle.LARGE_SMOKE, s.getLocation().add(0, 1, 0), 25, 0.3, 0.7, 0.3, 0.02);
                q.playSound(s.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f);
                s.remove(); task[0].cancel(); return;
            }
            if (++t[0] >= LOOK * 10) { // 못 찾음
                s.remove(); task[0].cancel();
                if (p.isOnline() && hurt(p, q, CAUGHT)) {
                    effect(q, PotionEffectType.DARKNESS, 4, 1);
                    q.playSound(q.getLocation(), Sound.ENTITY_WARDEN_ROAR, 0.6f, 1.6f);
                }
            }
        }, 2L, 2L);
    }

    private static ItemStack dyed(Material m, int rgb) {
        ItemStack it = new ItemStack(m);
        LeatherArmorMeta lm = (LeatherArmorMeta) it.getItemMeta();
        lm.setColor(org.bukkit.Color.fromRGB(rgb));
        it.setItemMeta(lm);
        return it;
    }

    /** q 가 환영 쪽을 바라보는지 (머리 방향과 환영 몸 가운데 사이 각도 약 25도 안) */
    private static boolean sees(Player q, ArmorStand s) {
        Vector look = q.getEyeLocation().getDirection().normalize();
        Vector to = s.getLocation().add(0, 1.2, 0).toVector().subtract(q.getEyeLocation().toVector());
        if (to.lengthSquared() < 0.01) return true;
        return look.dot(to.normalize()) > 0.9;
    }

    @Override
    public void reset(Player p) {
        reveal(p);
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HEALTH);
    }
}
