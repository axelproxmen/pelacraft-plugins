package uy.pelacraft.publico;

import java.sql.*;
import java.util.*;

final class Book implements AutoCloseable {
    private final Connection db;
    Book(String url) throws SQLException {
        db=DriverManager.getConnection(url);
        try(var s=db.createStatement()){
            s.execute("CREATE TABLE IF NOT EXISTS claims(player TEXT, goal TEXT, amount INTEGER NOT NULL, state TEXT NOT NULL, created INTEGER DEFAULT(unixepoch()), PRIMARY KEY(player,goal))");
        }
    }
    boolean reserve(UUID player,String goal,int amount) throws SQLException {
        try(var q=db.prepareStatement("INSERT INTO claims(player,goal,amount,state) VALUES(?,?,?,'pendiente') ON CONFLICT(player,goal) DO NOTHING")){
            q.setString(1,player.toString());q.setString(2,goal);q.setInt(3,amount);
            return q.executeUpdate()==1;
        }
    }
    void paid(UUID player,String goal) throws SQLException {
        try(var q=db.prepareStatement("UPDATE claims SET state='acreditado' WHERE player=? AND goal=? AND state='pendiente'")){
            q.setString(1,player.toString());q.setString(2,goal);
            if(q.executeUpdate()!=1) throw new SQLException("Movimiento sin reserva");
        }
    }
    List<String> history(UUID player) throws SQLException{
        try(var q=db.prepareStatement("SELECT goal,amount,state FROM claims WHERE player=? ORDER BY created DESC,rowid DESC LIMIT 5")){
            q.setString(1,player.toString());
            List<String> rows=new ArrayList<>();
            try(var r=q.executeQuery()){
                while(r.next()) rows.add(r.getString(1)+" · "+r.getInt(2)+" Pelacoins · "+r.getString(3));
            }
            return rows;
        }
    }
    @Override public void close() throws SQLException{db.close();}
}
