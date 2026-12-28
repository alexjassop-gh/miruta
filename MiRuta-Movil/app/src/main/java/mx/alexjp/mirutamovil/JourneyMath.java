package mx.alexjp.mirutamovil;
import java.time.*;

/** Pure calculation, no API or network. */
final class JourneyMath {
    static final ZoneId ZONE=ZoneId.of("America/Mexico_City");
    static String operationalDate(long millis){
        ZonedDateTime z=Instant.ofEpochMilli(millis).atZone(ZONE);
        return (z.getHour()<4?z.toLocalDate().minusDays(1):z.toLocalDate()).toString();
    }
    static double efficiency(double consumption){return consumption>0?100/consumption:Double.NaN;}
    static double liters(double km,double consumption){return km>=0&&consumption>0?km*consumption/100:Double.NaN;}
    static double perHour(double money,double minutes){return minutes>0?money*60/minutes:Double.NaN;}
    static double perKm(double money,double km){return km>0?money/km:Double.NaN;}
}
