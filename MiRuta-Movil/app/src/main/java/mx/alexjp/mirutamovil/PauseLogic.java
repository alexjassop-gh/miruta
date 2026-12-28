package mx.alexjp.mirutamovil;

/** User-defined local zones. Pause only stationary, never a trip, never infer a traffic light. */
final class PauseLogic {
    static final double ENTER_M=75, EXIT_M=120;
    static final long DWELL_MS=180_000, MAX_GAP_MS=30_000;
    private long candidate, since, last, suppressed;
    void manualResume(long zone){suppressed=zone;candidate=0;since=0;last=0;}
    void reset(){candidate=since=last=suppressed=0;}
    long update(long time,long nearby,boolean stationary,boolean activeTrip,boolean paused,boolean valid){
        if(!valid)return 0;
        if(nearby!=suppressed)suppressed=0;
        if(activeTrip||paused||nearby==0||nearby==suppressed||!stationary){
            candidate=nearby;since=0;last=time;return 0;
        }
        if(candidate!=nearby||since==0||time-last>MAX_GAP_MS||time<last){candidate=nearby;since=time;}
        last=time;
        return time-since>=DWELL_MS?since:0;
    }
}
