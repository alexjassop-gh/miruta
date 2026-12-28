package mx.alexjp.mirutamovil;

/** Conservative hints only. No navigation or trip state is modified automatically. */
final class TripObservation {
    enum App { UBER, WAZE, OTHER }
    enum Hint { NONE, START, END }
    private App last=App.OTHER;
    private long wazeSince=0;
    private boolean knownUber=false, sawPickupReturn=false;
    private Hint hint=Hint.NONE;
    private long hintAt=0;
    private static final long MIN_WAZE=30_000, EXPIRE=90_000;

    Hint transition(App next,long time,boolean active){
        if(next==last)return current(time);
        App previous=last;last=next;
        if(next==App.WAZE && previous==App.UBER){
            wazeSince=time;
            if(!active && sawPickupReturn){set(Hint.START,time);sawPickupReturn=false;}
        }else if(next==App.WAZE){wazeSince=0;}
        if(next==App.UBER){
            if(previous==App.WAZE && wazeSince!=0 && time-wazeSince>=MIN_WAZE){
                if(active)set(Hint.END,time);
                else if(knownUber)sawPickupReturn=true;
            }
            knownUber=true;wazeSince=0;
        }
        // An unrelated foreground app interrupts the sequence; an existing cue expires.
        if(next==App.OTHER){knownUber=false;sawPickupReturn=false;wazeSince=0;}
        return current(time);
    }
    private void set(Hint h,long time){hint=h;hintAt=time;}
    Hint current(long time){if(hint!=Hint.NONE && (time<hintAt||time-hintAt>EXPIRE))hint=Hint.NONE;return hint;}
    void manual(){hint=Hint.NONE;sawPickupReturn=false;}
    void reset(){last=App.OTHER;knownUber=false;wazeSince=0;manual();}
}
