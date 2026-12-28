package mx.alexjp.mirutamovil;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

/** Read only app transition labels, no content. Overlap queries for delayed Android events. */
final class UsageObserver {
    static final String PREF="observation", ENABLED="enabled";
    static boolean enabled(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).getBoolean(ENABLED,false);}
    static boolean allowed(Context c){
        try{AppOpsManager a=c.getSystemService(AppOpsManager.class);return a!=null&&a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,Process.myUid(),c.getPackageName())==AppOpsManager.MODE_ALLOWED;}
        catch(RuntimeException e){return false;}
    }
    private final Context c;
    private long floor,latest,candidateSince;
    private TripObservation.App stable=TripObservation.App.OTHER,candidate=TripObservation.App.OTHER;
    UsageObserver(Context c){this.c=c;}
    void reset(long now){floor=now-60_000;latest=0;stable=candidate=TripObservation.App.OTHER;candidateSince=now;}
    interface Listener{void change(TripObservation.App app,long t);}
    int poll(long now,Listener listener){
        if(floor==0||now<latest){reset(now);}
        UsageStatsManager m=c.getSystemService(UsageStatsManager.class);
        if(m==null)return -1;
        UsageEvents es=m.queryEvents(Math.max(floor,now-120_000),now+1);
        if(es==null)return -1;
        UsageEvents.Event e=new UsageEvents.Event();int count=0;
        long newest=latest;
        while(es.hasNextEvent()){
            es.getNextEvent(e);
            long t=e.getTimeStamp();
            if(e.getEventType()!=1||t<floor)continue;
            count++;
            if(t<=newest)continue;
            String p=e.getPackageName();
            TripObservation.App next="com.waze".equals(p)?TripObservation.App.WAZE:
                "com.ubercab.driver".equals(p)?TripObservation.App.UBER:TripObservation.App.OTHER;
            if(next!=candidate){candidate=next;candidateSince=t;}
            newest=t;
        }
        latest=newest;
        if(candidate!=stable&&now-candidateSince>=4000){stable=candidate;listener.change(stable,candidateSince);}
        return count;
    }
}
