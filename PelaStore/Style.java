package uy.pelacraft;

import java.text.Normalizer;
import java.util.*;

record Style(String sku, String color, String tag) {
    static final List<String> PALETTE=List.of("#55FFFF","#55FF88","#FFE066","#FF9955",
        "#FF6666","#FF77CC","#C993FF","#5599FF","#FFFFFF","#AAAAAA");

    static boolean validColor(String color){
        return color!=null && color.matches("#[a-fA-F0-9]{6}");
    }
    static boolean validTag(String tag){
        if(tag==null || !tag.matches("[A-Za-z0-9áéíóúüñÁÉÍÓÚÜÑ_+!?.★☆✦✧♥♡♦♣♠☀☾⚡☁❄✿✔✖♛⚔∞•-]{1,8}")) return false;
        String plain=Normalizer.normalize(tag,Normalizer.Form.NFD).toLowerCase(Locale.ROOT)
            .replace('0','o').replace('1','i').replace('4','a').replace('3','e').replace('5','s')
            .replaceAll("[^a-z]","");
        return !plain.matches("admin.*|adm|staff.*|mod|mods|moder.*|owner.*|helper.*|op|soporte|equipo|fundador|due[ñn]o|builder|dev|novato|recluta|soldado|general|lider|veterano|semidios");
    }
    String placeholder(String key){
        if(sku.equals("nombre") && key.equals("nick")) return color;
        if(sku.equals("tag") && key.equals("tag")) return " &8["+color+tag+"&8]&r";
        return "";
    }
    static boolean share(boolean hidden, boolean sneaking, boolean invisible, boolean spectator, double distanceSquared){
        return !hidden && !sneaking && !invisible && !spectator && distanceSquared<=24*24;
    }
}
