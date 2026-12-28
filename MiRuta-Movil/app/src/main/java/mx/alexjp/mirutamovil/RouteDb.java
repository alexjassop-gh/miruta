package mx.alexjp.mirutamovil;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONObject;

final class RouteDb extends SQLiteOpenHelper {
    static class Period {
        long id,journey,start,end; String state; int number;
        Period(long id,long j,long s,long e,String st){this.id=id;journey=j;start=s;end=e;state=st;}
        long until(){return end==0?System.currentTimeMillis():end;}
    }
    RouteDb(Context c){super(c,"miruta.db",null,2); setWriteAheadLoggingEnabled(true);}
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE journeys(id INTEGER PRIMARY KEY,start INTEGER NOT NULL,end INTEGER)");
        d.execSQL("CREATE TABLE trips(id INTEGER PRIMARY KEY,journey INTEGER NOT NULL,start INTEGER NOT NULL,end INTEGER,status TEXT NOT NULL)");
        d.execSQL("CREATE TABLE points(id INTEGER PRIMARY KEY,journey INTEGER NOT NULL,t INTEGER NOT NULL,lat REAL NOT NULL,lon REAL NOT NULL,accuracy REAL NOT NULL,speed REAL NOT NULL)");
        d.execSQL("CREATE INDEX points_j_t ON points(journey,t)");
        d.execSQL("CREATE INDEX trips_j_t ON trips(journey,start)");
        d.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY,journey INTEGER NOT NULL,t INTEGER NOT NULL,kind TEXT NOT NULL,trip INTEGER)");
        upgrade2(d);
    }
    @Override public void onUpgrade(SQLiteDatabase d,int old,int now){if(old<2)upgrade2(d);}
    private void upgrade2(SQLiteDatabase d){
        d.execSQL("ALTER TABLE journeys ADD COLUMN uid TEXT");
        d.execSQL("ALTER TABLE journeys ADD COLUMN closure TEXT");
        d.execSQL("UPDATE journeys SET uid=lower(hex(randomblob(16))) WHERE uid IS NULL");
        d.execSQL("CREATE UNIQUE INDEX journey_uid ON journeys(uid)");
        d.execSQL("CREATE TABLE pauses(id INTEGER PRIMARY KEY,journey INTEGER NOT NULL,start INTEGER NOT NULL,end INTEGER,reason TEXT NOT NULL)");
        d.execSQL("CREATE INDEX pauses_j_t ON pauses(journey,start)");
        d.execSQL("CREATE TABLE zones(id INTEGER PRIMARY KEY,name TEXT NOT NULL,lat REAL NOT NULL,lon REAL NOT NULL)");
    }
    private long one(SQLiteDatabase d,String sql,String... args){try(Cursor c=d.rawQuery(sql,args)){return c.moveToFirst()?c.getLong(0):0;}}
    private long activeJourney(SQLiteDatabase d){return one(d,"SELECT id FROM journeys WHERE end IS NULL ORDER BY id DESC LIMIT 1");}
    long activeJourney(){return activeJourney(getReadableDatabase());}
    long latestJourney(){return one(getReadableDatabase(),"SELECT id FROM journeys ORDER BY id DESC LIMIT 1");}
    long activeTrip(){long j=activeJourney();return activeTrip(getReadableDatabase(),j);}
    private long activeTrip(SQLiteDatabase d,long j){return one(d,"SELECT id FROM trips WHERE journey=? AND status='ACTIVE' ORDER BY id DESC LIMIT 1",String.valueOf(j));}
    long startJourney(){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try {
            long j=activeJourney(d);
            if(j==0){ContentValues v=new ContentValues();v.put("start",System.currentTimeMillis());v.put("uid",UUID.randomUUID().toString());j=d.insertOrThrow("journeys",null,v);}
            d.setTransactionSuccessful();return j;
        }finally{d.endTransaction();}
    }
    void endJourney(){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            long j=activeJourney(d);long t=System.currentTimeMillis();
            if(j!=0){closePause(d,j,t);close(d,j,t,"DONE"); ContentValues v=new ContentValues();v.put("end",t);d.update("journeys",v,"id=?",new String[]{""+j});}
            d.setTransactionSuccessful();
        }finally{d.endTransaction();}
    }
    private void event(SQLiteDatabase d,long j,long t,String kind,long trip){
        ContentValues v=new ContentValues();v.put("journey",j);v.put("t",t);v.put("kind",kind);v.put("trip",trip);d.insertOrThrow("events",null,v);
    }
    private long open(SQLiteDatabase d,long j,long t){
        ContentValues v=new ContentValues();v.put("journey",j);v.put("start",t);v.put("status","ACTIVE");
        long id=d.insertOrThrow("trips",null,v);event(d,j,t,"START",id);return id;
    }
    private boolean close(SQLiteDatabase d,long j,long t,String status){
        long id=activeTrip(d,j);if(id==0)return false;
        ContentValues v=new ContentValues();v.put("end",t);v.put("status",status);
        d.update("trips",v,"id=?",new String[]{""+id});event(d,j,t,status,id);return true;
    }
    void observe(long time,String kind){
        SQLiteDatabase d=getWritableDatabase();long j=activeJourney(d);
        if(j!=0&&time>=one(d,"SELECT start FROM journeys WHERE id=?",String.valueOf(j)))
            event(d,j,time,kind,activeTrip(d,j));
    }
    private long activePause(SQLiteDatabase d,long j){return one(d,"SELECT id FROM pauses WHERE journey=? AND end IS NULL ORDER BY id DESC LIMIT 1",String.valueOf(j));}
    boolean paused(){SQLiteDatabase d=getReadableDatabase();return activePause(d,activeJourney(d))!=0;}
    private boolean closePause(SQLiteDatabase d,long j,long t){
        long id=activePause(d,j);if(id==0)return false;
        ContentValues v=new ContentValues();v.put("end",Math.max(t,one(d,"SELECT start FROM pauses WHERE id=?",String.valueOf(id))));
        d.update("pauses",v,"id=?",new String[]{""+id});event(d,j,t,"PAUSE_END",0);return true;
    }
    boolean pause(long since,String reason){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            long j=activeJourney(d),now=System.currentTimeMillis();
            if(j==0||activeTrip(d,j)!=0||activePause(d,j)!=0)return false;
            long floor=one(d,"SELECT start FROM journeys WHERE id=?",String.valueOf(j));
            floor=Math.max(floor,one(d,"SELECT COALESCE(MAX(end),0) FROM trips WHERE journey=?",String.valueOf(j)));
            floor=Math.max(floor,one(d,"SELECT COALESCE(MAX(end),0) FROM pauses WHERE journey=?",String.valueOf(j)));
            long start=Math.max(floor,Math.min(since,now));
            ContentValues v=new ContentValues();v.put("journey",j);v.put("start",start);v.put("reason",reason);d.insertOrThrow("pauses",null,v);
            event(d,j,now,"PAUSE_START_"+reason,0);d.setTransactionSuccessful();return true;
        }finally{d.endTransaction();}
    }
    boolean resume(){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        boolean ok=closePause(d,activeJourney(d),System.currentTimeMillis());d.setTransactionSuccessful();return ok;
    }finally{d.endTransaction();}}
    List<Period> pauses(long j){List<Period> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,start,COALESCE(end,0),reason FROM pauses WHERE journey=? ORDER BY start,id",new String[]{""+j})){
        while(c.moveToNext())a.add(new Period(c.getLong(0),j,c.getLong(1),c.getLong(2),c.getString(3)));}return a;}
    long pauseMs(long j,long end){long n=0;for(Period p:pauses(j))n+=Math.max(0,Math.min(end,p.end==0?end:p.end)-p.start);return n;}
    String activePauseReason(){try(Cursor c=getReadableDatabase().rawQuery("SELECT reason FROM pauses WHERE journey=? AND end IS NULL ORDER BY id DESC LIMIT 1",new String[]{""+activeJourney()})){return c.moveToFirst()?c.getString(0):"";}}
    static class Zone{
        final long id; final String name; final double lat,lon;
        Zone(long i,String n,double a,double o){id=i;name=n;lat=a;lon=o;}
    }
    List<Zone> zones(){List<Zone> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,name,lat,lon FROM zones ORDER BY id",null)){
        while(c.moveToNext())a.add(new Zone(c.getLong(0),c.getString(1),c.getDouble(2),c.getDouble(3)));}return a;}
    void deleteZone(long id){getWritableDatabase().delete("zones","id=?",new String[]{""+id});}
    boolean addZoneAtLastPoint(String name){
        SQLiteDatabase d=getWritableDatabase();long j=activeJourney(d);
        try(Cursor c=d.rawQuery("SELECT t,lat,lon,accuracy,speed FROM points WHERE journey=? ORDER BY t DESC LIMIT 1",new String[]{""+j})){
            if(!c.moveToFirst()||System.currentTimeMillis()-c.getLong(0)>30000||c.getDouble(3)>25||c.getDouble(4)<0||c.getDouble(4)>1.1)return false;
            ContentValues v=new ContentValues();v.put("name",name);v.put("lat",c.getDouble(1));v.put("lon",c.getDouble(2));d.insertOrThrow("zones",null,v);return true;
        }
    }
    String uid(long j){try(Cursor c=getReadableDatabase().rawQuery("SELECT uid FROM journeys WHERE id=?",new String[]{""+j})){return c.moveToFirst()?c.getString(0):"";}}
    JSONObject closure(long j){try(Cursor c=getReadableDatabase().rawQuery("SELECT closure FROM journeys WHERE id=?",new String[]{""+j})){
        if(c.moveToFirst()&&!c.isNull(0))return new JSONObject(c.getString(0));
    }catch(org.json.JSONException e){throw new IllegalStateException("Registro de cierre dañado",e);}return new JSONObject();}
    void saveClosure(long j,JSONObject o){
        ContentValues v=new ContentValues();v.put("closure",o.toString());getWritableDatabase().update("journeys",v,"id=?",new String[]{""+j});
    }
    Cursor observationEvents(long j){
        return getReadableDatabase().rawQuery("SELECT t,kind,trip FROM events WHERE journey=? ORDER BY t,id",new String[]{""+j});
    }
    int observationCount(long j){return (int)one(getReadableDatabase(),"SELECT COUNT(*) FROM events WHERE journey=? AND kind LIKE 'APP_%'",String.valueOf(j));}
    boolean next(){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        long j=activeJourney(d);if(j==0)return false;long t=System.currentTimeMillis();
        closePause(d,j,t);close(d,j,t,"DONE");open(d,j,t);d.setTransactionSuccessful();return true;
    }finally{d.endTransaction();}}
    boolean finish(boolean cancel){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
        long j=activeJourney(d);boolean ok=j!=0&&close(d,j,System.currentTimeMillis(),cancel?"CANCELLED":"DONE");d.setTransactionSuccessful();return ok;
    }finally{d.endTransaction();}}
    boolean addPoint(long t,double lat,double lon,double accuracy,double speed){
        SQLiteDatabase d=getWritableDatabase();long j=activeJourney(d);if(j==0)return false;
        if(t<one(d,"SELECT start FROM journeys WHERE id=?",String.valueOf(j)))return false;
        if(t<=one(d,"SELECT COALESCE(MAX(t),0) FROM points WHERE journey=?",String.valueOf(j)))return false;
        ContentValues v=new ContentValues();v.put("journey",j);v.put("t",t);v.put("lat",lat);v.put("lon",lon);v.put("accuracy",accuracy);v.put("speed",speed);
        d.insertOrThrow("points",null,v);return true;
    }
    Period journey(long j){try(Cursor c=getReadableDatabase().rawQuery("SELECT id,start,COALESCE(end,0) FROM journeys WHERE id=?",new String[]{""+j})){
        return c.moveToFirst()?new Period(c.getLong(0),j,c.getLong(1),c.getLong(2),""):null;}}
    List<Period> journeys(){List<Period> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,start,COALESCE(end,0) FROM journeys ORDER BY id DESC",null)){
        while(c.moveToNext())a.add(new Period(c.getLong(0),c.getLong(0),c.getLong(1),c.getLong(2),""));}return a;}
    List<Period> trips(long j){List<Period> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,journey,start,COALESCE(end,0),status FROM trips WHERE journey=? ORDER BY start,id",new String[]{""+j})){
        int number=0;while(c.moveToNext()){Period p=new Period(c.getLong(0),c.getLong(1),c.getLong(2),c.getLong(3),c.getString(4));if(!"CANCELLED".equals(p.state))p.number=++number;a.add(p);}}return a;}
    boolean split(long id,long boundary){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            try(Cursor c=d.rawQuery("SELECT journey,start,COALESCE(end,0),status FROM trips WHERE id=?",new String[]{""+id})){
                if(!c.moveToFirst())return false;long j=c.getLong(0),start=c.getLong(1),end=c.getLong(2);String state=c.getString(3);
                if("CANCELLED".equals(state)||boundary<=start||boundary>=(end==0?System.currentTimeMillis():end))return false;
                ContentValues first=new ContentValues();first.put("end",boundary);first.put("status","DONE");d.update("trips",first,"id=?",new String[]{""+id});
                ContentValues second=new ContentValues();second.put("journey",j);second.put("start",boundary);if(end!=0)second.put("end",end);second.put("status",state);
                long next=d.insertOrThrow("trips",null,second);event(d,j,System.currentTimeMillis(),"SPLIT",next);
                d.setTransactionSuccessful();return true;
            }
        }finally{d.endTransaction();}
    }
    boolean addHistoricalTrip(long j,long start,long end){
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{
            long js=one(d,"SELECT start FROM journeys WHERE id=?",String.valueOf(j));
            long je=one(d,"SELECT COALESCE(end,0) FROM journeys WHERE id=?",String.valueOf(j));
            if(js==0||start<js||end<=start||end>(je==0?System.currentTimeMillis():je))return false;
            long overlaps=one(d,"SELECT COUNT(*) FROM trips WHERE journey=? AND status!='CANCELLED' AND start<? AND (end IS NULL OR end>?)",String.valueOf(j),String.valueOf(end),String.valueOf(start));
            if(overlaps>0||one(d,"SELECT COUNT(*) FROM pauses WHERE journey=? AND start<? AND (end IS NULL OR end>?)",String.valueOf(j),String.valueOf(end),String.valueOf(start))>0)return false;
            ContentValues v=new ContentValues();v.put("journey",j);v.put("start",start);v.put("end",end);v.put("status","DONE");
            long id=d.insertOrThrow("trips",null,v);event(d,j,System.currentTimeMillis(),"ADD_HISTORICAL",id);d.setTransactionSuccessful();return true;
        }finally{d.endTransaction();}
    }
    Cursor points(long j,long start,long end){return getReadableDatabase().rawQuery("SELECT t,lat,lon,accuracy,speed FROM points WHERE journey=? AND t BETWEEN ? AND ? ORDER BY t,id",new String[]{""+j,""+start,""+end});}
    int pointCount(long j){return (int)one(getReadableDatabase(),"SELECT COUNT(*) FROM points WHERE journey=?",String.valueOf(j));}
    long lastPoint(long j){return one(getReadableDatabase(),"SELECT COALESCE(MAX(t),0) FROM points WHERE journey=?",String.valueOf(j));}
    TrackMath.Metrics metrics(Period p){TrackMath.Metrics m=new TrackMath.Metrics();long end=p.until();
        try(Cursor c=points(p.journey,p.start-TrackMath.MAX_GAP_MS,end+TrackMath.MAX_GAP_MS)){TrackMath.Point prev=null;
            while(c.moveToNext()){TrackMath.Point b=new TrackMath.Point(c.getLong(0),c.getDouble(1),c.getDouble(2),c.getDouble(3),c.getDouble(4));if(prev!=null)m.add(prev,b,p.start,end);prev=b;}}
        return m;
    }
}
