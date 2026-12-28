package mx.alexjp.mirutamovil;
import android.database.Cursor;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Exports {
    static String local(long t){return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(new Date(t));}
    static String iso(long t){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.US);f.setTimeZone(TimeZone.getTimeZone("UTC"));return f.format(new Date(t));}
    static void csv(RouteDb db,long j,PrintWriter w){
        w.println("jornada,viaje,id,estado,inicio_local,fin_local,inicio_utc,fin_utc,minutos_totales,km_estimados,minutos_movimiento,minutos_detenido_estimados,minutos_sin_datos");
        RouteDb.Period total=db.journey(j);
        if(total!=null){TrackMath.Metrics m=db.metrics(total);long end=total.until(),duration=Math.max(0,end-total.start);
            w.printf(Locale.US,"%d,TOTAL,,JORNADA,%s,%s,%s,%s,%.2f,%.3f,%.2f,%.2f,%.2f%n",j,local(total.start),local(end),iso(total.start),iso(end),duration/60000.0,m.meters/1000,m.movingMs/60000.0,m.stoppedMs/60000.0,Math.max(0,duration-m.coveredMs)/60000.0);
        }
        for(RouteDb.Period p:db.trips(j)){
            TrackMath.Metrics m=db.metrics(p);long end=p.until(),duration=Math.max(0,end-p.start);
            w.printf(Locale.US,"%d,%s,%d,%s,%s,%s,%s,%s,%.2f,%.3f,%.2f,%.2f,%.2f%n",j,p.number==0?"":""+p.number,p.id,p.state,local(p.start),local(end),iso(p.start),iso(end),duration/60000.0,m.meters/1000,m.movingMs/60000.0,m.stoppedMs/60000.0,Math.max(0,duration-m.coveredMs)/60000.0);
        }
    }
    static void observation(RouteDb db,long j,PrintWriter w){
        w.println("jornada,hora_local,hora_utc,evento,viaje_id");
        try(Cursor c=db.observationEvents(j)){
            while(c.moveToNext()){long t=c.getLong(0);w.printf(Locale.US,"%d,%s,%s,%s,%d%n",j,local(t),iso(t),c.getString(1),c.getLong(2));}
        }
    }
    static void gpx(RouteDb db,long j,PrintWriter w){
        w.println("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx version=\"1.1\" creator=\"MiRuta Movil\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>Jornada "+j+"</name>");
        long prev=0;
        try(Cursor c=db.points(j,0,Long.MAX_VALUE)){
            while(c.moveToNext()){long t=c.getLong(0);
                if(prev==0||t-prev>TrackMath.MAX_GAP_MS){if(prev!=0)w.println("</trkseg>");w.println("<trkseg>");}
                w.printf(Locale.US,"<trkpt lat=\"%.7f\" lon=\"%.7f\"><time>%s</time></trkpt>%n",c.getDouble(1),c.getDouble(2),iso(t));prev=t;
            }
        }
        if(prev!=0)w.println("</trkseg>");w.println("</trk></gpx>");
    }
}
