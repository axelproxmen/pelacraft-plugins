package uy.pelacraft.publico;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class PelaRanks extends JavaPlugin implements Listener {
    private static final String[] ROMAN={"I","II","III","IV","V","VI","VII","VIII","IX","X"};
    private static final Material[] ICONS={Material.OAK_SAPLING,Material.IRON_AXE,Material.COMPASS,
        Material.DIAMOND_SWORD,Material.SHIELD,Material.GOLDEN_HELMET,Material.ENCHANTING_TABLE,
        Material.DRAGON_EGG,Material.NETHER_STAR,Material.BEACON};
    private List<Rank> ranks;
    private List<String> stages;
    static final class Menu implements InventoryHolder {
        final int page;
        final Inventory inv;
        Menu(int page,String title){
            this.page=page;
            inv=Bukkit.createInventory(this,45,text(title));
        }
        @Override public Inventory getInventory(){return inv;}
        void put(int slot,Material mat,Component name,Component... lore){
            ItemStack item=new ItemStack(mat);
            item.editMeta(meta->{meta.displayName(name);meta.lore(List.of(lore));meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);});
            inv.setItem(slot,item);
        }
    }
    @Override public void onEnable(){
        saveDefaultConfig();
        stages=getConfig().getStringList("etapas");
        ranks=Rank.parse(getConfig().getStringList("rangos"));
        if(stages.size()!=10) throw new IllegalArgumentException("Se requieren 10 etapas");
        getServer().getPluginManager().registerEvents(this,this);
        getLogger().info("50 rangos · 10 etapas · vista previa sin cobros");
    }
    private int level(Player p){
        if(!p.hasPermission("pelaranks.nivel.51"))
            for(int n=50;n>=2;n--) if(p.hasPermission("pelaranks.nivel."+n)) return n;
        return 1;
    }
    private Component title(int index){
        Rank rank=ranks.get(index);
        return text("["+ROMAN[index/5]+"] "+rank.name(),TextColor.fromHexString(rank.color()));
    }
    private void open(Player p,int page,Player target){
        int n=level(target);
        Menu m=new Menu(page,page==-2?"Perfil · "+target.getName():page==-1?"Pelacraft · Tu camino":ROMAN[page]+" · "+stages.get(page));
        if(page==-2){
            m.put(13,Material.PLAYER_HEAD,text(target.getName(),GOLD),title(n-1),
                text("Etapas completas · "+(n/5)+"/10",AQUA));
            m.inv.getItem(13).editMeta(SkullMeta.class,meta->meta.setPlayerProfile(target.getPlayerProfile()));
            int minutes=target.getStatistic(Statistic.PLAY_ONE_MINUTE)/1200;
            m.put(20,Material.CLOCK,text("Tiempo total",GOLD),text(minutes/60+" h "+minutes%60+" min",WHITE));
            m.put(22,Material.IRON_SWORD,text("Combate",GOLD),
                text("Mobs · "+target.getStatistic(Statistic.MOB_KILLS),WHITE),
                text("PvP · "+target.getStatistic(Statistic.PLAYER_KILLS),WHITE));
            m.put(24,Material.TOTEM_OF_UNDYING,text("Muertes · "+target.getStatistic(Statistic.DEATHS),GOLD));
        }else if(page==-1){
            for(int i=0;i<10;i++){
                m.put(11+i%5+9*(i/5),ICONS[i],text(ROMAN[i]+" · "+stages.get(i),GOLD),
                    text("Rangos "+(i*5+1)+" a "+(i*5+5),GRAY),
                    text(n>=(i+1)*5?"Completada":n>=i*5?"En curso":"Por descubrir",AQUA));
            }
            m.put(31,Material.PLAYER_HEAD,text("Mi perfil",AQUA),title(n-1));
        }else{
            for(int i=0;i<5;i++){
                int j=page*5+i;
                Rank r=ranks.get(j);
                List<Component> lore=new ArrayList<>();
                if(j==n){
                    lore.add(text("Próximo ascenso · vista previa",YELLOW));
                    lore.add(text("Tiempo activo · "+r.minutes()/60+" h "+r.minutes()%60+" min",AQUA));
                    lore.add(text("Costo propuesto · "+r.cost()+" Pelacoins",GOLD));
                }else lore.add(text(j<n?"Alcanzado":"Requisitos ocultos",GRAY));
                m.put(11+i,j<n?Material.LIME_STAINED_GLASS_PANE:j==n?ICONS[page]:Material.GRAY_STAINED_GLASS_PANE,
                    title(j),lore.toArray(Component[]::new));
            }
            m.put(31,Material.CHEST,text("Premio de etapa",GOLD),text("Pendiente de definir",GRAY));
            if(page>0) m.put(36,Material.ARROW,text("Anterior",YELLOW));
            if(page<9) m.put(44,Material.ARROW,text("Siguiente",YELLOW));
        }
        m.put(40,page==-1?Material.BARRIER:Material.BOOK,text(page==-1?"Cerrar":"Ver etapas",WHITE));
        p.openInventory(m.inv);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player player)) return;
        int slot=e.getRawSlot(),page=m.page;
        if(slot<0 || slot>=45 || m.inv.getItem(slot)==null) return;
        int dest;
        if(slot==40) dest=page==-1?-3:-1;
        else if(page==-1) dest=slot==31?-2:slot<20?slot-11:slot-15;
        else if(page>=0 && (slot==36 || slot==44)) dest=page+(slot==36?-1:1);
        else return;
        Bukkit.getScheduler().runTask(this,()->{
            if(!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder()!=m) return;
            if(dest==-3) player.closeInventory();
            else open(player,dest,player);
        });
    }
    @EventHandler public void drag(InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String alias,String[] args){
        if(!(sender instanceof Player p)){sender.sendMessage("PelaRanks · "+ranks.size()+" rangos · "+stages.size()+" etapas");return true;}
        boolean profile=cmd.getName().equals("perfil");
        Player target=profile && args.length>0?Bukkit.getPlayerExact(args[0]):p;
        if(target==null || !p.canSee(target)) p.sendMessage(text("Jugador no disponible.",RED));
        else open(p,profile?-2:-1,target);
        return true;
    }
}
