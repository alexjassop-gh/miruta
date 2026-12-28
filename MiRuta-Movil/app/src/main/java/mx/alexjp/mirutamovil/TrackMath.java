package mx.alexjp.mirutamovil;

/** Pure Java: conservative metrics for real GPS segments. */
final class TrackMath {
    static final long MAX_GAP_MS = 30_000L;
    static final double MAX_ACCURACY_M = 50;
    static final double STOP_MPS = 1.1;
    static class Point {
        final long time; final double lat, lon, acc, speed;
        Point(long t,double a,double o,double accuracy,double s){time=t;lat=a;lon=o;acc=accuracy;speed=s;}
    }
    static class Metrics {
        double meters; long stoppedMs,movingMs,coveredMs;
        void add(Point a,Point b,long start,long end){
            long dt=b.time-a.time;
            if(dt<=0||dt>MAX_GAP_MS||a.acc>MAX_ACCURACY_M||b.acc>MAX_ACCURACY_M)return;
            long overlap=Math.min(b.time,end)-Math.max(a.time,start);
            if(overlap<=0)return;
            double distance=distance(a.lat,a.lon,b.lat,b.lon), s=distance/(dt/1000.0);
            if(!Double.isFinite(s)||s>65)return; // reject physically implausible jumps
            boolean stationary=(a.speed>=0&&b.speed>=0)? Math.max(a.speed,b.speed)<STOP_MPS :
                distance<Math.max(6,Math.min(12,(a.acc+b.acc)/2)) && s<STOP_MPS;
            coveredMs+=overlap;
            if(stationary)stoppedMs+=overlap;
            else{movingMs+=overlap;meters+=distance*overlap/dt;}
        }
    }
    static double distance(double a,double o,double b,double p){
        double x=Math.toRadians(b-a),y=Math.toRadians(p-o);
        double h=Math.pow(Math.sin(x/2),2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(b))*Math.pow(Math.sin(y/2),2);
        return 6371000*2*Math.asin(Math.sqrt(Math.min(1,Math.max(0,h))));
    }
}
