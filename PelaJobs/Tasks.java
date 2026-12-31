package uy.pelacraft.publico;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

final class Tasks {
    enum Cycle {
        TRABAJO, DIARIA, SEMANAL, MENSUAL;
        String period(LocalDate date){
            return switch(this){
                case MENSUAL -> YearMonth.from(date).toString();
                case SEMANAL -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString();
                default -> date.toString();
            };
        }
    }
    enum Action { PESCA, COSECHA, CAZA }
    record Goal(String id,Action action,int count,int reward,Cycle cycle){
        String key(LocalDate day){return id+"@"+cycle.period(day);}
        boolean available(int amount,boolean claimed){return amount>=count && !claimed;}
    }
    static final List<Goal> all=List.of(
        new Goal("pescador",Action.PESCA,8,5,Cycle.TRABAJO),
        new Goal("agricultor",Action.COSECHA,32,5,Cycle.TRABAJO),
        new Goal("cazador",Action.CAZA,12,5,Cycle.TRABAJO),
        new Goal("rio",Action.PESCA,20,15,Cycle.DIARIA),
        new Goal("huerta",Action.COSECHA,128,15,Cycle.DIARIA),
        new Goal("guardia",Action.CAZA,30,20,Cycle.DIARIA),
        new Goal("costa",Action.PESCA,14,10,Cycle.DIARIA),
        new Goal("trigal",Action.COSECHA,96,12,Cycle.DIARIA),
        new Goal("ronda",Action.CAZA,24,16,Cycle.DIARIA),
        new Goal("puerto",Action.PESCA,80,45,Cycle.SEMANAL),
        new Goal("granja",Action.COSECHA,640,50,Cycle.SEMANAL),
        new Goal("patrulla",Action.CAZA,150,60,Cycle.SEMANAL),
        new Goal("oceano",Action.PESCA,300,120,Cycle.MENSUAL),
        new Goal("valle",Action.COSECHA,2400,140,Cycle.MENSUAL),
        new Goal("fortaleza",Action.CAZA,500,160,Cycle.MENSUAL));
    static List<Goal> today(LocalDate day){
        List<Goal> result=new ArrayList<>();
        for(Cycle cycle:Cycle.values()){
            var candidates=all.stream().filter(g->g.cycle()==cycle).toList();
            if(cycle==Cycle.TRABAJO) result.addAll(candidates);
            else if(cycle==Cycle.DIARIA){
                var random=new SplittableRandom(day.toEpochDay());
                for(Action action:Action.values()){
                    var choices=candidates.stream().filter(g->g.action()==action).toList();
                    result.add(choices.get(random.nextInt(choices.size())));
                }
            }
            else {
                int hash=cycle.period(day).hashCode();
                result.add(candidates.get(Math.floorMod(hash,candidates.size())));
            }
        }
        return List.copyOf(result);
    }
}
