package mx.alexjp.mirutamovil;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

/** Only labels for Waze/Uber/other; no images, content, names or addresses. */
final class UsageObserver {
    static final String PREF="observation", ENABLED="enabled";
    static boolean enabled(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getBoolean(ENABLED,false);}
    static boolean allowed(Context c){
        try {
            AppOpsManager a=c.getSystemService(AppOpsManager.class);
            return a!=null && a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;
        } catch(RuntimeException e){return false;}
    }
    private final Context c;
    private long cursor=0,candidateSince=0;
    private TripObservation.App stable=TripObservation.App.OTHER,candidate=TripObservation.App.OTHER;
    UsageObserver(Context c){this.c=c;}
    void reset(long now){cursor=now-1;stable=candidate=TripObservation.App.OTHER;candidateSince=now;}
    interface Listener {void change(TripObservation.App app,long t);}
    void poll(long now,Listener listener){
        if(cursor==0||now<cursor||now-cursor>120_000){reset(now);return;}
        UsageStatsManager m=c.getSystemService(UsageStatsManager.class);
        if(m==null)return;
        UsageEvents es=m.queryEvents(cursor,now+1);
        if(es==null)return;
        UsageEvents.Event e=new UsageEvents.Event();
        while(es.hasNextEvent()){
            es.getNextEvent(e);
            // ACTIVITY_RESUMED == legacy MOVE_TO_FOREGROUND (1), starting at API 21.
            if(e.getEventType()!=1||e.getTimeStamp()<cursor)continue;
            String p=e.getPackageName();
            TripObservation.App next="com.waze".equals(p)?TripObservation.App.WAZE:
                "com.ubercab.driver".equals(p)?TripObservation.App.UBER:TripObservation.App.OTHER;
            if(next!=candidate){candidate=next;candidateSince=e.getTimeStamp();}
        }
        cursor=now+1;
        if(candidate!=stable&&now-candidateSince>=4000){stable=candidate;listener.change(stable,candidateSince);}
    }
}
