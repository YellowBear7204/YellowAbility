package kr.yellowbear.yellowability.npc;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 1.4.0 시험용 NPC 의 "서버 내부 코드" 부분만 모은 곳. 다른 곳은 Bukkit API 만 씀.
 * <p>
 * NPC 의 몸은 보이지 않게 바꾼 진짜 엔티티(주민)이고, 플레이어에게 보내는 패킷만 고쳐서 그 엔티티를 플레이어(스킨)로 보이게 함:
 * 엔티티 생성 패킷 → 플레이어 정보(스킨, Tab 목록에는 안 나옴) + 플레이어 생성, 엔티티 데이터 → 플레이어에 맞는 것만 + 겉옷 층 전부 켜기,
 * 엔티티 제거 → 플레이어 정보도 지움. 피해·넉백·효과·갑옷은 진짜 엔티티가 받으므로 원래대로 됨.
 * <p>
 * Paper 1.21.1(모장 이름)과 Spigot 1.21.1(스피곳 이름) 의 클래스 이름이 달라서 둘 다 찾고, 필드·메서드는 이름 대신 타입으로 찾음.
 * 준비에 실패하면(다른 마크 버전 등) {@link #ready()} 가 false 이고 NPC 기능만 꺼짐.
 */
public final class NpcPackets {
    private static final String HANDLER = "yellowability_npc";
    /** 엔티티 번호 → NPC 모습 */
    private final Map<Integer, Look> looks = new ConcurrentHashMap<>();
    public record Look(UUID profileId, GameProfile profile) {}

    private boolean ready;
    private volatile boolean warned;
    private String why = "";

    private Class<?> addEntity, setData, bundle, removeEntities, infoUpdate, infoRemove, packet, infoEntry, dataValue;
    private Field addId, addUuid, addType, removeIds, bundlePackets, infoEntries, dataId, setDataId, setDataItems;
    private Constructor<?> setDataNew, bundleNew, infoUpdateNew, infoRemoveNew, entryNew, dataValueNew;
    private Object playerType, skinSerializer, addPlayerAction, survival;
    private int skinIndex = 17;

    public NpcPackets() {
        try { init(); ready = true; }
        catch (Throwable t) { ready = false; why = t.getClass().getSimpleName() + ": " + t.getMessage(); }
    }

    public boolean ready() { return ready; }
    public String why() { return why; }

    // ---------- 준비 ----------

    private static Class<?> cls(String... names) throws ClassNotFoundException {
        for (String n : names) try { return Class.forName(n); } catch (ClassNotFoundException ignored) {}
        throw new ClassNotFoundException(String.join(" / ", names));
    }

    private static Field field(Class<?> c, Class<?> type) throws NoSuchFieldException {
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass())
            for (Field f : k.getDeclaredFields())
                if (!Modifier.isStatic(f.getModifiers()) && type.isAssignableFrom(f.getType())) { f.setAccessible(true); return f; }
        throw new NoSuchFieldException(c.getSimpleName() + " 의 " + type.getSimpleName());
    }

    /** i 번째 (static 이 아닌) 필드. 스피곳은 레코드 접근 메서드 이름이 바뀌어 있어 필드로 읽음 */
    private static Field nth(Class<?> c, int i) throws NoSuchFieldException {
        int k = 0;
        for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && k++ == i) { f.setAccessible(true); return f; }
        throw new NoSuchFieldException(c.getSimpleName() + " #" + i);
    }

    private static Constructor<?> ctor(Class<?> c, Class<?>... params) throws NoSuchMethodException {
        Constructor<?> k = c.getDeclaredConstructor(params);
        k.setAccessible(true);
        return k;
    }

    private void init() throws Exception {
        String v = Bukkit.getBukkitVersion();
        if (!v.startsWith("1.21.1-")) throw new IllegalStateException("마크 " + v + " (1.21.1 에서만 됨)");
        String g = "net.minecraft.network.protocol.game.";
        packet = cls("net.minecraft.network.protocol.Packet");
        addEntity = cls(g + "ClientboundAddEntityPacket", g + "PacketPlayOutSpawnEntity");
        setData = cls(g + "ClientboundSetEntityDataPacket", g + "PacketPlayOutEntityMetadata");
        bundle = cls(g + "ClientboundBundlePacket");
        removeEntities = cls(g + "ClientboundRemoveEntitiesPacket", g + "PacketPlayOutEntityDestroy");
        infoUpdate = cls(g + "ClientboundPlayerInfoUpdatePacket");
        infoRemove = cls(g + "ClientboundPlayerInfoRemovePacket");
        Class<?> entityType = cls("net.minecraft.world.entity.EntityType", "net.minecraft.world.entity.EntityTypes");
        Class<?> human = cls("net.minecraft.world.entity.player.Player", "net.minecraft.world.entity.player.EntityHuman");
        Class<?> accessor = cls("net.minecraft.network.syncher.EntityDataAccessor", "net.minecraft.network.syncher.DataWatcherObject");

        // 생성 패킷: 처음 int = 엔티티 번호, UUID, 엔티티 종류
        for (Field f : addEntity.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (addId == null && f.getType() == int.class) addId = f;
            if (f.getType() == UUID.class) addUuid = f;
            if (f.getType() == entityType) addType = f;
        }
        if (addId == null || addUuid == null || addType == null) throw new NoSuchFieldException("생성 패킷");
        for (Field f : List.of(addId, addUuid, addType)) f.setAccessible(true);

        // 플레이어 엔티티 종류 (toString 이 entity.minecraft.player)
        for (Field f : entityType.getDeclaredFields())
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == entityType) {
                f.setAccessible(true);
                Object t = f.get(null);
                if (t != null && t.toString().equals("entity.minecraft.player")) { playerType = t; break; }
            }
        if (playerType == null) throw new NoSuchFieldException("플레이어 엔티티 종류");

        // 엔티티 데이터 (레코드: int 번호, List<DataValue>)
        RecordComponent[] rc = setData.getRecordComponents();
        setDataNew = ctor(setData, int.class, List.class);
        dataValue = (Class<?>) ((ParameterizedType) ((ParameterizedType) rc[1].getGenericType()).getActualTypeArguments()[0]).getRawType();
        RecordComponent[] dv = dataValue.getRecordComponents();
        dataValueNew = ctor(dataValue, int.class, dv[1].getType(), Object.class);
        dataId = nth(dataValue, 0); setDataId = nth(setData, 0); setDataItems = nth(setData, 1);
        // 겉옷 층 (플레이어의 17번 byte)
        for (Field f : human.getDeclaredFields())
            if (Modifier.isStatic(f.getModifiers()) && f.getType() == accessor) {
                f.setAccessible(true);
                Object a = f.get(null);
                int id = nth(accessor, 0).getInt(a);
                if (id == skinIndex) { skinSerializer = nth(accessor, 1).get(a); break; }
            }
        if (skinSerializer == null) throw new NoSuchFieldException("겉옷 층 데이터");

        // 묶음 패킷
        bundlePackets = field(bundle, Iterable.class);
        bundleNew = ctor(bundle, Iterable.class);
        // 제거 패킷 (IntList)
        removeIds = field(removeEntities, Collection.class);

        // 플레이어 정보
        infoUpdateNew = ctor(infoUpdate, EnumSet.class, Collection.class);
        infoEntries = field(infoUpdate, List.class);
        for (Class<?> c : infoUpdate.getDeclaredClasses()) {
            if (c.isEnum() && addPlayerAction == null) addPlayerAction = c.getEnumConstants()[0]; // ADD_PLAYER
            if (c.isRecord()) for (RecordComponent r : c.getRecordComponents()) if (r.getType() == GameProfile.class) infoEntry = c;
        }
        if (addPlayerAction == null || infoEntry == null) throw new NoSuchFieldException("플레이어 정보");
        Class<?>[] ep = new Class<?>[infoEntry.getRecordComponents().length];
        for (int i = 0; i < ep.length; i++) ep[i] = infoEntry.getRecordComponents()[i].getType();
        entryNew = ctor(infoEntry, ep);
        for (Class<?> p : ep) if (p.isEnum()) survival = p.getEnumConstants()[0];
        infoRemoveNew = ctor(infoRemove, List.class);
    }

    // ---------- NPC 등록 ----------

    public void add(int entityId, Look look) { looks.put(entityId, look); }
    public Look remove(int entityId) { return looks.remove(entityId); }
    public boolean has(int entityId) { return looks.containsKey(entityId); }

    /** 스킨 있는 프로필. value 가 null 이면 스킨 없음 (UUID 로 스티브가 되게 고른 프로필) */
    public static GameProfile profile(UUID id, String name, String value, String signature) {
        GameProfile g = new GameProfile(id, name);
        if (value != null) g.getProperties().put("textures", new Property("textures", value, signature));
        return g;
    }

    /** 스킨이 없을 때 마크가 기본 스킨으로 스티브(넓은 팔)를 고르는 UUID (1.21: 18개 중 15번째) */
    public static UUID steveId() {
        while (true) {
            UUID u = UUID.randomUUID();
            if (Math.floorMod(u.hashCode(), 18) == 15) return u;
        }
    }

    // ---------- 패킷 주입 ----------

    private Channel channel(Player p) throws Exception {
        Object handle = p.getClass().getMethod("getHandle").invoke(p);
        for (Class<?> k = handle.getClass(); k != null && k != Object.class; k = k.getSuperclass())
            for (Field f : k.getDeclaredFields()) {
                String n = f.getType().getSimpleName();
                if (Modifier.isStatic(f.getModifiers()) || !(n.equals("ServerGamePacketListenerImpl") || n.equals("PlayerConnection"))) continue;
                f.setAccessible(true);
                Object listener = f.get(handle);
                for (Class<?> l = listener.getClass(); l != null && l != Object.class; l = l.getSuperclass())
                    for (Field c : l.getDeclaredFields()) {
                        if (Modifier.isStatic(c.getModifiers())) continue;
                        try { Field ch = field(c.getType(), Channel.class); c.setAccessible(true); Object conn = c.get(listener); if (conn != null) return (Channel) ch.get(conn); }
                        catch (NoSuchFieldException ignored) {}
                    }
            }
        throw new NoSuchFieldException("접속 채널");
    }

    public void inject(Player p) {
        if (!ready) return;
        try {
            Channel ch = channel(p);
            ch.eventLoop().execute(() -> {
                if (ch.pipeline().get(HANDLER) != null) return;
                if (ch.pipeline().get("packet_handler") != null) ch.pipeline().addBefore("packet_handler", HANDLER, new Rewriter());
                else ch.pipeline().addLast(HANDLER, new Rewriter());
            });
        } catch (Throwable t) { Bukkit.getLogger().warning("[YellowAbility] NPC: " + p.getName() + " 에게 NPC 모습을 보낼 수 없어요 (" + t.getMessage() + ")"); }
    }

    public void uninject(Player p) {
        if (!ready) return;
        try { Channel ch = channel(p); ch.eventLoop().execute(() -> { if (ch.pipeline().get(HANDLER) != null) ch.pipeline().remove(HANDLER); }); } catch (Throwable ignored) {}
    }

    /** 이 플레이어 화면에서 NPC 플레이어 정보 지우기 (플러그인 끌 때) */
    public void forget(Player p, Collection<Look> list) {
        if (!ready || list.isEmpty()) return;
        try {
            List<UUID> ids = new ArrayList<>();
            for (Look l : list) ids.add(l.profileId());
            channel(p).writeAndFlush(infoRemoveNew.newInstance(ids));
        } catch (Throwable ignored) {}
    }

    private final class Rewriter extends ChannelDuplexHandler {
        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
            if (looks.isEmpty()) { super.write(ctx, msg, promise); return; }
            try {
                List<Object> before = new ArrayList<>(), after = new ArrayList<>();
                Object out = rewrite(msg, before, after);
                for (Object b : before) ctx.write(b, ctx.newPromise());
                super.write(ctx, out, promise);
                for (Object a : after) ctx.write(a, ctx.newPromise());
            } catch (Throwable t) {
                if (!warned) { warned = true; Bukkit.getLogger().warning("[YellowAbility] NPC 패킷을 고치지 못했어요: " + t); }
                super.write(ctx, msg, promise);
            }
        }
    }

    /** 패킷 하나 고치기. before/after 에 앞뒤로 보낼 패킷 */
    private Object rewrite(Object msg, List<Object> before, List<Object> after) throws Exception {
        Class<?> c = msg.getClass();
        if (c == bundle) {
            List<Object> list = new ArrayList<>();
            boolean changed = false;
            for (Object sub : (Iterable<?>) bundlePackets.get(msg)) {
                List<Object> b = new ArrayList<>(), a = new ArrayList<>();
                Object n = rewrite(sub, b, a);
                if (n != sub || !b.isEmpty() || !a.isEmpty()) changed = true;
                before.addAll(b); // 플레이어 정보는 묶음보다 먼저
                list.add(n);
                list.addAll(a);
            }
            return changed ? bundleNew.newInstance(list) : msg;
        }
        if (c == addEntity) {
            Look l = looks.get(addId.getInt(msg));
            if (l == null) return msg;
            before.add(info(l));
            addUuid.set(msg, l.profileId());
            addType.set(msg, playerType);
            List<Object> skin = new ArrayList<>();
            skin.add(dataValueNew.newInstance(skinIndex, skinSerializer, (byte) 0x7F));
            after.add(setDataNew.newInstance(addId.getInt(msg), skin));
            return msg;
        }
        if (c == setData) {
            int id = setDataId.getInt(msg);
            if (!looks.containsKey(id)) return msg;
            List<Object> keep = new ArrayList<>();
            for (Object d : (List<?>) setDataItems.get(msg)) if (dataId.getInt(d) <= 14) keep.add(d); // 0~14: 모든 생명체 공통. 15부터는 주민 전용이라 플레이어에는 안 맞음
            keep.add(dataValueNew.newInstance(skinIndex, skinSerializer, (byte) 0x7F));
            return setDataNew.newInstance(id, keep);
        }
        if (c == removeEntities) {
            List<UUID> gone = new ArrayList<>();
            for (Object o : (Collection<?>) removeIds.get(msg)) { Look l = looks.get((Integer) o); if (l != null) gone.add(l.profileId()); }
            if (!gone.isEmpty()) after.add(infoRemoveNew.newInstance(gone));
            return msg;
        }
        return msg;
    }

    private Object info(Look l) throws Exception {
        Object p = infoUpdateNew.newInstance(enumSet(addPlayerAction), List.of());
        RecordComponent[] rc = infoEntry.getRecordComponents();
        Object[] args = new Object[rc.length];
        for (int i = 0; i < rc.length; i++) {
            Class<?> t = rc[i].getType();
            if (t == UUID.class) args[i] = l.profileId();
            else if (t == GameProfile.class) args[i] = l.profile();
            else if (t == boolean.class) args[i] = false; // Tab 목록에 안 나옴
            else if (t == int.class) args[i] = 0;
            else if (t.isEnum()) args[i] = survival;
            else args[i] = null;
        }
        List<Object> entries = new ArrayList<>();
        entries.add(entryNew.newInstance(args));
        infoEntries.set(p, entries);
        return p;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static EnumSet enumSet(Object e) { return EnumSet.of((Enum) e); }
}
