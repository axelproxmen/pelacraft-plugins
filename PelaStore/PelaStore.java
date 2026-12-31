package uy.pelacraft;

import fr.xephi.authme.api.v3.AuthMeApi;
import org.geysermc.floodgate.api.FloodgateApi;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static net.kyori.adventure.text.Component.text;

public final class PelaStore extends JavaPlugin {
    private Bridge bridge;
    private final StoreCommands controls=new StoreCommands(this);
    Bridge lab(){return bridge;}
    String status(){return controls.status();}
    private final AtomicBoolean busy=new AtomicBoolean();
    private final Map<UUID,Long> next=new HashMap<>();
    private int cursor;
    final Wardrobe wardrobe=new Wardrobe(this);

    @Override public void onEnable() {
        saveDefaultConfig();
        String endpoint=System.getenv("PELA_LAB_URL");
        if(endpoint!=null){
            try {
                bridge=new Bridge(endpoint,System.getenv("PELA_LAB_TOKEN"),getDataFolder().toPath());
                controls.result("Pendiente de prueba");
            } catch(RuntimeException e) {
                getLogger().warning("Puente inválido. Solo catálogo.");
            }
        }
        if(!controls.load()){
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if(bridge!=null) wardrobe.start();
        getLogger().info("Solo simulación. Sin entregas reales.");
    }

    boolean authenticated(Player p) {
        return p!=null && p.isOnline() && AuthMeApi.getInstance().isAuthenticated(p);
    }

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if(command.getName().equals("pelastore")){controls.admin(sender,args);return true;}
        if (!(sender instanceof Player player) || !authenticated(player)) {
            sender.sendMessage(text("Primero iniciá sesión en el servidor de prueba."));
            return true;
        }
        if(command.getName().equals("tienda")){controls.shop(player);return true;}
        if(bridge==null){
            sender.sendMessage(text("La vinculación solo está activa en el laboratorio. Usá /tienda para ver la demo."));
            return true;
        }
        if(Set.of("colornick","colorchat","mitag").contains(command.getName())){
            wardrobe.customize(player,command.getName(),args);
            return true;
        }
        if(command.getName().equals("cosmeticos")){wardrobe.menu(player,args);return true;}
        UUID id=player.getUniqueId();
        long now=System.currentTimeMillis();
        next.values().removeIf(expiry->expiry<=now);
        if(next.containsKey(id)){
            player.sendMessage(text("Esperá "+((next.get(id)-now+999)/1000)+" segundos para pedir otro código."));
            return true;
        }
        next.put(id,now+controls.cooldown()*1000L);
        String name=player.getName();
        boolean bedrock=FloodgateApi.getInstance().isFloodgatePlayer(id);
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            Component answer;
            try {
                String code=bridge.code(id,name,bedrock);
                answer=text("PelaStore · ",NamedTextColor.GOLD)
                    .append(text(code+"  [Copiar código]",NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.copyToClipboard(code))
                        .hoverEvent(HoverEvent.showText(text("Copiar al portapapeles"))))
                    .append(text("\nVence en 5 minutos. No lo compartas.",NamedTextColor.GRAY));
            }
            catch(Exception e){answer=text("No se pudo vincular. Revisá el laboratorio y reintentá.");}
            final Component msg=answer;
            getServer().getScheduler().runTask(this,()->{
                if(getServer().getPlayer(id)==player && authenticated(player)) player.sendMessage(msg);
            });
        });
        return true;
    }

    void poll(){
        if(busy.get()) return;
        List<UUID> ids=getServer().getOnlinePlayers().stream().filter(this::authenticated).map(Player::getUniqueId).sorted().toList();
        if(ids.isEmpty()) return;
        int start=cursor%ids.size();
        int end=Math.min(start+80,ids.size());
        cursor=end;
        busy.set(true);
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            try {
                String health=bridge.health();
                controls.result(health);
                if(!health.equals("Conectado")) return;
                bridge.process(ids.subList(start,end),id->{
                    try {
                        return getServer().getScheduler().callSyncMethod(this,()->authenticated(getServer().getPlayer(id)))
                            .get(2,TimeUnit.SECONDS);
                    }catch(Exception e){return false;}
                });
            }catch(Exception e){
                if(!status().equals("Sin conexión")) getLogger().warning("Puente de prueba sin respuesta. Se reintentará.");
                controls.result("Sin conexión");
            }
            finally {busy.set(false);}
        });
    }
    @Override public void onDisable(){ controls.close(); if(bridge!=null) bridge.close(); }
}
