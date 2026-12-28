package mx.alexjp.mirutamovil;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;
import android.widget.Toast;

public class TrackerService extends Service implements LocationListener {
    static final String START="start",NEXT="next",FINISH="finish",CANCEL="cancel",STOP="stop",PAUSE="pause",RESUME="resume";
    static volatile boolean running=false;
    private RouteDb db;
    private LocationManager lm;
    private WindowManager wm;
    private TextView bubble;
    private WindowManager.LayoutParams params;
    private Handler handler;
    private boolean subscribed=false,observing=false;
    private UsageObserver observer;
    private final PauseLogic pauseLogic=new PauseLogic();
    private long lastDiagnostic, zoneScan, zoneId, outsideSince;
    private java.util.List<RouteDb.Zone> zones=java.util.Collections.emptyList();
    private final TripObservation logic=new TripObservation();
    private TripObservation.Hint hint=TripObservation.Hint.NONE;
    private final Runnable observeTick=new Runnable(){public void run(){
        if(!running)return;
        long now=System.currentTimeMillis();
        boolean ok=UsageObserver.enabled(TrackerService.this)&&UsageObserver.allowed(TrackerService.this);
        if(ok&&!observing){observer.reset(now);logic.reset();hint=TripObservation.Hint.NONE;db.observe(now,"OBS_ENABLED");lastDiagnostic=0;}
        if(ok)try{
            int events=observer.poll(now,(app,t)->{
                db.observe(t,"APP_"+app.name());
                TripObservation.Hint old=hint;
                hint=db.paused()?TripObservation.Hint.NONE:logic.transition(app,t,db.activeTrip()!=0);
                if(hint!=old&&hint!=TripObservation.Hint.NONE)db.observe(t,"HINT_"+hint.name());
                updateUi();
            });
            hint=logic.current(now);
            if(now-lastDiagnostic>=180_000){db.observe(now,events<0?"OBS_UNAVAILABLE":events==0?"OBS_EMPTY":"OBS_EVENTS_VISIBLE");lastDiagnostic=now;}
        }catch(RuntimeException ignored){logic.reset();hint=TripObservation.Hint.NONE;observer.reset(now);if(now-lastDiagnostic>=180_000){db.observe(now,"OBS_ERROR");lastDiagnostic=now;}}
        else if(observing){db.observe(now,"OBS_DISABLED");logic.reset();hint=TripObservation.Hint.NONE;updateUi();}
        else if(UsageObserver.enabled(TrackerService.this)&&now-lastDiagnostic>=180_000){db.observe(now,"OBS_PERMISSION_MISSING");lastDiagnostic=now;}
        observing=ok;
        handler.postDelayed(this,2500);
    }};
    private final Runnable refresh=new Runnable(){public void run(){if(running){updateUi();handler.postDelayed(this,5000);}}};
    @Override public void onCreate(){
        super.onCreate();db=new RouteDb(this);handler=new Handler(Looper.getMainLooper());
        lm=getSystemService(LocationManager.class);wm=getSystemService(WindowManager.class);observer=new UsageObserver(this);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("track","Registro GPS de MiRuta",NotificationManager.IMPORTANCE_LOW));
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        String action=i==null?START:i.getAction();
        if(STOP.equals(action)){db.endJourney();stopSelf();return START_NOT_STICKY;}
        if(!running){
            if(db.activeJourney()==0||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){stopSelf();return START_NOT_STICKY;}
            try{
                if(Build.VERSION.SDK_INT>=29)startForeground(10,notification("Iniciando GPS"),ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
                else startForeground(10,notification("Iniciando GPS"));
            }catch(RuntimeException e){stopSelf();return START_NOT_STICKY;}
            running=true;subscribe();showBubble();handler.post(refresh);handler.post(observeTick);
        }
        if(NEXT.equals(action))change(NEXT);
        else if(FINISH.equals(action))change(FINISH);
        else if(CANCEL.equals(action))change(CANCEL);
        else if(PAUSE.equals(action))changePause(true);
        else if(RESUME.equals(action))changePause(false);
        showBubble();updateUi();return START_STICKY;
    }
    private void subscribe(){
        if(subscribed)return;
        try{lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,2000,0,this,Looper.getMainLooper());subscribed=true;}
        catch(RuntimeException e){Toast.makeText(this,"GPS no disponible. Revisa ubicación.",Toast.LENGTH_LONG).show();}
    }
    @Override public void onLocationChanged(Location l){
        if(!running||!l.hasAccuracy()||l.getAccuracy()>TrackMath.MAX_ACCURACY_M)return;
        long t=l.getTime();if(Math.abs(System.currentTimeMillis()-t)>60000)return;
        long age=SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos();if(age<0||age>30_000_000_000L)return;
        try{
            if(db.addPoint(t,l.getLatitude(),l.getLongitude(),l.getAccuracy(),l.hasSpeed()?l.getSpeed():-1))checkZones(l,t);
        }
        catch(RuntimeException e){Toast.makeText(this,"Error guardando GPS. Revisa almacenamiento.",Toast.LENGTH_LONG).show();stopSelf();}
    }
    private void checkZones(Location l,long t){
        if(l.getAccuracy()>25)return;
        if(t-zoneScan>15_000||zoneScan==0){zones=db.zones();zoneScan=t;}
        long near=0;double best=Double.MAX_VALUE;
        for(RouteDb.Zone z:zones){
            double d=TrackMath.distance(z.lat,z.lon,l.getLatitude(),l.getLongitude());
            if(d<(z.id==zoneId?PauseLogic.EXIT_M:PauseLogic.ENTER_M)&&d<best){near=z.id;best=d;}
        }
        zoneId=near;
        String reason=db.activePauseReason();
        if("ZONE".equals(reason)){
            if(near!=0){outsideSince=0;}
            else if(outsideSince==0)outsideSince=t;
            else if(t-outsideSince>=15_000){db.resume();outsideSince=0;pauseLogic.reset();updateUi();}
        }else{outsideSince=0;}
        long from=pauseLogic.update(t,near,l.hasSpeed()&&l.getSpeed()<1.1,db.activeTrip()!=0,db.paused(),true);
        if(from>0&&db.pause(from,"ZONE")){logic.reset();hint=TripObservation.Hint.NONE;updateUi();}
    }
    private void changePause(boolean pause){
        boolean ok=pause?db.pause(System.currentTimeMillis(),"MANUAL"):db.resume();
        if(ok){logic.reset();hint=TripObservation.Hint.NONE;if(!pause)pauseLogic.manualResume(zoneId);}
        else if(pause)Toast.makeText(this,"Cierra el viaje antes de pausar la jornada",Toast.LENGTH_LONG).show();
        updateUi();
    }
    @Override public void onProviderEnabled(String p){updateUi();}
    @Override public void onProviderDisabled(String p){updateUi();}
    @Override public void onStatusChanged(String p,int status,Bundle extras){}
    private void change(String action){
        boolean ok=NEXT.equals(action)?db.next():db.finish(CANCEL.equals(action));
        if(ok){pauseLogic.manualResume(zoneId);logic.manual();hint=TripObservation.Hint.NONE;try{Vibrator v=getSystemService(Vibrator.class);if(v!=null)v.vibrate(VibrationEffect.createOneShot(CANCEL.equals(action)?180:50,VibrationEffect.DEFAULT_AMPLITUDE));}catch(Exception ignored){}
            if(CANCEL.equals(action))Toast.makeText(this,"Viaje cancelado · GPS conservado",Toast.LENGTH_SHORT).show();}
        updateUi();
    }
    private PendingIntent pi(String action,int code){
        return PendingIntent.getService(this,code,new Intent(this,TrackerService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notification(String message){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,"track").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("MiRuta · "+message).setContentText("GPS guardado localmente")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_next,"Siguiente viaje",pi(NEXT,1))
            .addAction(android.R.drawable.ic_media_pause,"Cerrar viaje",pi(FINISH,2))
            .addAction(android.R.drawable.ic_media_pause,db.paused()?"Reanudar":"Pausa",pi(db.paused()?RESUME:PAUSE,3)).build();
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private void showBubble(){
        if(bubble!=null||!Settings.canDrawOverlays(this))return;
        bubble=new TextView(this);bubble.setGravity(Gravity.CENTER);bubble.setTextSize(13);
        bubble.setTextColor(Color.WHITE);bubble.setTypeface(null,android.graphics.Typeface.BOLD);
        bubble.setContentDescription("MiRuta: tocar inicia o cambia viaje, mantener cancela, arrastrar mueve");
        params=new WindowManager.LayoutParams(dp(68),dp(68),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.LEFT;
        android.content.SharedPreferences prefs=getSharedPreferences("bubble",MODE_PRIVATE);
        params.x=prefs.getInt("x",getResources().getDisplayMetrics().widthPixels-dp(76));
        params.y=prefs.getInt("y",dp(240));clamp();
        bubble.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy;int ox,oy;boolean drag,fired;
            final Runnable hold=()->{if(!drag){fired=true;change(CANCEL);}};
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:sx=e.getRawX();sy=e.getRawY();ox=params.x;oy=params.y;drag=false;fired=false;handler.postDelayed(hold,700);return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-sx,dy=e.getRawY()-sy;
                        if(Math.hypot(dx,dy)>dp(9)){drag=true;handler.removeCallbacks(hold);}
                        if(drag&&!fired){params.x=ox+(int)dx;params.y=oy+(int)dy;clamp();try{wm.updateViewLayout(bubble,params);}catch(RuntimeException ignored){}}return true;
                    case MotionEvent.ACTION_UP:handler.removeCallbacks(hold);
                        if(drag){prefs.edit().putInt("x",params.x).putInt("y",params.y).apply();}
                        else if(!fired){v.performClick();change(NEXT);}return true;
                    case MotionEvent.ACTION_CANCEL:handler.removeCallbacks(hold);return true;
                }return false;
            }});
        try{wm.addView(bubble,params);}catch(RuntimeException e){bubble=null;}
    }
    private void clamp(){android.util.DisplayMetrics m=getResources().getDisplayMetrics();params.x=Math.max(0,Math.min(m.widthPixels-dp(68),params.x));params.y=Math.max(0,Math.min(m.heightPixels-dp(100),params.y));}
    private void updateUi(){
        if(!running)return;long j=db.activeJourney();if(j==0)return;
        int count=0;boolean active=false;for(RouteDb.Period p:db.trips(j)){if(p.number>0)count=p.number;if("ACTIVE".equals(p.state))active=true;}
        boolean gps=System.currentTimeMillis()-db.lastPoint(j)<30000;
        boolean paused=db.paused();String caption=paused?"Pausa personal":active?"Viaje "+count:count+" viajes";
        if(bubble!=null){
            bubble.setText((paused?"II":active?"V"+count:"+"+(count+1))+"\n"+(!gps?"SIN GPS":paused?"PAUSA":hint==TripObservation.Hint.END?"¿FIN?":hint==TripObservation.Hint.START?"¿INICIO?":"GPS"));
            GradientDrawable shape=new GradientDrawable();shape.setColor(Color.parseColor(paused?"#535366":hint==TripObservation.Hint.END?"#92530B":hint==TripObservation.Hint.START?"#1259B7":active?"#176D55":"#263A50"));shape.setCornerRadius(dp(24));shape.setStroke(dp(2),Color.parseColor(gps?"#59DDB7":"#F4B96F"));bubble.setBackground(shape);
        }
        getSystemService(NotificationManager.class).notify(10,notification(caption+(gps?" · GPS":" · sin señal reciente")+(hint==TripObservation.Hint.END?" · posible llegada":hint==TripObservation.Hint.START?" · posible inicio":"")));
    }
    @Override public void onDestroy(){
        running=false;if(handler!=null)handler.removeCallbacksAndMessages(null);
        if(lm!=null)lm.removeUpdates(this);if(bubble!=null)try{wm.removeView(bubble);}catch(RuntimeException ignored){}
        if(db!=null)db.close();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
