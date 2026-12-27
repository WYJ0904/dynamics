package dynamics;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

record Settings(int debris, int cap, int radius, int scan, int changes, double force, double shake, int span) {
    static Settings preset(String name){
        return switch(name){
            case "lite" -> new Settings(4,96,32,600,10,.85,.35,6);
            case "cinema" -> new Settings(16,550,80,3200,38,1.15,1,6);
            default -> new Settings(8,224,48,1500,20,1,.65,6);
        };
    }
    static Settings load(){
        Path file=FabricLoader.getInstance().getConfigDir().resolve("dynamics.properties");
        var p=new Properties();
        try{
            if(Files.notExists(file))Files.writeString(file,"""
                # Dynamics 1.0 | lite, balanced, cinema
                preset=balanced
                # Optional overrides
                # fragments=8
                # maxBodies=224
                # distance=48
                # scanLimit=1500
                # changesPerTick=20
                # intensity=1.0
                # shake=0.65
                # span=6
                """,StandardOpenOption.CREATE_NEW);
            try(var in=Files.newBufferedReader(file)){p.load(in);}
            Settings d=preset(p.getProperty("preset","balanced").trim());
            return new Settings((int)read(p,"fragments",d.debris,0,32),(int)read(p,"maxBodies",d.cap,32,768),
                (int)read(p,"distance",d.radius,16,96),(int)read(p,"scanLimit",d.scan,100,4096),
                (int)read(p,"changesPerTick",d.changes,2,48),read(p,"intensity",d.force,.1,2),
                read(p,"shake",d.shake,0,2),(int)read(p,"span",d.span,2,16));
        }catch(IOException|IllegalArgumentException ex){
            LoggerFactory.getLogger("Dynamics").warn("Invalid dynamics.properties, using balanced",ex);
            return preset("balanced");
        }
    }
    private static double read(Properties p,String key,double def,double low,double high){
        double value=Double.parseDouble(p.getProperty(key,Double.toString(def)));
        return Double.isFinite(value)?Math.clamp(value,low,high):def;
    }
}

