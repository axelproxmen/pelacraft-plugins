package uy.pelacraft.redes;

import java.net.URI;
import java.util.*;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class PelaRedes extends JavaPlugin {
    private Component invitation;
    private List<Component> links;
    private long interval;
    private long next;

    private static Component link(String title,String url){
        return text(title+"  ",GOLD).append(text(url,AQUA))
            .clickEvent(ClickEvent.openUrl(url)).hoverEvent(text("Abrir "+title));
    }
    @Override public void onEnable(){
        saveDefaultConfig();
        var config=getConfig();
        String url=config.getString("discord","");
        int minutes=config.getInt("minutos",30);
        if(!url.matches("https://discord[.]gg/[A-Za-z0-9_-]{2,100}") || minutes<1 || minutes>1440)
            throw new IllegalArgumentException("Revisá discord y minutos en config.yml");
        invitation=text("✦ Pelacraft ",GOLD).append(text("· ¡Sumate al Discord!",WHITE))
            .append(Component.newline()).append(link("Unirme",url));
        links=new ArrayList<>();
        var extra=config.getConfigurationSection("redes");
        if(extra!=null) for(String name:extra.getKeys(false)){
            try{
                String value=extra.getString(name,"");
                URI uri=URI.create(value);
                if(!"https".equals(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null)
                    throw new IllegalArgumentException();
                links.add(link(name,value));
            }catch(IllegalArgumentException e){ getLogger().warning("Se omitió una red sin enlace HTTPS válido."); }
        }
        interval=java.time.Duration.ofMinutes(minutes).toNanos();
        next=System.nanoTime()+interval;
        getServer().getScheduler().runTaskTimer(this,()->{
            long now=System.nanoTime();
            if(now-next<0) return;
            next=now+interval;
            for(var player:getServer().getOnlinePlayers()) player.sendMessage(invitation);
        },20L,20L);
        getLogger().info("Discord activo cada "+minutes+" minutos. Comandos /discord y /redes.");
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        sender.sendMessage(invitation);
        if(command.getName().equals("redes")) for(var item:links) sender.sendMessage(item);
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
        return List.of();
    }
}
