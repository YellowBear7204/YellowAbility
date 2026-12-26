package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;

/**
 * 오딘 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 방향으로 궁니르 (30칸, 적을 뚫고 블록에서 멈춤, 맞은 적 모두 피해 14 + 발광 10초).
 * 패시브: 20칸 안 적의 남은 체력이 이름표 아래에 보임 (내 화면에만)
 */
public class Odin extends Ability {
    static final int RANGE = 30, SEE = 20;
    static final double HURT = 14;
    static final String OBJ = "ya_odin";

    public Odin() {
        super("odin", "오딘", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 70, 0,
                "바라보는 방향으로 궁니르를 던짐 (최대 " + RANGE + "칸)\n- 맞은 적 모두: 피해 14 + 발광 10초\n- 적을 뚫고 지나가고, 블록에 닿으면 멈춤",
                SEE + "칸 안 적의 남은 체력이 이름표 아래에 보임 (내 화면에만)");
    }

    @Override
    public void onGain(Player p) { tick(10, this::showHealth); }

    private void showHealth(Player p) {
        Scoreboard b = p.getScoreboard();
        if (b == Bukkit.getScoreboardManager().getMainScoreboard()) return; // 개인 스코어보드에만 (다른 사람 화면에 안 보이게)
        Objective o = b.getObjective(OBJ);
        if (o == null) { o = b.registerNewObjective(OBJ, org.bukkit.scoreboard.Criteria.DUMMY, "§c❤"); o.setDisplaySlot(DisplaySlot.BELOW_NAME); }
        Set<String> near = new HashSet<>();
        for (LivingEntity t : enemies(p, SEE)) if (t instanceof Player q) { near.add(q.getName()); o.getScore(q.getName()).setScore((int) Math.ceil(q.getHealth())); }
        for (String e : new HashSet<>(b.getEntries())) if (!near.contains(e) && o.getScore(e).isScoreSet()) b.resetScores(e);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        var block = p.getWorld().rayTraceBlocks(eye, dir, RANGE, org.bukkit.FluidCollisionMode.NEVER, true);
        double len = block == null ? RANGE : block.getHitPosition().distance(eye.toVector());
        p.getWorld().playSound(eye, Sound.ITEM_TRIDENT_THROW, 1.5f, 0.6f);
        Set<LivingEntity> done = new HashSet<>();
        int steps = (int) Math.ceil(len / 3);
        repeat(p, 1, steps + 1, i -> {
            for (double d = i * 3; d < Math.min(len, i * 3 + 3); d += 0.5) {
                Location at = eye.clone().add(dir.clone().multiply(d));
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 2, 0.05, 0.05, 0.05, 0);
                for (Entity e : at.getWorld().getNearbyEntities(at, 1, 1, 1))
                    if (e instanceof LivingEntity t && !done.contains(t) && hostile(p, t) && t.getBoundingBox().expand(0.4).contains(at.toVector())) {
                        done.add(t);
                        if (hurt(p, t, HURT)) effect(t, PotionEffectType.GLOWING, 10, 1);
                    }
            }
            if (i == steps) p.getWorld().playSound(eye.clone().add(dir.clone().multiply(len)), Sound.ITEM_TRIDENT_HIT, 1.5f, 0.8f);
            return true;
        });
        return true;
    }

    @Override
    public void reset(Player p) {
        Objective o = p.getScoreboard().getObjective(OBJ);
        if (o != null) o.unregister();
    }
}
