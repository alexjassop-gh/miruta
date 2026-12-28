package mx.alexjp.mirutamovil;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private RouteDb db;
    private LinearLayout root;
    private TextView status;
    private long selected,exportJourney;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean visible;
    private static final int LOCATION=10,NOTIFY=11,CSV=21,GPX=22,OBS=23;
    private static final int BG=Color.rgb(16,25,35), CARD=Color.rgb(26,42,57), MINT=Color.rgb(89,221,183), MUTED=Color.rgb(159,180,194);
    private final Runnable refresh=new Runnable(){public void run(){if(visible){updateStatus();handler.postDelayed(this,3000);}}};
    @Override public void onCreate(Bundle b){super.onCreate(b);db=new RouteDb(this);if(b!=null){selected=b.getLong("selected");exportJourney=b.getLong("export");}else selected=db.latestJourney();render();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putLong("selected",selected);b.putLong("export",exportJourney);}
    @Override protected void onResume(){super.onResume();visible=true;render();handler.removeCallbacks(refresh);handler.post(refresh);}
    @Override protected void onPause(){super.onPause();visible=false;handler.removeCallbacks(refresh);}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);db.close();super.onDestroy();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout column(LinearLayout parent){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);parent.addView(l,p);return l;}
    private LinearLayout row(LinearLayout parent){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);parent.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;}
    private void button(LinearLayout p,String label,int color,Runnable action,boolean wide){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(color==MINT?BG:Color.WHITE);b.setTypeface(null,Typeface.BOLD);b.setBackground(bg(color,14));b.setMinHeight(dp(52));b.setPadding(dp(12),dp(10),dp(12),dp(10));
        LinearLayout.LayoutParams lp=wide?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(3),dp(4),dp(3),dp(4));p.addView(b,lp);b.setOnClickListener(v->action.run());
    }
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(30),dp(20),dp(32));scroll.addView(root);setContentView(scroll);
        if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars());root.setPadding(dp(20)+a.left,dp(20)+a.top,dp(20)+a.right,dp(24)+a.bottom);return i;});
        root.addView(text("MiRuta Móvil",30,Color.WHITE,true));
        root.addView(text("0.2 · Calibración de viajes Uber / Waze",15,MUTED,false));
        LinearLayout box=column(root);box.setPadding(dp(16),dp(13),dp(16),dp(13));box.setBackground(bg(CARD,18));
        status=text("",16,Color.WHITE,true);box.addView(status);updateStatus();
        long active=db.activeJourney();
        if(!fine())button(root,"1. Permitir ubicación precisa",MINT,this::permissions,true);
        else if(!Settings.canDrawOverlays(this))button(root,"Permitir botón flotante",MINT,()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))),true);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            button(root,"Permitir notificación de GPS",CARD,()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY),true);
        boolean obs=UsageObserver.enabled(this),allowed=UsageObserver.allowed(this);
        button(root,obs?"Desactivar observación":"Activar observación Uber / Waze",obs?CARD:MINT,()->{
            if(obs){getSharedPreferences(UsageObserver.PREF,MODE_PRIVATE).edit().putBoolean(UsageObserver.ENABLED,false).apply();render();}
            else new AlertDialog.Builder(this).setTitle("Aprendizaje de viajes").setMessage("Registra solo la hora de cambios entre Uber, Waze y otras apps (sin identificar las demás). No lee pantallas, notificaciones ni mensajes. No inicia ni cierra viajes automáticamente.").setNegativeButton("Cancelar",null).setPositiveButton("Activar",(d,w)->{
                getSharedPreferences(UsageObserver.PREF,MODE_PRIVATE).edit().putBoolean(UsageObserver.ENABLED,true).apply();
                if(!UsageObserver.allowed(this))startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));else render();
            }).show();
        },true);
        if(obs&&!allowed)button(root,"Permitir acceso de uso de apps",MINT,()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)),true);
        root.addView(text(obs?(allowed?"Observación habilitada durante la jornada.":"Observación sin permiso: GPS y viajes manuales funcionan."):"Observación desactivada.",13,MUTED,false));
        if(!TrackerService.running){button(root,active==0?"Iniciar jornada y GPS":"Reanudar jornada y GPS",MINT,this::start,true);}
        if(active!=0){
            LinearLayout r=row(root);button(r,db.activeTrip()==0?"Iniciar viaje":"Siguiente viaje",MINT,()->trip(TrackerService.NEXT),false);button(r,"Cerrar viaje",CARD,()->trip(TrackerService.FINISH),false);
            button(root,"Finalizar jornada",CARD,()->new AlertDialog.Builder(this).setTitle("Finalizar jornada").setMessage("Cierra el viaje pendiente, detiene el GPS y conserva todo el historial.").setNegativeButton("Volver",null).setPositiveButton("Finalizar",(d,w)->stop()).show(),true);
        }
        TextView help=text("Botón flotante: toque corto inicia o cierra/inicia el siguiente viaje; pulsación larga cancela el actual; arrastrar cambia su posición. Úsalo únicamente con el auto detenido.",13,MUTED,false);help.setPadding(0,dp(8),0,dp(16));root.addView(help);
        if(selected==0)selected=db.latestJourney();
        root.addView(text("Historial",23,Color.WHITE,true));
        if(selected==0){root.addView(text("Aún no hay jornadas.",15,MUTED,false));return;}
        RouteDb.Period journey=db.journey(selected);if(journey==null){selected=db.latestJourney();return;}
        button(root,"Jornada "+selected+" · "+Exports.local(journey.start).substring(0,16)+"  ▾",CARD,this::selectJourney,true);
        TrackMath.Metrics m=db.metrics(journey);
        root.addView(text(String.format(Locale.US,"%.2f km · %s detenido (estimado) · %d puntos",m.meters/1000,duration(m.stoppedMs),db.pointCount(selected)),15,MINT,true));
        LinearLayout export=row(root);button(export,"CSV de viajes",CARD,()->export(CSV),false);button(export,"Ruta GPX",CARD,()->export(GPX),false);
        button(root,"Exportar calibración CSV · "+db.observationCount(selected)+" cambios",CARD,()->export(OBS),true);
        button(root,"Agregar viaje olvidado",CARD,()->historical(journey),true);
        button(root,"Actualizar historial",CARD,this::render,true);
        List<RouteDb.Period> trips=db.trips(selected);
        if(trips.isEmpty())root.addView(text("Todavía no se han marcado viajes. La ruta GPS se conserva.",15,MUTED,false));
        for(RouteDb.Period p:trips){
            LinearLayout card=column(root);card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(bg(CARD,14));
            boolean cancelled="CANCELLED".equals(p.state);
            card.addView(text(cancelled?"Cancelado":("Viaje "+p.number+("ACTIVE".equals(p.state)?" · EN CURSO":"")),18,cancelled?MUTED:Color.WHITE,true));
            card.addView(text(Exports.local(p.start)+" — "+(p.end==0?"en curso":Exports.local(p.end)),12,MUTED,false));
            TrackMath.Metrics tm=db.metrics(p);long total=Math.max(0,p.until()-p.start);
            card.addView(text(String.format(Locale.US,"%s  ·  %.2f km\nDetenido: %s  ·  Sin dato: %s",duration(total),tm.meters/1000,duration(tm.stoppedMs),duration(Math.max(0,total-tm.coveredMs))),14,Color.WHITE,false));
            if(!cancelled&&total>1000)button(card,"Dividir viaje por hora",BG,()->split(p),true);
        }
    }
    private void updateStatus(){
        if(status==null)return;long j=db.activeJourney();
        if(j==0){status.setText("○ Sin jornada activa");return;}
        int n=0;boolean active=false;for(RouteDb.Period p:db.trips(j)){if(p.number>0)n=p.number;if("ACTIVE".equals(p.state))active=true;}
        long last=db.lastPoint(j);String signal=last==0?"esperando GPS":System.currentTimeMillis()-last<30000?"GPS reciente":"sin señal reciente";
        status.setText((TrackerService.running?"● REGISTRANDO":"○ GPS PAUSADO")+"\n"+signal+" · "+db.pointCount(j)+" puntos\n"+(active?"Viaje "+n+" activo":n+" viajes · ninguno activo"));
    }
    private boolean fine(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private void permissions(){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION);}
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] grants){super.onRequestPermissionsResult(req,p,grants);render();if(req==LOCATION&&!fine())toast("Selecciona ubicación precisa para medir distancias.");}
    private void start(){
        if(!fine()){permissions();return;}
        if(!Settings.canDrawOverlays(this)){new AlertDialog.Builder(this).setTitle("Botón flotante").setMessage("Actívalo para registrar viajes desde Uber. También puedes usar MiRuta sin botón.").setNegativeButton("Solo GPS",(d,w)->launch()).setPositiveButton("Dar permiso",(d,w)->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())))).show();return;}
        launch();
    }
    private void launch(){selected=db.startJourney();try{startForegroundService(new Intent(this,TrackerService.class).setAction(TrackerService.START));}catch(RuntimeException e){toast("No se inició el GPS: reabre MiRuta e intenta otra vez.");}render();handler.postDelayed(()->{if(visible)render();},1000);}
    private void trip(String action){
        if(TrackerService.running){startService(new Intent(this,TrackerService.class).setAction(action));handler.postDelayed(()->{if(visible)render();},250);}
        else{if(TrackerService.NEXT.equals(action))db.next();else db.finish(false);render();}
    }
    private void stop(){if(TrackerService.running)startService(new Intent(this,TrackerService.class).setAction(TrackerService.STOP));else db.endJourney();handler.postDelayed(()->{if(visible)render();},300);}
    private void selectJourney(){List<RouteDb.Period> a=db.journeys();String[] names=new String[a.size()];for(int i=0;i<a.size();i++){RouteDb.Period p=a.get(i);names[i]="Jornada "+p.id+" — "+Exports.local(p.start)+(p.end==0?" · activa":"");}
        new AlertDialog.Builder(this).setTitle("Jornadas guardadas").setItems(names,(d,w)->{selected=a.get(w).id;render();}).show();}
    private void split(RouteDb.Period p){
        final EditText e=new EditText(this);e.setSingleLine(true);e.setText(Exports.local(p.start+(p.until()-p.start)/2));
        e.setInputType(android.text.InputType.TYPE_CLASS_DATETIME);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Dividir un viaje").setMessage("Indica cuándo terminó un viaje y comenzó el siguiente, con fecha y hora local. La ruta GPS no cambia.\nFormato: AAAA-MM-DD HH:MM:SS").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Dividir",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US);f.setLenient(false);String input=e.getText().toString();java.text.ParsePosition pos=new java.text.ParsePosition(0);Date date=f.parse(input,pos);
                if(date==null||pos.getIndex()!=input.length()||!db.split(p.id,date.getTime())){e.setError("La hora debe estar dentro del viaje");return;}dialog.dismiss();render();
            }catch(Exception ex){e.setError("Fecha u hora inválida");}
        }));dialog.show();
    }
    private void historical(RouteDb.Period j){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(4),dp(20),0);
        EditText start=new EditText(this),end=new EditText(this);
        start.setSingleLine(true);end.setSingleLine(true);start.setText(Exports.local(j.start));end.setText(Exports.local(j.until()));
        form.addView(text("Inicio (AAAA-MM-DD HH:MM:SS)",14,Color.WHITE,false));form.addView(start);
        form.addView(text("Fin (AAAA-MM-DD HH:MM:SS)",14,Color.WHITE,false));form.addView(end);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Agregar viaje olvidado").setMessage("Debe estar dentro de esta jornada y no traslaparse con otro viaje.").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{long a=parseTime(start.getText().toString()),b=parseTime(end.getText().toString());
                if(!db.addHistoricalTrip(j.id,a,b)){end.setError("Revisa horas y viajes existentes");return;}d.dismiss();render();
            }catch(Exception ex){end.setError("Usa fecha y hora completas");}
        }));d.show();
    }
    private long parseTime(String input)throws Exception{
        SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US);f.setLenient(false);
        java.text.ParsePosition pos=new java.text.ParsePosition(0);Date date=f.parse(input,pos);
        if(date==null||pos.getIndex()!=input.length())throw new IllegalArgumentException();return date.getTime();
    }
    private void export(int request){
        exportJourney=selected;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(request==GPX?"application/gpx+xml":"text/csv");
        i.putExtra(Intent.EXTRA_TITLE,"MiRuta-jornada-"+selected+(request==CSV?"-viajes.csv":request==OBS?"-calibracion.csv":".gpx"));startActivityForResult(i,request);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||exportJourney==0||(request!=CSV&&request!=GPX&&request!=OBS))return;
        final long j=exportJourney;final Uri uri=data.getData();final Context context=getApplicationContext();
        new Thread(()->{try(RouteDb e=new RouteDb(context);OutputStream out=context.getContentResolver().openOutputStream(uri);PrintWriter w=new PrintWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8))){
            if(request==CSV)Exports.csv(e,j,w);else if(request==OBS)Exports.observation(e,j,w);else Exports.gpx(e,j,w);w.flush();if(w.checkError())throw new IOException("Error de escritura");runOnUiThread(()->toast("Archivo exportado."));
        }catch(Exception e){runOnUiThread(()->toast("No se pudo exportar."));}}).start();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    static String duration(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d:%02d",s/3600,(s/60)%60,s%60);}
}
