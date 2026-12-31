package uy.pelacraft.publico;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import net.kyori.adventure.text.event.ClickEvent;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class PelaEmotes extends JavaPlugin {
    private enum Gesture {
        saludar(Particle.HAPPY_VILLAGER,"¡Hola!"),
        aplaudir(Particle.WAX_ON,"¡Bravo!"),
        llorar(Particle.SPLASH,"Snif…"),
        reir(Particle.NOTE,"¡Jajaja!"),
        corazon(Particle.HEART,"♥"),
        celebrar(Particle.END_ROD,"¡Vamos!");
        final Particle particle;
        final String label;
        Gesture(Particle p,String l){particle=p;label=l;}
    }
    private final Set<UUID> cooling=new HashSet<>();
    private boolean visible(Player p){
        return p.isOnline() && !p.isDead() && !p.isSneaking() && !p.isInvisible()
            && p.getGameMode()!=GameMode.SPECTATOR;
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String alias,String[] args){
        if(!(sender instanceof Player player)){
            sender.sendMessage("PelaEmotes · saludar, aplaudir, llorar, reir, corazon, celebrar");
            return true;
        }
        String key=alias.substring(alias.indexOf(':')+1).toLowerCase(Locale.ROOT);
        if(key.equals("emotes")) key=args.length==1?args[0].toLowerCase(Locale.ROOT):"";
        final Gesture gesture;
        try{gesture=Gesture.valueOf(key);}
        catch(IllegalArgumentException ex){
            player.sendMessage(text("✦ Gestos · Elegí uno",GOLD));
            for(Gesture g:Gesture.values()) player.sendMessage(text("  "+g.label+"  /"+g.name(),AQUA)
                .clickEvent(ClickEvent.runCommand("/emotes "+g.name())));
            return true;
        }
        if(!visible(player)) return true;
        if(!cooling.add(player.getUniqueId())){
            player.sendActionBar(text("Esperá unos segundos",YELLOW));
            return true;
        }
        Bukkit.getScheduler().runTaskLater(this,()->cooling.remove(player.getUniqueId()),100L);
        new BukkitRunnable(){
            int frame;
            @Override public void run(){
                if(!visible(player)||frame>=9){cancel();return;}
                double angle=frame*Math.PI/4;
                Location pos=player.getEyeLocation().add(.5*Math.cos(angle),.57+.04*frame,.5*Math.sin(angle));
                var viewers=new HashSet<>(player.getTrackedBy());
                viewers.add(player);
                for(Player viewer:viewers){
                    if(viewer.getWorld()!=pos.getWorld()||!viewer.canSee(player)
                        ||viewer.getLocation().distanceSquared(pos)>256) continue;
                    if(viewer!=player && !viewer.hasLineOfSight(player)) continue;
                    viewer.spawnParticle(gesture.particle,pos,2,.12,.09,.12,.015);
                    if(viewer==player && frame==0) viewer.sendActionBar(text(gesture.label,GOLD));
                }
                frame++;
            }
        }.runTaskTimer(this,0,3);
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String alias,String[] args){
        return args.length==1?Arrays.stream(Gesture.values()).map(Gesture::name)
            .filter(n->n.startsWith(args[0])).toList():List.of();
    }
}
