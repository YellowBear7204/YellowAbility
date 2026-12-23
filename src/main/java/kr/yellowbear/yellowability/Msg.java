package kr.yellowbear.yellowability;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** 메시지 출력 도우미 */
public final class Msg {
    public static final String PREFIX = ""; // 1.1.1: 채팅 머리말 [YellowAbility] 없앰
    private Msg() {}

    public static void send(CommandSender to, String msg) { to.sendMessage(PREFIX + msg); }
    public static void all(String msg) { Bukkit.broadcastMessage(PREFIX + msg); }
    public static void bar(Player p, String msg) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(msg));
    }
    public static void titleAll(String title, String sub) {
        for (Player p : Bukkit.getOnlinePlayers()) p.sendTitle(title, sub, 5, 50, 10);
    }
}
