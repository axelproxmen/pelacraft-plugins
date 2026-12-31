package uy.pelacraft.publico;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Checks {
    public static void main(String[] args) throws Exception {
        var cfg=new YamlConfiguration();
        cfg.load(Path.of("PelaRanks/config.yml").toFile());
        var rows=cfg.getStringList("rangos");
        var ranks=Rank.parse(rows);
        assert ranks.size()==50 && ranks.get(24).name().equals("Noble");
        assert ranks.get(49).minutes()==30000 && ranks.get(49).name().equals("ETERNO");
        assert ranks.stream().mapToInt(Rank::cost).sum()==7500;
        rows.set(8,rows.get(7));
        try {Rank.parse(rows);throw new AssertionError();}catch(IllegalArgumentException expected){}
        var date=LocalDate.of(2026,12,27);
        var today=Tasks.today(date);
        for(int i=0;i<365;i++){
            var tasks=Tasks.today(date.plusDays(i));
            assert tasks.stream().filter(g->g.cycle()==Tasks.Cycle.DIARIA).map(Tasks.Goal::action).distinct().count()==3;
        }
        assert today.size()==8 && today.equals(Tasks.today(date));
        assert Tasks.Cycle.SEMANAL.period(date).equals("2026-12-21");
        assert Tasks.Cycle.SEMANAL.period(date.plusDays(1)).equals("2026-12-28");
        assert Tasks.Cycle.MENSUAL.period(date.plusDays(5)).equals("2027-01");
        var first=today.getFirst();
        assert !first.available(first.count()-1,false) && !first.available(first.count(),true);
        assert first.available(first.count(),false);
        UUID player=UUID.randomUUID();
        String key=first.key(date);
        Path file=Files.createTempDirectory(Path.of("build"),"test-").resolve("check.db");
        String url="jdbc:sqlite:"+file;
        try(Book b=new Book(url)){
            assert b.reserve(player,key,5);
            assert !b.reserve(player,key,5);
            assert b.history(player).getFirst().contains("pendiente");
        }
        try(Book b=new Book(url)){
            assert !b.reserve(player,key,5);
            b.paid(player,key);
            assert b.history(player).getFirst().contains("acreditado");
            assert !b.reserve(player,key,5);
            assert b.reserve(UUID.randomUUID(),key,5);
            assert b.reserve(player,first.key(date.plusDays(1)),5);
        }
        System.out.println("OK · rangos, períodos, límites, aislamiento por UUID y recuperación de SQLite");
    }
}
