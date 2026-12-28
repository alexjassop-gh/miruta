package mx.alexjp.mirutamovil;
import android.database.Cursor;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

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

    static JSONObject period(RouteDb db,RouteDb.Period p,long at)throws JSONException{
        long end=p.end==0?at:Math.min(p.end,at);
        RouteDb.Period frozen=new RouteDb.Period(p.id,p.journey,p.start,end,p.state);
        TrackMath.Metrics m=db.metrics(frozen);long duration=Math.max(0,end-p.start);
        return new JSONObject().put("id",p.id).put("start",iso(p.start)).put("end",p.end==0?JSONObject.NULL:iso(p.end))
            .put("measured_until",iso(end)).put("duration_ms",duration).put("gps_km",Math.round(m.meters)/1000.0)
            .put("moving_ms",m.movingMs).put("stopped_ms",m.stoppedMs).put("no_gps_ms",Math.max(0,duration-m.coveredMs));
    }
    static JSONObject snapshot(RouteDb db,long j)throws JSONException{
        android.database.sqlite.SQLiteDatabase sql=db.getReadableDatabase();
        sql.beginTransactionNonExclusive();
        try{
            long now=System.currentTimeMillis();RouteDb.Period total=db.journey(j);
            if(total==null)throw new IllegalArgumentException("Jornada inexistente");
            long end=total.end==0?now:total.end;
            JSONObject o=new JSONObject().put("format","miruta-jornada").put("schema",1).put("app_version","0.3.0")
                .put("journey_id",db.uid(j)).put("captured_at",iso(now)).put("status",total.end==0?"IN_PROGRESS":"FINISHED")
                .put("operational_date",JourneyMath.operationalDate(total.start)).put("operational_timezone",JourneyMath.ZONE.toString())
                .put("crosses_04_cutoff",!JourneyMath.operationalDate(total.start).equals(JourneyMath.operationalDate(end)))
                .put("journey",period(db,total,end)).put("point_count",db.pointCount(j));
            long pause=db.pauseMs(j,end);
            o.put("personal_pause_ms",pause).put("work_elapsed_ms",Math.max(0,end-total.start-pause));
            JSONArray trips=new JSONArray(),pauses=new JSONArray(),events=new JSONArray(),stops=new JSONArray();
            int done=0,cancelled=0,active=0;
            for(RouteDb.Period p:db.trips(j)){
                trips.put(period(db,p,end).put("number",p.number==0?JSONObject.NULL:p.number).put("status",p.state));
                if("DONE".equals(p.state))done++;else if("CANCELLED".equals(p.state))cancelled++;else active++;
            }
            for(RouteDb.Period p:db.pauses(j))pauses.put(new JSONObject().put("start",iso(p.start)).put("end",p.end==0?JSONObject.NULL:iso(p.end)).put("duration_ms",Math.max(0,Math.min(p.end==0?end:p.end,end)-p.start)).put("source",p.state));
            try(Cursor c=db.observationEvents(j)){while(c.moveToNext())events.put(new JSONObject().put("at",iso(c.getLong(0))).put("kind",c.getString(1)).put("trip_id",c.getLong(2)));}
            // No coordinates in the compact snapshot. Identify continuous stationary segments >= 30 s.
            try(Cursor c=db.points(j,total.start,end)){
                TrackMath.Point previous=null;long stopStart=0,stopEnd=0;
                while(c.moveToNext()){
                    TrackMath.Point b=new TrackMath.Point(c.getLong(0),c.getDouble(1),c.getDouble(2),c.getDouble(3),c.getDouble(4));
                    if(previous!=null){
                        TrackMath.Metrics m=new TrackMath.Metrics();m.add(previous,b,total.start,end);
                        if(m.stoppedMs>0){if(stopStart==0)stopStart=previous.time;stopEnd=b.time;}
                        else{addStop(stops,stopStart,stopEnd);stopStart=stopEnd=0;}
                    }previous=b;
                }addStop(stops,stopStart,stopEnd);
            }
            JSONObject closing=db.closure(j);o.put("trips",trips).put("pauses",pauses).put("stops",stops).put("events",events)
                .put("counts",new JSONObject().put("done",done).put("cancelled",cancelled).put("active",active))
                .put("manual_closure",closing).put("calculated_finance",FinanceMath.calculate(closing));
            sql.setTransactionSuccessful();return o;
        }finally{sql.endTransaction();}
    }
    private static void addStop(JSONArray a,long start,long end)throws JSONException{
        if(start>0&&end-start>=30000)a.put(new JSONObject().put("start",iso(start)).put("end",iso(end)).put("duration_ms",end-start));
    }
}
