package uy.pelacraft;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import net.kyori.adventure.text.event.ClickEvent;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

final class Wardrobe implements Listener {
    private static final Map<String,String> LABELS=Map.of("amatista","Estela de amatista",
        "luciernagas","Luciérnagas","destello","Destello solar",
        "tag","Tag personalizado","nombre","Color de nick","chat","Color de chat","prefijo","Prefijo Explorador");
    private static final List<String> RANKS=List.of("novato","novato_plus","novato_plusplus","experimentado",
        "recluta","soldado","general","lider","veterano","semidios");
    private final PelaStore plugin;
    private record Outfit(List<String> owned,String effect){}
    private final Map<UUID,Outfit> cache=new HashMap<>();
    private final Map<UUID,Location> last=new HashMap<>();
    private final Set<UUID> pending=new HashSet<>();
    private boolean warned;
    private int cursor;
    private int frame;

    private final Identity identity;
    Wardrobe(PelaStore plugin){this.plugin=plugin;identity=new Identity(plugin);}
    String placeholder(UUID id,String key){return identity.placeholder(id,key);}
    void customize(Player p,String command,String[] args){
        String sku=switch(command){case "colornick"->"nombre";case "colorchat"->"chat";default->"tag";};
        Outfit outfit=cache.get(p.getUniqueId());
        if(!active() || outfit==null || !outfit.owned().contains(sku)){
            p.sendMessage(text("Primero desbloqueá "+LABELS.get(sku)+" en la tienda de ensayo.",YELLOW));return;
        }
        if(pending.contains(p.getUniqueId())){p.sendMessage(text("Actualizando. Probá en unos segundos."));return;}
        if(identity.configure(p,sku,args)) sync(p,sku);
    }
    void start(){
        Bukkit.getPluginManager().registerEvents(this,plugin);
        Bukkit.getPluginManager().registerEvents(identity,plugin);
        Bukkit.getScheduler().runTaskTimer(plugin,this::draw,20,3);
        Bukkit.getScheduler().runTaskTimer(plugin,()->{
            if(!active()){cache.clear();last.clear();identity.clear();return;}
            var online=Bukkit.getOnlinePlayers().stream().filter(plugin::authenticated).toList();
            if(!online.isEmpty()) sync(online.get(Math.floorMod(cursor++,online.size())),null);
        },120,120);
    }
    private boolean active(){return plugin.status().equals("Conectado");}

    private Map<String,Object> snapshot(Player p){
        var map=new HashMap<String,Object>();
        map.put("uuid",p.getUniqueId());
        var url=p.getPlayerProfile().getTextures().getSkin();
        map.put("skin",Skin.hash(url==null?"":url.toString()));
        map.put("ticks",Math.max(0,p.getStatistic(Statistic.PLAY_ONE_MINUTE)));
        map.put("kills",p.getStatistic(Statistic.PLAYER_KILLS));
        map.put("mobs",p.getStatistic(Statistic.MOB_KILLS));
        map.put("deaths",p.getStatistic(Statistic.DEATHS));
        var plugins=Bukkit.getPluginManager();
        if(plugins.isPluginEnabled("LuckPerms")){
            // Una cuenta con permisos globales no permite inferir un rango.
            if(!p.hasPermission("group.pelastore_unknown")){
                for(int i=0;i<RANKS.size();i++) if(p.hasPermission("group."+RANKS.get(i))) map.put("rank",i);
            }
        }
        var clans=plugins.getPlugin("PelaClanes");
        if(clans!=null && clans.isEnabled()) try {
            var clan=clans.getClass().getMethod("clanDe",UUID.class).invoke(clans,p.getUniqueId());
            map.put("clan",clan==null?"":clan.getClass().getField("nombre").get(clan));
        }catch(ReflectiveOperationException ignored){}
        var economy=plugins.getPlugin("Essentials");
        if(economy!=null && economy.isEnabled()) try {
            var user=economy.getClass().getMethod("getUser",UUID.class).invoke(economy,p.getUniqueId());
            if(user!=null) map.put("balance",user.getClass().getMethod("getMoney").invoke(user));
        }catch(ReflectiveOperationException ignored){}
        return map;
    }

    void menu(Player p,String[] args){
        if(args.length==1 && (args[0].equals("ocultar") || args[0].equals("mostrar"))){
            identity.toggle(p,args[0].equals("ocultar"));return;
        }
        if(!active()){p.sendMessage(text("El laboratorio está en pausa o sin conexión."));return;}
        var outfit=cache.get(p.getUniqueId());
        if(args.length==0){
            p.sendMessage(text("✦ Cosméticos · 1 espacio",GOLD));
            boolean hidden=identity.hidden(p);
            p.sendMessage(text(hidden?"[Mostrar partículas ajenas]":"[Ocultar partículas ajenas]",YELLOW)
                .clickEvent(ClickEvent.runCommand("/cosmeticos "+(hidden?"mostrar":"ocultar"))));
            if(outfit==null || outfit.owned().isEmpty()){
                p.sendMessage(text("Usá /vincular, simulá un efecto en /tienda y esperá la sincronización.",GRAY));
                return;
            }
            for(String sku:outfit.owned()) if(LABELS.containsKey(sku))
                p.sendMessage(text((sku.equals(outfit.effect())?"✓ ":"+ ")+LABELS.get(sku),AQUA)
                    .clickEvent(ClickEvent.runCommand("/cosmeticos "+sku)));
            for(String sku:outfit.owned()){
                String cmd=Identity.command(sku);
                if(!cmd.isEmpty()) p.sendMessage(text("[Personalizar · /"+cmd+"]",GREEN)
                    .clickEvent(ClickEvent.runCommand("/"+cmd)));
            }
            p.sendMessage(text("[Quitar cosmético]",YELLOW).clickEvent(ClickEvent.runCommand("/cosmeticos quitar")));
            return;
        }
        String effect=args[0].equals("quitar")?"":args[0];
        if(args.length!=1 || (!effect.isEmpty() && (!LABELS.containsKey(effect) || outfit==null || !outfit.owned().contains(effect)))){
            p.sendMessage(text("Elegí uno de tus efectos en /cosmeticos."));return;
        }
        sync(p,effect);
    }

    private void sync(Player p,String choice){
        UUID id=p.getUniqueId();
        if(!pending.add(id)){
            if(choice!=null) p.sendMessage(text("Actualizando. Probá en unos segundos."));
            return;
        }
        var payload=choice==null?snapshot(p):Map.<String,Object>of("uuid",id,"effect",choice);
        var sr=Bukkit.getPluginManager().getPlugin("SkinsRestorer");
        ClassLoader loader=sr!=null && sr.isEnabled()?sr.getClass().getClassLoader():null;
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            Outfit result=null;
            try {
                if(choice==null && loader!=null) try {
                    String selected=Skin.selected(loader,id);
                    if(!selected.isEmpty()) payload.put("skin",selected);
                }catch(ReflectiveOperationException | RuntimeException | LinkageError e){
                    if(!warned){warned=true;plugin.getLogger().warning("SkinsRestorer no disponible. Usando perfil de Paper.");}
                }
                result=plugin.lab().call(choice==null?"profile":"equip",payload,Outfit.class);
            } catch(Exception ignored){}
            Outfit answer=result;
            Bukkit.getScheduler().runTask(plugin,()->{
                pending.remove(id);
                if(Bukkit.getPlayer(id)!=p || !plugin.authenticated(p) || !active()) return;
                if(answer==null){ cache.remove(id);identity.remove(id); }
                else {
                    Outfit before=cache.put(id,answer);
                    identity.update(p,answer.owned().contains(answer.effect())?answer.effect():"");
                    String cmd=Identity.command(answer.effect());
                    if(!cmd.isEmpty() && (before==null || !answer.effect().equals(before.effect())))
                        p.sendMessage(text("[Personalizar · /"+cmd+"]",AQUA).clickEvent(ClickEvent.runCommand("/"+cmd)));
                    if("destello".equals(answer.effect()) && (before==null || !"destello".equals(before.effect())))
                        p.sendMessage(text("☀ Destello solar · La estrella aparece al matar a un mob o jugador.",GOLD));
                }
                if(choice!=null) p.sendMessage(text(answer==null?"No se pudo guardar.":choice.isEmpty()?
                    "Cosmético quitado.":"Equipaste "+LABELS.get(choice)+"."));
            });
        });
    }
    @EventHandler public void leave(PlayerQuitEvent event){
        UUID id=event.getPlayer().getUniqueId();
        cache.remove(id);last.remove(id);identity.remove(id);
    }
    private String effect(Player p){
        var outfit=cache.get(p.getUniqueId());
        return active() && outfit!=null && plugin.authenticated(p) && outfit.owned().contains(outfit.effect())?outfit.effect():"";
    }
    private static final Particle.DustTransition VIOLET=new Particle.DustTransition(
        Color.fromRGB(0xF4BFFF),Color.fromRGB(0x922EFF),1.55f);
    private static final Particle.DustOptions CRYSTAL=new Particle.DustOptions(Color.fromRGB(0xBB67FF),1.8f);
    private static final Particle.DustOptions SUN=new Particle.DustOptions(Color.fromRGB(0xFFB717),1.6f);
    private static final Particle.DustOptions LIGHT=new Particle.DustOptions(Color.fromRGB(0xFFF7A1),1.25f);

    private List<Player> viewers(Player owner,Location origin){
        List<Player> result=new ArrayList<>();
        result.add(owner);
        if(owner.isSneaking() || owner.isInvisible() || owner.getGameMode()==GameMode.SPECTATOR) return result;
        for(Player viewer:owner.getTrackedBy()){
            if(result.size()>=17) break;
            if(viewer==owner || viewer.getWorld()!=origin.getWorld() || !viewer.canSee(owner)) continue;
            if(Style.share(identity.hidden(viewer),owner.isSneaking(),owner.isInvisible(),
                    owner.getGameMode()==GameMode.SPECTATOR,viewer.getLocation().distanceSquared(origin))
                && plugin.authenticated(viewer) && viewer.hasLineOfSight(owner)) result.add(viewer);
        }
        return result;
    }
    private void draw(){
        frame=(frame+1)%360;
        double angle=frame*Math.PI/10;
        for(Player p:Bukkit.getOnlinePlayers()){
            String selected=effect(p);
            if(!plugin.authenticated(p)){identity.remove(p.getUniqueId());cache.remove(p.getUniqueId());last.remove(p.getUniqueId());continue;}
            if(p.isDead() || p.isInvisible() || p.getGameMode()==GameMode.SPECTATOR){
                last.remove(p.getUniqueId());
                continue;
            }
            if(!"amatista".equals(selected)){
                last.remove(p.getUniqueId());
                if(!"luciernagas".equals(selected) || frame%2!=0) continue;
                // Dos grupos opuestos, alejados de la cámara. Cada insecto tiene su propio vuelo.
                var audience=viewers(p,p.getLocation());
                for(int sign:new int[]{1,-1}){
                    Location center=p.getLocation().add(sign*1.16*Math.cos(angle),
                        1.05+sign*.46*Math.sin(angle*2),sign*1.16*Math.sin(angle));
                    for(Player viewer:audience) viewer.spawnParticle(Particle.FIREFLY,center,3,.29,.32,.29,0);
                }
                continue;
            }
            Location at=p.getLocation();
            Location prev=last.put(p.getUniqueId(),at);
            if(prev==null || prev.getWorld()!=at.getWorld()) continue;
            double distance=at.distanceSquared(prev);
            if(distance<.004 || distance>=9) continue;
            // Rellenar el tramo entre muestras al correr, sin dibujar saltos de teletransporte.
            int steps=Math.min(4,(int)Math.ceil(Math.sqrt(distance)/.36));
            var delta=at.toVector().subtract(prev.toVector()).multiply(1.0/steps);
            var audience=viewers(p,at);
            prev.add(0,.19,0);
            for(int i=0;i<steps;i++){
                for(Player viewer:audience) viewer.spawnParticle(Particle.DUST_COLOR_TRANSITION,prev,4,.19,.09,.19,0,VIOLET);
                for(Player viewer:audience) viewer.spawnParticle(Particle.DUST,prev,2,.24,.15,.24,0,CRYSTAL);
                prev.add(delta);
            }
            for(Player viewer:audience) viewer.spawnParticle(Particle.END_ROD,prev,2,.21,.1,.21,.018);
        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(EntityDeathEvent e){
        Player p=e.getEntity().getKiller();
        if(p==null || p.equals(e.getEntity()) || !"destello".equals(effect(p))
            || p.getWorld()!=e.getEntity().getWorld()) return;
        Location at=e.getEntity().getLocation().add(0,1.15,0);
        if(at.distanceSquared(p.getEyeLocation())>64*64) return;
        for(Player viewer:viewers(p,at)){
            viewer.spawnParticle(Particle.END_ROD,at,16,.1,.1,.1,.085);
            viewer.spawnParticle(Particle.WAX_ON,at,24,.28,.32,.28,.12);
            star(viewer,at,.68,LIGHT);
        }
        Bukkit.getScheduler().runTaskLater(plugin,()->{
            if(p.isOnline() && !p.isDead() && p.getWorld()==at.getWorld()
                && "destello".equals(effect(p))) for(Player viewer:viewers(p,at)) star(viewer,at,1.13,SUN);
        },5);
    }

    // La estrella mira al jugador incluso si viene desde un costado.
    private void star(Player p,Location at,double scale,Particle.DustOptions color){
        var normal=p.getEyeLocation().toVector().subtract(at.toVector());
        if(normal.lengthSquared()<.01) return;
        normal.normalize();
        var axis=Math.abs(normal.getY())>.98 ? new org.bukkit.util.Vector(0,0,1) : new org.bukkit.util.Vector(0,1,0);
        var right=axis.crossProduct(normal).normalize();
        var up=normal.clone().crossProduct(right);
        for(int i=0;i<10;i++){
            double a=Math.PI*i/5, b=Math.PI*(i+1)/5;
            double r=i%2==0?scale:scale*.43, next=i%2==0?scale*.43:scale;
            for(int j=0;j<4;j++){
                double t=j*.25;
                double x=(1-t)*r*Math.sin(a)+t*next*Math.sin(b);
                double y=(1-t)*r*Math.cos(a)+t*next*Math.cos(b);
                Location point=at.clone().add(right.clone().multiply(x)).add(up.clone().multiply(y));
                p.spawnParticle(Particle.DUST,point,1,0,0,0,0,color);
            }
        }
    }
}
