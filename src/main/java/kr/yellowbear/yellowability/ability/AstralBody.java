package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

/**
 * 유체 이탈 (B, 1.6.0): 철괴 우클릭 = 몸을 두고 영혼만 10초 동안 날아다님 (몸에서 40칸, 벽 통과, 안 보임, 공격·능력 불가).
 * 몸이 맞으면 바로 돌아오고 피해를 받음. 웅크리면(Shift) 바로 돌아옴 (관전 모드에서는 우클릭이 서버에 오지 않아서).
 * 관전 모드를 잠깐 빌려 씀 (유령과 같은 방식: 탈락으로 세지 않고, 나가기·재접속·재시작에도 몸 자리·원래 모드로 돌아옴). 경기장 밖으로는 못 나감
 */
public class AstralBody extends Ability {
    static final int SEC = 10;
    static final Map<UUID, ArmorStand> BODY = new HashMap<>();
    static final Map<UUID, UUID> OWNER = new HashMap<>(); // 몸 → 주인
    private static boolean listening;

    public AstralBody() {
        super("astralbody", "유체 이탈", Grade.C, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "몸을 두고 영혼만 날아다니며 둘러봄 (10초 동안)\n- 몸에서 40칸까지, 벽을 통과함\n- 영혼은 안 보이고 공격·능력 사용 불가\n- 몸이 맞으면 바로 돌아오고 피해를 받음\n- 웅크리면 바로 돌아옴",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(() -> { for (UUID u : new HashSet<>(BODY.keySet())) { Player q = Bukkit.getPlayer(u); if (q != null) back(q); else drop(u); } });
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = EventPriority.HIGH)
            public void onHit(EntityDamageEvent e) {
                UUID o = OWNER.get(e.getEntity().getUniqueId());
                if (o == null) return;
                e.setCancelled(true);
                Player q = Bukkit.getPlayer(o);
                if (q == null || !(e instanceof EntityDamageByEntityEvent d)) return;
                Entity src = d.getDamager();
                if (src instanceof Projectile pr && pr.getShooter() instanceof Entity s) src = s;
                if (src == q) return;
                if (src instanceof Player bp && plugin().game().sameTeam(bp.getUniqueId(), q.getUniqueId())) return; // 1.6.3: 같은 팀이 몸을 건드려도 돌아오지 않음 (영혼은 관전 모드라 harmable 로는 안 됨)
                double dmg = d.getDamage();
                Entity by = src;
                back(q);
                Bukkit.getScheduler().runTask(plugin(), () -> { if (q.isOnline() && !q.isDead()) { q.setNoDamageTicks(0);
                    // 1.6.1: 넘겨받는 피해는 기술 피해로 (흡혈·반사·타격 발동이 한 번 더 일어나지 않게)
                    if (by instanceof Player bp) Ability.skillHurt(bp, q, dmg, false);
                    else if (by instanceof LivingEntity l) q.damage(dmg, l); else q.damage(dmg); } });
            }
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent e) { if (e.isSneaking() && BODY.containsKey(e.getPlayer().getUniqueId())) back(e.getPlayer()); }
        }, plugin());
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (BODY.containsKey(p.getUniqueId()) || Ghost.phasing(p)) return false;
        Location home = p.getLocation().clone();
        ArmorStand body = home.getWorld().spawn(home, ArmorStand.class, a -> {
            a.setArms(true);
            a.setBasePlate(false);
            a.setPersistent(false);
            a.setGravity(true);
            a.addScoreboardTag(SHELL);
            a.setCustomName("§7" + p.getName());
            a.setCustomNameVisible(true);
            EntityEquipment eq = a.getEquipment();
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta m) { m.setOwningPlayer(p); head.setItemMeta(m); }
            eq.setHelmet(head);
            ItemStack[] arm = p.getInventory().getArmorContents();
            if (arm[2] != null) eq.setChestplate(arm[2].clone());
            if (arm[1] != null) eq.setLeggings(arm[1].clone());
            if (arm[0] != null) eq.setBoots(arm[0].clone());
            eq.setItemInMainHand(p.getInventory().getItemInMainHand().clone());
        });
        BODY.put(p.getUniqueId(), body);
        OWNER.put(body.getUniqueId(), p.getUniqueId());
        p.getWorld().spawnParticle(Particle.SOUL, home.clone().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
        p.getWorld().playSound(home, Sound.PARTICLE_SOUL_ESCAPE, 2f, 0.8f);
        Ghost.phase(p, home);
        Msg.bar(p, "§b영혼이 빠져나왔어요. 웅크리면 몸으로 돌아가요");
        Location[] safe = {home.clone()};
        repeat(p, 2, SEC * 10 + 1, i -> {
            if (BODY.get(p.getUniqueId()) != body) return false;
            if (i >= SEC * 10 || !body.isValid()) { back(p); return false; }
            Location now = p.getLocation();
            boolean far = now.getWorld() != home.getWorld() || now.distanceSquared(home) > 1600;
            if (far || !now.getWorld().getWorldBorder().isInside(now)) { Location s = safe[0].clone(); s.setYaw(now.getYaw()); s.setPitch(now.getPitch()); p.teleport(s); }
            else safe[0] = now.clone();
            return true;
        });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> { if (BODY.get(p.getUniqueId()) == body) back(p); }, SEC * 20L + 4);
        return true;
    }

    static void drop(UUID u) { ArmorStand b = BODY.remove(u); if (b != null) { OWNER.remove(b.getUniqueId()); b.remove(); } }

    /** 몸으로 돌아옴 (몸 자리·원래 모드) */
    static void back(Player p) {
        ArmorStand b = BODY.get(p.getUniqueId());
        if (b != null && b.isValid() && Ghost.HOME.containsKey(p.getUniqueId())) Ghost.HOME.put(p.getUniqueId(), b.getLocation().clone().setDirection(p.getLocation().getDirection()));
        drop(p.getUniqueId());
        Ghost.solid(p);
        p.getWorld().spawnParticle(Particle.SOUL, p.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
    }

    @Override
    public void reset(Player p) { back(p); }
}
