package mx.alexjp.mirutamovil;
import java.time.*;
public class JourneyMathTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args){
        long early=ZonedDateTime.of(2026,12,28,3,59,59,0,JourneyMath.ZONE).toInstant().toEpochMilli();
        check(JourneyMath.operationalDate(early).equals("2026-12-27"),"before cutoff");
        check(JourneyMath.operationalDate(early+1000).equals("2026-12-28"),"at cutoff");
        check(Math.abs(JourneyMath.efficiency(8.7)-11.49425287)<0.0001,"fuel economy");
        check(Math.abs(JourneyMath.liters(81.3,8.7)-7.0731)<0.0001,"fuel liters");
        check(Math.abs(JourneyMath.perHour(580.48,217)-160.50)<0.01,"gross per hour");
        check(Double.isNaN(JourneyMath.perKm(10,0)),"invalid division");
        PauseLogic p=new PauseLogic();
        long t=1000;
        check(p.update(t,1,true,false,false,true)==0,"first arrival");
        for(long x=t+2000;x<t+180000;x+=2000)check(p.update(x,1,true,false,false,true)==0,"dwell");
        check(p.update(t+180000,1,true,false,false,true)==t,"pause starts at arrival");
        p.update(t+182000,1,true,false,true,true);
        p.manualResume(1);
        for(long x=t+184000;x<t+500000;x+=2000)check(p.update(x,1,true,false,false,true)==0,"manual override until exit");
        p.update(t+500000,0,false,false,false,true);
        for(long x=t+502000;x<t+700000;x+=2000)check(p.update(x,1,true,true,false,true)==0,"never pause active ride");
        p.reset();p.update(t,1,true,false,false,true);
        check(p.update(t+200000,1,true,false,false,true)==0,"gap does not imply pause");
        System.out.println("PASS: business day, Vento math, zone dwell, manual override, active ride and GPS gaps");
    }
}
