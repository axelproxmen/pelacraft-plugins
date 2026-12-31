package uy.pelacraft;

import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class StoreCommands {
    private final PelaStore plugin;
    private final AtomicBoolean checking=new AtomicBoolean();
    private Runnable removeExpansion;
    private BukkitTask task;
    private volatile String state="Solo catálogo";
    private volatile Settings settings;

    StoreCommands(PelaStore plugin){ this.plugin=plugin; }

    String status(){
        return plugin.lab()!=null && settings!=null && !settings.process() ? "Cola detenida" : state;
    }
    int cooldown(){return settings.cooldown();}
    void result(String value){state=value;}

    private boolean enabled(String name){
        return plugin.getServer().getPluginManager().isPluginEnabled(name);
    }

    boolean load(){
        final Settings next;
        try {
            var yaml=new YamlConfiguration();
            yaml.load(new File(plugin.getDataFolder(),"config.yml"));
            next=Settings.read(yaml.getValues(false));
        } catch(Exception e){
            plugin.getLogger().warning("Configuración inválida. Revisá los campos de config.yml.");
            return false;
        }
        settings=next;
        if(task!=null) task.cancel();
        if(plugin.lab()!=null && next.process()){
            task=plugin.getServer().getScheduler().runTaskTimer(plugin,plugin::poll,80,next.interval()*20L);
        }
        if(removeExpansion!=null && !next.placeholders()){
            removeExpansion.run();
            removeExpansion=null;
        }
        if(next.placeholders() && enabled("PlaceholderAPI") && removeExpansion==null){
            try { removeExpansion=StoreExpansion.install(plugin); }
            catch(RuntimeException | LinkageError e){plugin.getLogger().warning("PlaceholderAPI no disponible. El resto sigue activo.");}
        }
        return true;
    }

    void shop(CommandSender sender){
        boolean lab=plugin.lab()!=null;
        String url=lab ? System.getenv("PELA_LAB_URL")+"/tienda" : "https://pelacraft.pages.dev/tienda";
        sender.sendMessage(text(settings.prefix()+" · ",GOLD).append(text("Sin cobros ni entregas reales.",GRAY)));
        sender.sendMessage(text("Abrir tienda → "+url,AQUA).clickEvent(ClickEvent.openUrl(url)));
        if(lab) sender.sendMessage(text("Usá /vincular en la PC del laboratorio.",YELLOW));
    }

    void admin(CommandSender sender,String[] args){
        if(!sender.hasPermission("pelastore.admin")) return;
        switch(args.length==0?"estado":args[0]){
            case "estado" -> {
                sender.sendMessage(text("PelaStore · "+status()+" · Solo simulación",GOLD));
                for(String name:new String[]{"AuthMe","floodgate","Geyser-Spigot","PlaceholderAPI","LuckPerms","TAB"}){
                    var found=plugin.getServer().getPluginManager().getPlugin(name);
                    boolean active=found!=null && found.isEnabled();
                    sender.sendMessage(text(name+" · "+(active?found.getPluginMeta().getVersion():"Inactivo"),active?GREEN:GRAY));
                }
                sender.sendMessage(text("Variables de TAB vía PlaceholderAPI · "+(removeExpansion==null?"Inactivas":"Activas")));
                sender.sendMessage(text("Intervalo "+settings.interval()+" s · Espera entre códigos "+settings.cooldown()+" s"));
            }
            case "recargar" -> sender.sendMessage(text(load()?"Ajustes actualizados.":"Revisá config.yml. Se mantienen los ajustes previos."));
            case "probar" -> {
                if(plugin.lab()==null){sender.sendMessage(text("Solo catálogo. Iniciá el laboratorio para probar el puente."));return;}
                if(!checking.compareAndSet(false,true)){sender.sendMessage(text("Prueba en curso."));return;}
                plugin.getServer().getScheduler().runTaskAsynchronously(plugin,()->{
                    try {state=plugin.lab().health();}
                    catch(Exception e){state="Sin conexión. Revisá el laboratorio y reiniciá ambos procesos juntos.";}
                    finally {checking.set(false);}
                    plugin.getServer().getScheduler().runTask(plugin,()->sender.sendMessage(text("Puente · "+state)));
                });
            }
            default -> sender.sendMessage(text("/pelastore estado | probar | recargar"));
        }
    }
    void close(){
        if(task!=null) task.cancel();
        if(removeExpansion!=null) removeExpansion.run();
    }
}
