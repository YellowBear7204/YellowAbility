package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * 핵 공격 (GOD, 1.6.0): 철괴 우클릭 = 바라보는 곳(40칸)에 10초 뒤 핵 폭발. 떨어질 자리에 붉은 표시가 모두에게 보임.
 * 반경 10칸 피해 30 (나도 포함), 블록은 안 부서짐. 전체 알림
 */
public class Nuke extends Ability {
    static final int RANGE = 40, WAIT = 10;
    static final double R = 10, HURT = 30;
    static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(230, 20, 20), 2f);

    public Nuke() {
        super("nuke", "핵 공격", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 120, 0,
                "바라보는 곳에 핵을 떨어뜨림 (최대 " + RANGE + "칸, 10초 뒤 폭발)\n- 떨어질 자리에 붉은 표시가 모두에게 보임\n- 반경 10칸 피해 30 (나도 포함, 같은 팀 제외), 블록은 안 부서짐\n- 터지기 전에 내가 죽으면 핵은 터지지 않음\n- 전체 알림: \"핵 공격이 감지되었습니다.\"",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), RANGE, org.bukkit.FluidCollisionMode.NEVER, true);
        if (r == null) return fail(p, RANGE + "칸 안의 땅을 바라봐 주세요");
        Location c = r.getHitPosition().toLocation(p.getWorld());
        if (r.getHitBlockFace() != null) c.add(r.getHitBlockFace().getDirection().multiply(0.1));
        tellAll(p, "§4핵 공격이 감지되었습니다.");
        for (Player q : trialOf(p) ? java.util.List.of(p) : p.getWorld().getPlayers()) q.playSound(q.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 1f, 0.5f);
        repeat(p, 5, WAIT * 4 + 1, i -> {
            for (int k = 0; k < 48; k++) {
                double a = Math.PI * 2 * k / 48;
                c.getWorld().spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * R, c.getY() + 0.2, c.getZ() + Math.sin(a) * R, 1, 0, 0, 0, 0, RED, true);
            }
            for (double y = 0; y < 12; y += 0.8) c.getWorld().spawnParticle(Particle.DUST, c.clone().add(0, y, 0), 1, 0, 0, 0, 0, RED, true);
            if (i % 4 == 0 && i < WAIT * 4) c.getWorld().playSound(c, Sound.BLOCK_NOTE_BLOCK_PLING, 2f, 0.5f + i / 80f);
            if (i < WAIT * 4) return true;
            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 6, 3, 1, 3, 0, null, true);
            c.getWorld().spawnParticle(Particle.FLAME, c, 200, R / 2, 2, R / 2, 0.2, null, true);
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.5f);
            c.getWorld().playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.5f);
            for (LivingEntity t : enemies(p, c, R)) hurtExplosion(p, t, HURT);
            if (p.isValid() && !p.isDead() && p.getWorld() == c.getWorld() && p.getLocation().distance(c) <= R && !Fx.untouchable(p)) blastSelf(p);
            return false;
        });
        return true;
    }

    /** 나도 맞음 (폭발 피해, 처치자 없음) */
    private void blastSelf(Player p) {
        double d = HURT;
        switch (p.getWorld().getDifficulty()) { case EASY -> d = Math.max(d, (d - 1) * 2); case HARD -> d = d / 1.5; default -> { } }
        p.setNoDamageTicks(0);
        p.damage(d, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.PLAYER_EXPLOSION).withCausingEntity(p).withDirectEntity(p).build());
    }
}
