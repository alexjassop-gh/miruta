package mx.alexjp.mirutamovil;
import org.json.*;

/** Only calculate from explicit user inputs. Missing is never treated as zero. */
final class FinanceMath {
    private static double get(JSONObject o,String k){return o.optDouble(k,Double.NaN);}
    private static void set(JSONObject o,String k,double v)throws JSONException{o.put(k,Double.isFinite(v)?v:JSONObject.NULL);}
    static JSONObject calculate(JSONObject c)throws JSONException{
        JSONObject o=new JSONObject();
        double km=get(c,"kmd"),minutes=get(c,"vento_minutes"),cons=get(c,"consumption_l_100km"),price=get(c,"fuel_price_mxn");
        double u=get(c,"uber_mxn"),d=get(c,"didi_mxn"),p=get(c,"private_mxn"),tips=get(c,"extra_tips_mxn");
        double gross=u+d+p+tips,liters=JourneyMath.liters(km,cons),cost=liters*price,net=gross-cost;
        set(o,"gross_mxn",gross);set(o,"km_per_l",JourneyMath.efficiency(cons));set(o,"liters_estimated",liters);
        set(o,"fuel_cost_mxn",cost);set(o,"net_after_fuel_mxn",net);
        set(o,"gross_per_hour_mxn",JourneyMath.perHour(gross,minutes));set(o,"net_per_hour_mxn",JourneyMath.perHour(net,minutes));
        set(o,"gross_per_kmd_mxn",JourneyMath.perKm(gross,km));set(o,"net_per_kmd_mxn",JourneyMath.perKm(net,km));
        return o;
    }
}
