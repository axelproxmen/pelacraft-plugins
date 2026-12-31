package uy.pelacraft;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

final class StoreExpansion extends PlaceholderExpansion {
    private final PelaStore owner;
    private StoreExpansion(PelaStore owner){ this.owner=owner; }
    static Runnable install(PelaStore owner){
        var expansion=new StoreExpansion(owner);
        if (!expansion.register()) throw new IllegalStateException("Identificador no disponible");
        return expansion::unregister;
    }
    @Override public String getIdentifier(){ return "pelastore"; }
    @Override public String getAuthor(){ return "Pelacraft"; }
    @Override public String getVersion(){ return owner.getPluginMeta().getVersion(); }
    @Override public boolean persist(){ return true; }
    @Override public String onRequest(OfflinePlayer player,String key){
        return switch(key){
            case "tag","nick" -> player==null ? "" : owner.wardrobe.placeholder(player.getUniqueId(),key);
            case "estado" -> owner.status();
            case "tienda" -> "/tienda";
            default -> null;
        };
    }
}
