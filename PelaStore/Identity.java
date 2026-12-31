package uy.pelacraft;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.*;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.event.ClickEvent;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class Identity implements Listener {
    private final PelaStore plugin;
    private final Map<UUID,Style> visible=new ConcurrentHashMap<>();
    private final NamespacedKey hide;
    Identity(PelaStore plugin){
        this.plugin=plugin;
        hide=new NamespacedKey(plugin,"hide_particles");
    }
    boolean hidden(Player p){return p.getPersistentDataContainer().has(hide,PersistentDataType.BYTE);}
    void toggle(Player p,boolean off){
        var data=p.getPersistentDataContainer();
        if(off) data.set(hide,PersistentDataType.BYTE,(byte)1);
        else data.remove(hide);
        p.sendMessage(text(off?"Solo vas a ver tus partículas.":"Vas a ver las partículas de jugadores cercanos.",AQUA));
    }
    private String read(Player p,String key,String fallback){
        return p.getPersistentDataContainer().getOrDefault(new NamespacedKey(plugin,key),PersistentDataType.STRING,fallback);
    }
    private void write(Player p,String key,String value){
        p.getPersistentDataContainer().set(new NamespacedKey(plugin,key),PersistentDataType.STRING,value);
    }
    private Style readStyle(Player p,String sku){
        String color=read(p,"color_"+sku,sku.equals("chat")?"#5599FF":"#55FFFF");
        String tag=read(p,"etiqueta","✦");
        return new Style(sku,Style.validColor(color)?color:"#55FFFF",Style.validTag(tag)?tag:"✦");
    }
    void update(Player p,String sku){
        if(Set.of("tag","nombre","chat","prefijo").contains(sku)) visible.put(p.getUniqueId(),readStyle(p,sku));
        else remove(p.getUniqueId());
    }
    void remove(UUID id){visible.remove(id);}
    void clear(){visible.clear();}
    String placeholder(UUID id,String key){
        Style style=visible.get(id);
        return style!=null && plugin.status().equals("Conectado")?style.placeholder(key):"";
    }
    static String command(String sku){
        return switch(sku){case "nombre" -> "colornick";case "chat" -> "colorchat";case "tag" -> "mitag";default -> "";};
    }
    // Devuelve true únicamente si hay una nueva selección válida para equipar.
    boolean configure(Player p,String sku,String[] args){
        var current=readStyle(p,sku);
        boolean tag=sku.equals("tag");
        String cmd="/"+command(sku);
        if(args.length==0){
            String sample=tag?current.tag():sku.equals("chat")?"¡Hola, Pelacraft!":p.getName();
            p.sendMessage(text("✦  "+(tag?"Tu etiqueta":sku.equals("chat")?"Color de chat":"Color de nick")+"  ✦",GOLD));
            p.sendMessage(text("Vista previa  ",GRAY).append(text(sample,TextColor.fromHexString(current.color()))));
            if(tag) p.sendMessage(text("[Escribir etiqueta]  1 a 8 caracteres, por ejemplo ★Luna",YELLOW)
                .clickEvent(ClickEvent.suggestCommand("/mitag ")));
            String prefix=cmd+" "+(tag?current.tag()+" ":"");
            Component row=Component.empty();
            int i=0;
            for(String hex:Style.PALETTE){
                row=row.append(text(" [■] ",TextColor.fromHexString(hex))
                    .hoverEvent(text("Elegir "+hex)).clickEvent(ClickEvent.runCommand(prefix+hex)));
                if(++i%5==0){p.sendMessage(row);row=Component.empty();}
            }
            p.sendMessage(text("Otro color · "+prefix+"#AA77FF",GRAY).clickEvent(ClickEvent.suggestCommand(prefix+"#")));
            return false;
        }
        String value=tag?args[0]:current.tag();
        String color=tag?(args.length==2?args[1]:current.color()):args[0];
        if(args.length>(tag?2:1) || !Style.validColor(color) || !Style.validTag(value)){
            p.sendMessage(text(tag?"Usá /mitag ★Luna #AA77FF. De 1 a 8 caracteres, sin rangos, espacios ni formatos.":
                "Usá "+cmd+" #5599FF o elegí un color en el menú.",RED));
            return false;
        }
        if(tag) write(p,"etiqueta",value);
        write(p,"color_"+sku,color);
        return true;
    }

    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void chat(AsyncChatEvent event){
        Style style=visible.get(event.getPlayer().getUniqueId());
        if(style==null || !plugin.status().equals("Conectado") || style.sku().equals("tag")) return;
        var previous=event.renderer();
        var tint=TextColor.fromHexString(style.color());
        event.renderer((source,name,message,viewer)->{
            Component display=switch(style.sku()){
                case "nombre" -> name.color(tint);
                case "prefijo" -> text("[Explorador] ",GOLD).append(name);
                default -> name;
            };
            return previous.render(source,display,style.sku().equals("chat")?message.color(tint):message,viewer);
        });
    }
}
