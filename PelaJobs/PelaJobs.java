package uy.pelacraft.publico;

import java.time.*;
import java.util.*;
import java.sql.SQLException;
import org.bukkit.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.event.ClickEvent;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class PelaJobs extends JavaPlugin implements Listener {
    private ZoneId zone;
    private boolean enabled;
    private Book book;
    private LocalDate day;
    private List<Tasks.Goal> goals;
    private static final Set<Material> CROPS=Set.of(Material.WHEAT,Material.POTATOES,Material.CARROTS,Material.BEETROOTS);
    private static final Set<Material> FISH=Set.of(Material.COD,Material.SALMON,Material.TROPICAL_FISH,Material.PUFFERFISH);

    @Override public void onEnable(){
        saveDefaultConfig();
        zone=ZoneId.of(getConfig().getString("zona","America/Montevideo"));
        enabled=getConfig().getBoolean("acreditar",false);
        try {book=new Book("jdbc:sqlite:"+getDataFolder().toPath().resolve("premios.db"));}
        catch(SQLException e){throw new IllegalStateException("No se pudo abrir el registro de premios",e);}
        refresh();
        getServer().getPluginManager().registerEvents(this,this);
        getLogger().info(enabled?"Solicitudes de acreditación habilitadas":"Vista previa · créditos desactivados");
    }
    @Override public void onDisable(){
        if(book!=null) try{book.close();}catch(SQLException e){getLogger().warning("Revisá el registro de premios.");}
    }
    private void refresh(){
        var now=LocalDate.now(zone);
        if(!now.equals(day)){day=now;goals=Tasks.today(now);}
    }
    private boolean playing(Player p){
        return p.getGameMode()==GameMode.SURVIVAL && p.isOnline();
    }
    private NamespacedKey key(String id){return new NamespacedKey(this,id);}
    private int progress(Player p,Tasks.Goal g){
        var data=p.getPersistentDataContainer();
        if(!g.key(day).equals(data.get(key(g.id()+"_period"),PersistentDataType.STRING))) return 0;
        return data.getOrDefault(key(g.id()),PersistentDataType.INTEGER,0);
    }
    private void count(Player p,Tasks.Action action){
        if(!playing(p))return;
        refresh();
        var data=p.getPersistentDataContainer();
        for(var g:goals) if(action==g.action()){
            int before=progress(p,g);
            if(before>=g.count()) continue;
            data.set(key(g.id()+"_period"),PersistentDataType.STRING,g.key(day));
            data.set(key(g.id()),PersistentDataType.INTEGER,before+1);
            if(before+1==g.count()) p.sendMessage(text("✓ "+g.id()+" · "+command(g),GOLD)
                .clickEvent(ClickEvent.runCommand(command(g))));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void crop(BlockBreakEvent e){
        var block=e.getBlock();
        if(e.isDropItems() && CROPS.contains(block.getType()) && block.getBlockData() instanceof Ageable age
            && age.getAge()==age.getMaximumAge()) count(e.getPlayer(),Tasks.Action.COSECHA);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void fish(PlayerFishEvent e){
        if(e.getState()==PlayerFishEvent.State.CAUGHT_FISH && e.getCaught() instanceof Item item
            && FISH.contains(item.getItemStack().getType())) count(e.getPlayer(),Tasks.Action.PESCA);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hunt(EntityDeathEvent e){
        if(e.getEntity() instanceof Monster mob && mob.getKiller()!=null
            && mob.getEntitySpawnReason()==CreatureSpawnEvent.SpawnReason.NATURAL)
            count(mob.getKiller(),Tasks.Action.CAZA);
    }
    private static String command(Tasks.Goal g){
        return g.cycle()==Tasks.Cycle.TRABAJO?"/trabajos":"/misiones";
    }
    // El proveedor de Vault mantiene el único saldo. Nunca ejecutar comandos de consola.
    private record Wallet(Class<?> api,Object provider){
        boolean deposit(Player p,int amount) throws ReflectiveOperationException {
            var result=api.getMethod("depositPlayer",OfflinePlayer.class,double.class).invoke(provider,p,(double)amount);
            return Boolean.TRUE.equals(result.getClass().getMethod("transactionSuccess").invoke(result));
        }
        double balance(Player p) throws ReflectiveOperationException {
            return (double)api.getMethod("getBalance",OfflinePlayer.class).invoke(provider,p);
        }
    }
    private Wallet wallet(){
        var services=getServer().getServicesManager();
        for(Class<?> type:services.getKnownServices()){
            if(!type.getName().equals("net.milkbowl.vault.economy.Economy")) continue;
            var provider=services.load(type);
            if(provider!=null) return new Wallet(type,provider);
        }
        return null;
    }
    private boolean authenticated(Player p){
        var auth=getServer().getPluginManager().getPlugin("AuthMe");
        if(auth==null) return getServer().getOnlineMode();
        if(!auth.isEnabled()) return false;
        try{
            var api=auth.getClass().getClassLoader().loadClass("fr.xephi.authme.api.v3.AuthMeApi");
            return Boolean.TRUE.equals(api.getMethod("isAuthenticated",Player.class).invoke(api.getMethod("getInstance").invoke(null),p));
        }catch(ReflectiveOperationException ex){return false;}
    }
    private boolean claimed(Player p,Tasks.Goal g){
        return g.key(day).equals(p.getPersistentDataContainer().get(key(g.id()+"_paid"),PersistentDataType.STRING));
    }
    private boolean dailiesDone(Player p){
        return goals.stream().filter(g->g.cycle()==Tasks.Cycle.DIARIA).allMatch(g->progress(p,g)>=g.count());
    }
    private void redeem(Player p,Tasks.Goal g) throws Exception {
        if(!playing(p)||!g.available(g.id().equals("bonus")?(dailiesDone(p)?1:0):progress(p,g),claimed(p,g))){p.sendMessage(text("Objetivo pendiente o ya cobrado.",YELLOW));return;}
        var provider=wallet();
        if(!enabled || provider==null){p.sendMessage(text("Acreditación desactivada o sin proveedor de economía.",YELLOW));return;}
        UUID id=p.getUniqueId();
        String goal=g.key(day);
        // Una interrupción durante el depósito deja la operación en revisión manual.
        if(!book.reserve(id,goal,g.reward())){p.sendMessage(text("Ya registrado. Revisá /banco.",YELLOW));return;}
        if(!provider.deposit(p,g.reward())) throw new IllegalStateException("Depósito rechazado");
        book.paid(id,goal);
        p.getPersistentDataContainer().set(key(g.id()+"_paid"),PersistentDataType.STRING,goal);
        p.sendMessage(text("Recibiste "+g.reward()+" Pelacoins.",GREEN));
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String alias,String[] args){
        refresh();
        if(!(sender instanceof Player p)){
            sender.sendMessage("PelaJobs · "+goals.size()+" objetivos activos · créditos "+enabled);
            return true;
        }
        if(!authenticated(p)){p.sendMessage(text("Primero iniciá sesión.",YELLOW));return true;}
        try{
            if(cmd.getName().equals("banco")){
                Wallet provider=wallet();
                p.sendMessage(text("Saldo · "+(provider==null?"sin proveedor":provider.balance(p)+" Pelacoins"),GOLD));
                p.sendMessage(text("Últimos premios de trabajos y misiones",AQUA));
                var rows=book.history(p.getUniqueId());
                if(rows.isEmpty())p.sendMessage(text("Sin movimientos.",GRAY));
                for(String row:rows)p.sendMessage(text(row,WHITE));
                return true;
            }
            String root="/"+cmd.getName();
            var bonus=new Tasks.Goal("bonus",Tasks.Action.CAZA,1,30,Tasks.Cycle.DIARIA);
            if(root.equals("/misiones") && args.length==2 && args[0].equals("cobrar") && args[1].equals("bonus")){
                redeem(p,bonus);return true;
            }
            if(args.length==2 && args[0].equals("cobrar")){
                for(var g:goals) if(root.equals(command(g)) && g.id().equals(args[1])){
                    redeem(p,g);return true;
                }
                p.sendMessage(text("Objetivo inexistente o vencido.",RED));return true;
            }
            p.sendMessage(text(root.equals("/trabajos")?"✦ Trabajos del día":"✦ Misiones de Pelacraft",GOLD));
            if(!enabled)p.sendMessage(text("Ensayo · cobros desactivados",YELLOW));
            for(var g:goals) if(command(g).equals(root)){
                int done=progress(p,g);
                boolean paid=claimed(p,g);
                String claim=root+" cobrar "+g.id();
                p.sendMessage(text(g.cycle()+" · "+g.id()+" · "+g.action()+" "+done+"/"+g.count(),AQUA)
                    .append(text(" · "+g.reward()+" Pelacoins",GOLD))
                    .append(text(paid?" ✓":g.available(done,paid)?" ["+claim+"]":"",GREEN))
                    .clickEvent(ClickEvent.runCommand(claim)));
            }
            if(root.equals("/misiones")){
                p.sendMessage(text("Bonus por las tres diarias · 30 Pelacoins "+
                    (claimed(p,bonus)?"✓":dailiesDone(p)?"[/misiones cobrar bonus]":"(pendiente)"),GOLD)
                    .clickEvent(ClickEvent.runCommand("/misiones cobrar bonus")));
            }
        }catch(Exception e){
            getLogger().warning("Revisar premios.db · "+e.getClass().getSimpleName());
            p.sendMessage(text("Operación en revisión. Consultá al equipo.",RED));
        }
        return true;
    }
}
