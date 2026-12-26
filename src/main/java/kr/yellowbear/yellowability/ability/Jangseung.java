package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** 장승 (S, 1.6.0): 철괴 우클릭 = 바라보는 곳(10칸)에 장승 (12초). 10칸 안에서 기술을 쓴 적: 피해 6 + 구속 I 2초 (패시브는 세지 않음). 적이 4번 때리면 부서짐 */
public class Jangseung extends Ability {
    static final int SEC = 12;
    static final class Pole { final UUID owner; final Block base; final TempBlocks.Set set; int hits; boolean gone; Pole(UUID o, Block b, TempBlocks.Set s) { owner = o; base = b; set = s; } }
    static final List<Pole> POLES = new ArrayList<>();
    private static boolean listening;

    public Jangseung() {
        super("jangseung", "장승", Grade.S, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 40, SEC,
                "바라보는 곳에 장승을 세움 (최대 10칸, 12초 동안)\n- 10칸 안에서 능력을 쓴 적: 피해 6 + 구속 I 2초\n- 저절로 걸리는 패시브는 세지 않음\n- 적이 4번 때리면 부서짐",
                null);
    }

    @Override
    public void onGain(Player p) {
        if (listening) return;
        listening = true;
        Fx.onClear(() -> { for (Pole x : new ArrayList<>(POLES)) down(x); });
        Ability.watchUse((user, a) -> {
            for (Pole x : new ArrayList<>(POLES)) {
                if (x.gone) continue;
                Player owner = Bukkit.getPlayer(x.owner);
                if (owner == null || user == owner || user.getWorld() != x.base.getWorld() || user.getLocation().distanceSquared(x.base.getLocation().add(0.5, 0, 0.5)) > 100) continue;
                if (!hostile(owner, user)) continue;
                if (hurt(owner, user, 6)) {
                    effect(user, PotionEffectType.SLOWNESS, 2, 1);
                    x.base.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, x.base.getLocation().add(0.5, 2.2, 0.5), 4, 0.2, 0.2, 0.2, 0);
                    user.getWorld().playSound(user.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 0.6f);
                }
            }
        });
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onHit(PlayerInteractEvent e) {
                if (e.getAction() != Action.LEFT_CLICK_BLOCK || e.getClickedBlock() == null) return;
                for (Pole x : new ArrayList<>(POLES)) {
                    if (x.gone || !x.set.contains(e.getClickedBlock())) continue;
                    Player owner = Bukkit.getPlayer(x.owner);
                    if (owner != null && !hostile(owner, e.getPlayer())) return;
                    x.hits++;
                    e.getClickedBlock().getWorld().playSound(e.getClickedBlock().getLocation(), Sound.BLOCK_WOOD_HIT, 1.5f, 0.8f);
                    if (x.hits >= 4) down(x);
                    return;
                }
            }
        }, plugin());
    }

    static void down(Pole x) {
        if (x.gone) return;
        x.gone = true;
        POLES.remove(x);
        x.set.restore();
        x.base.getWorld().playSound(x.base.getLocation(), Sound.BLOCK_WOOD_BREAK, 1.5f, 0.8f);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 10, org.bukkit.FluidCollisionMode.NEVER, true);
        Block base;
        if (r != null && r.getHitBlock() != null) base = r.getHitBlockFace() == BlockFace.UP ? r.getHitBlock().getRelative(BlockFace.UP) : r.getHitBlock().getRelative(r.getHitBlockFace());
        else base = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(10)).getBlock();
        while (base.getY() > base.getWorld().getMinHeight() && base.getRelative(BlockFace.DOWN).isPassable()) base = base.getRelative(BlockFace.DOWN);
        Block top = base.getRelative(BlockFace.UP);
        if (!base.getType().isAir() || !top.getType().isAir()) return fail(p, "장승을 세울 빈 자리가 없어요");
        for (var e : base.getWorld().getNearbyEntities(base.getLocation().add(0.5, 1, 0.5), 0.8, 1, 0.8)) if (e instanceof LivingEntity) return fail(p, "그 자리에 누가 서 있어요");
        TempBlocks.Set set = new TempBlocks.Set();
        set.put(base, Material.STRIPPED_SPRUCE_LOG.createBlockData());
        Directional face = (Directional) Material.CARVED_PUMPKIN.createBlockData();
        Location look = base.getLocation().add(0.5, 0, 0.5);
        Location me = p.getLocation();
        double dx = me.getX() - look.getX(), dz = me.getZ() - look.getZ();
        face.setFacing(Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? BlockFace.EAST : BlockFace.WEST) : (dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH));
        set.put(top, face);
        if (set.size() == 0) return fail(p, "장승을 세울 수 없어요");
        Pole x = new Pole(p.getUniqueId(), base, set);
        POLES.add(x);
        base.getWorld().playSound(look, Sound.BLOCK_WOOD_PLACE, 1.5f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> down(x), SEC * 20L);
        return true;
    }

    @Override
    public void reset(Player p) { for (Pole x : new ArrayList<>(POLES)) if (x.owner.equals(p.getUniqueId())) down(x); }
}
