package mx.alexjp.mirutamovil;
import static mx.alexjp.mirutamovil.TripObservation.App.*;
import static mx.alexjp.mirutamovil.TripObservation.Hint.*;
public class TripObservationTest {
    static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        TripObservation t=new TripObservation();
        eq(t.transition(UBER,1000,false),NONE);
        eq(t.transition(WAZE,2000,false),NONE);
        eq(t.transition(UBER,40000,false),NONE);
        eq(t.transition(WAZE,56000,false),START);
        t.manual();eq(t.current(57000),NONE);
        t.transition(UBER,60000,true);t.transition(WAZE,65000,true);
        eq(t.transition(UBER,100000,true),END);
        eq(t.current(200000),NONE);
        t.reset();t.transition(UBER,300000,false);t.transition(WAZE,300500,false);
        t.transition(UBER,301000,false);eq(t.transition(WAZE,302000,false),NONE);
        t.reset();t.transition(UBER,400000,false);t.transition(WAZE,401000,false);
        t.transition(OTHER,450000,false);t.transition(UBER,500000,false);
        eq(t.transition(WAZE,510000,false),NONE);
        System.out.println("TripObservationTest OK");
    }
}
