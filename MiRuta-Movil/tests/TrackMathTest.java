package mx.alexjp.mirutamovil;
public class TrackMathTest {
    static void check(boolean x,String m){if(!x)throw new AssertionError(m);}
    public static void main(String[] args){
        TrackMath.Metrics m=new TrackMath.Metrics();
        TrackMath.Point a=new TrackMath.Point(0,25.5,-103.4,5,0);
        TrackMath.Point b=new TrackMath.Point(2000,25.5,-103.4,5,0);
        m.add(a,b,0,2000);
        check(m.stoppedMs==2000,"stop");check(m.meters==0,"stationary distance");
        TrackMath.Point c=new TrackMath.Point(12000,25.5005,-103.4,5,5);
        m.add(b,c,2000,12000);check(m.movingMs==10000,"moving");check(m.meters>50&&m.meters<60,"GPS distance");
        m.add(c,new TrackMath.Point(90000,25.501,-103.4,5,0),12000,90000);check(m.coveredMs==12000,"gap not stationary");
        TrackMath.Metrics split=new TrackMath.Metrics();split.add(b,c,7000,12000);check(split.movingMs==5000,"split duration");
        check(Math.abs(split.meters-m.meters/2)<.01,"split length");
        System.out.println("PASS: stationary, motion, distance, GPS gap and retroactive split");
    }
}
