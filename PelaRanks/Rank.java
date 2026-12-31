package uy.pelacraft.publico;

import java.util.*;

record Rank(String name,int minutes,int cost,String color) {
    static List<Rank> parse(List<String> rows){
        List<Rank> result=new ArrayList<>();
        Set<String> names=new HashSet<>(),colors=new HashSet<>();
        int previous=-1;
        for(String row:rows){
            var fields=row.split("[|]",-1);
            if(fields.length!=4) throw new IllegalArgumentException("Fila de rango inválida");
            var rank=new Rank(fields[0],Integer.parseInt(fields[1]),Integer.parseInt(fields[2]),fields[3]);
            if(rank.name.isBlank() || !names.add(rank.name) || !colors.add(rank.color.toLowerCase(Locale.ROOT))
                || !rank.color.matches("#[0-9a-fA-F]{6}") || rank.minutes<=previous
                || (result.isEmpty()?(rank.minutes!=0 || rank.cost!=0):rank.cost<=0))
                throw new IllegalArgumentException("Rango inválido: "+rank.name);
            previous=rank.minutes;
            result.add(rank);
        }
        if(result.size()!=50) throw new IllegalArgumentException("Se requieren 50 rangos");
        return List.copyOf(result);
    }
}
