package lk.aurevix.easybilling;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.graphics.*;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.Layout;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.*;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PageRange;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PrintManager;
import android.provider.Settings;
import android.util.Base64;
import android.view.InputDevice;
import android.webkit.*;
import android.widget.FrameLayout;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class MainActivity extends Activity {
    private WebView web;
    private SQLiteDatabase db;
    private FrameLayout root;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private int pickerId=-1; private String pickerKind; private JSONObject pickerArgs;
    private int bluetoothId=-1, cameraId=-1; private JSONObject bluetoothArgs; private String bluetoothKind;
    private final ArrayList<WebView> printViews=new ArrayList<>();
    private static final int PICK=501, BT=502, CAMERA_PERMISSION=503;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        db=openOrCreateDatabase("pos.sqlite",MODE_PRIVATE,null);
        db.execSQL("CREATE TABLE IF NOT EXISTS kv(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
        root=new FrameLayout(this); web=new WebView(this); root.addView(web); setContentView(root);
        WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setAllowFileAccessFromFileURLs(false); s.setAllowUniversalAccessFromFileURLs(false); s.setBlockNetworkLoads(true); s.setBuiltInZoomControls(false); s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;} });
        web.addJavascriptInterface(new Bridge(),"AndroidPOS");
        web.loadUrl("file:///android_asset/index.html");
    }
    private static String result(boolean ok,Object v){try{return new JSONObject().put("ok",ok).put(ok?"value":"error",v==null?JSONObject.NULL:v).toString();}catch(Exception e){return "{\"ok\":false,\"error\":\"Serialization error\"}";}}
    private synchronized JSONObject dumpDb() throws Exception {JSONObject out=new JSONObject();try(Cursor c=db.rawQuery("SELECT k,v FROM kv",null)){while(c.moveToNext())out.put(c.getString(0),new JSONTokener(c.getString(1)).nextValue());}return out;}
    private synchronized void writeDb(JSONObject values,boolean replace,boolean encoded) throws Exception {db.beginTransaction();try{if(replace)db.delete("kv",null,null);Iterator<String> keys=values.keys();while(keys.hasNext()){String key=keys.next();Object value=values.get(key);String text=encoded?values.getString(key):(value instanceof String?JSONObject.quote((String)value):String.valueOf(value));new JSONTokener(text).nextValue();ContentValues cv=new ContentValues();cv.put("k",key);cv.put("v",text);db.insertWithOnConflict("kv",null,cv,SQLiteDatabase.CONFLICT_REPLACE);}db.setTransactionSuccessful();}finally{db.endTransaction();}}
    public class Bridge {
        @JavascriptInterface public String get(String key){try{ synchronized(MainActivity.this){try(Cursor c=db.rawQuery("SELECT v FROM kv WHERE k=?",new String[]{key})){return result(true,c.moveToFirst()?c.getString(0):"null");}}}catch(Exception e){return result(false,e.getMessage());}}
        @JavascriptInterface public String write(String values){try{writeDb(new JSONObject(values),false,true);return result(true,true);}catch(Exception e){return result(false,e.getMessage());}}
        @JavascriptInterface public String dump(){try{return result(true,dumpDb().toString());}catch(Exception e){return result(false,e.getMessage());}}
        @JavascriptInterface public String restore(String values){try{JSONObject old=dumpDb();try(FileOutputStream out=openFileOutput("pre-restore-"+System.currentTimeMillis()+".json",MODE_PRIVATE)){out.write(old.toString().getBytes(StandardCharsets.UTF_8));}writeDb(new JSONObject(values),true,false);return result(true,true);}catch(Exception e){return result(false,e.getMessage());}}
        @JavascriptInterface public String verifyVendor(String password){try{PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),BuildConfig.DEVELOPER_SALT.getBytes(StandardCharsets.UTF_8),210000,256);byte[] b=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();StringBuilder h=new StringBuilder();for(byte v:b)h.append(String.format(Locale.ROOT,"%02x",v&255));return result(true,MessageDigest.isEqual(h.toString().getBytes(StandardCharsets.UTF_8),BuildConfig.DEVELOPER_HASH.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){return result(false,"Developer verification failed");}}
        @JavascriptInterface public String uuid(){return result(true,UUID.randomUUID().toString());}
        @JavascriptInterface public String hash(String password,String salt){try{PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt.getBytes(StandardCharsets.UTF_8),210000,256);byte[] b=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();spec.clearPassword();StringBuilder h=new StringBuilder();for(byte v:b)h.append(String.format(Locale.ROOT,"%02x",v&255));return result(true,h.toString());}catch(Exception e){return result(false,e.getMessage());}}
        @JavascriptInterface public void request(int id,String kind,String json){runOnUiThread(()->{try{dispatch(id,kind,new JSONObject(json));}catch(Exception e){reply(id,false,e.getMessage());}});}
    }
    private void reply(int id,boolean ok,Object value){runOnUiThread(()->{if(web==null)return;String literal=value==null?"null":value instanceof String?JSONObject.quote((String)value):String.valueOf(value);web.evaluateJavascript("window.androidResult("+id+","+ok+","+literal+")",null);});}
    private void dispatch(int id,String kind,JSONObject a)throws Exception{
        switch(kind){
            case "bluetoothSettings": startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));reply(id,true,true);break;
            case "devices": {JSONArray list=new JSONArray();for(int n:InputDevice.getDeviceIds()){InputDevice d=InputDevice.getDevice(n);if(d!=null&&!d.isVirtual()&&(d.getSources()&InputDevice.SOURCE_KEYBOARD)==InputDevice.SOURCE_KEYBOARD)list.put(new JSONObject().put("FriendlyName",d.getName()).put("InstanceId",d.getDescriptor()).put("Class","Keyboard HID").put("Status","Detected"));}reply(id,true,list);break;}
            case "open":case "image":case "save": {if(pickerId!=-1)throw new Exception("Another document operation is active");Intent i=new Intent(kind.equals("save")?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(kind.equals("image")?"image/*":a.optString("mime","*/*"));if(kind.equals("save"))i.putExtra(Intent.EXTRA_TITLE,a.getString("name"));pickerId=id;pickerKind=kind;pickerArgs=a;try{startActivityForResult(i,PICK);}catch(Exception e){pickerId=-1;throw e;}break;}
            case "print": print(id,a);break;
            case "drawer": io.execute(()->{try{send(a.optString("host"),a.optInt("port",9100),new byte[]{27,112,0,25,(byte)250});reply(id,true,true);}catch(Exception e){reply(id,false,e.getMessage());}});break;
            case "cameraScan": {
                if(cameraId!=-1)throw new Exception("Scanner already open");
                cameraId=id;
                if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_PERMISSION);
                else launchScanner();
                break;}
            case "pairedDevices": case "btTest": case "rawReceipt": case "rawLabel": case "btDrawer": {
                boolean needsBt=!kind.equals("rawLabel")||a.optString("mode").equals("bluetooth");
                if(needsBt&&Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){if(bluetoothId!=-1)throw new Exception("Bluetooth permission request already active");bluetoothId=id;bluetoothArgs=a;bluetoothKind=kind;requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},BT);}else bluetoothOperation(id,kind,a);break;}
            default:throw new Exception("Unsupported Android operation");
        }
    }
    private void launchScanner(){
        try{
            IntentIntegrator integrator=new IntentIntegrator(this);
            integrator.setCaptureActivity(BarcodeCaptureActivity.class);
            integrator.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
            integrator.setPrompt("Scan product barcode");
            integrator.setBeepEnabled(true);
            integrator.setOrientationLocked(false);
            Intent scan=integrator.createScanIntent();
            scan.setClass(this,BarcodeCaptureActivity.class);
            startActivityForResult(scan,IntentIntegrator.REQUEST_CODE);
        }catch(Exception e){int id=cameraId;cameraId=-1;reply(id,false,"Cannot open barcode camera: "+e.getMessage());}
    }
    @Override protected void onActivityResult(int request,int status,Intent data){super.onActivityResult(request,status,data);IntentResult scan=IntentIntegrator.parseActivityResult(request,status,data);if(scan!=null&&cameraId>=0){int id=cameraId;cameraId=-1;reply(id,true,scan.getContents());return;}if(request!=PICK||pickerId<0)return;final int id=pickerId;final String kind=pickerKind;final JSONObject a=pickerArgs;pickerId=-1;if(status!=RESULT_OK||data==null||data.getData()==null){reply(id,true,kind.equals("save")?false:null);return;}Uri uri=data.getData();io.execute(()->{try{if(kind.equals("save")){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Cannot open document");out.write(a.getString("text").getBytes(StandardCharsets.UTF_8));}reply(id,true,true);}else{int cap=kind.equals("image")?512000:64*1024*1024;ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open document");byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>cap)throw new IOException("File exceeds size limit");b.write(buf,0,n);}}if(kind.equals("image")){String type=getContentResolver().getType(uri);if(!Arrays.asList("image/png","image/jpeg","image/webp").contains(type))throw new IOException("Select PNG, JPEG or WEBP");reply(id,true,"data:"+type+";base64,"+Base64.encodeToString(b.toByteArray(),Base64.NO_WRAP));}else reply(id,true,b.toString("UTF-8"));}}catch(Exception e){reply(id,false,e.getMessage());}});}
    private void print(int id,JSONObject a)throws Exception{String html=a.getString("html");if(html.length()>4000000)throw new Exception("Print document too large");WebView p=new WebView(this);printViews.add(p);p.getSettings().setJavaScriptEnabled(false);p.getSettings().setAllowFileAccess(false);p.getSettings().setAllowContentAccess(false);p.getSettings().setBlockNetworkLoads(true);p.setWebViewClient(new WebViewClient(){boolean done=false;@Override public void onPageFinished(WebView v,String url){if(done)return;done=true;try{PrintManager pm=(PrintManager)getSystemService(PRINT_SERVICE);PrintDocumentAdapter delegate=v.createPrintDocumentAdapter("Easy Billing");PrintDocumentAdapter wrapper=new PrintDocumentAdapter(){@Override public void onStart(){delegate.onStart();}@Override public void onLayout(PrintAttributes oldA,PrintAttributes newA,CancellationSignal c,LayoutResultCallback cb,Bundle extras){delegate.onLayout(oldA,newA,c,cb,extras);}@Override public void onWrite(PageRange[] pages,ParcelFileDescriptor fd,CancellationSignal c,WriteResultCallback cb){delegate.onWrite(pages,fd,c,cb);}@Override public void onFinish(){delegate.onFinish();printViews.remove(v);v.destroy();}};pm.print("Easy Billing "+a.optString("kind","document"),wrapper,new PrintAttributes.Builder().setMinMargins(PrintAttributes.Margins.NO_MARGINS).build());reply(id,true,true);}catch(Exception e){reply(id,false,e.getMessage());}}});p.loadDataWithBaseURL(null,html,"text/html","UTF-8",null);}
    private static void send(String host,int port,byte[] bytes)throws IOException{if(host==null||host.trim().isEmpty()||port<1||port>65535)throw new IOException("Set printer address and port");try(Socket s=new Socket()){s.connect(new InetSocketAddress(host,port),5000);s.setSoTimeout(5000);s.getOutputStream().write(bytes);s.getOutputStream().flush();}}
    private void rawLabel(int id,JSONObject a){io.execute(()->{try{JSONObject l=a.getJSONObject("layout");int w=l.getInt("width"),h=l.getInt("height"),copies=a.getInt("copies");if(w<=0||w>960||w%8!=0||h<=0||h>1200||copies<1||copies>100)throw new IOException("Invalid label dimensions");int stride=w/8;byte[] bitmap=new byte[stride*h];JSONArray rects=l.getJSONArray("rects");for(int i=0;i<rects.length();i++){JSONArray r=rects.getJSONArray(i);int x=r.getInt(0),y=r.getInt(1),rw=r.getInt(2),rh=r.getInt(3);if(x<0||y<0||rw<0||rh<0||x+rw>w||y+rh>h)throw new IOException("Invalid barcode layout");for(int j=y;j<y+rh;j++)for(int k=x;k<x+rw;k++)bitmap[j*stride+(k>>3)]|=(byte)(128>>(k%8));}ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(new byte[]{27,64,27,97,0,29,76,0,0});for(int c=0;c<copies;c++)for(int y=0;y<h;y+=24){int rows=Math.min(24,h-y);out.write(new byte[]{29,118,48,0,(byte)stride,(byte)(stride>>8),(byte)rows,(byte)(rows>>8)});out.write(bitmap,y*stride,rows*stride);}out.write(new byte[]{27,97,0});byte[] bytes=out.toByteArray();if(a.optString("mode").equals("lan"))send(a.optString("host"),a.optInt("port",9100),bytes);else sendBluetooth(a.optString("address"),bytes);reply(id,true,true);}catch(Exception e){reply(id,false,e.getMessage());}});}
    private BluetoothAdapter adapter() throws IOException {BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter adapter=manager==null?null:manager.getAdapter();if(adapter==null||!adapter.isEnabled())throw new IOException("Enable Bluetooth and pair device in Android settings");return adapter;}
    private BluetoothSocket openBluetooth(String address)throws IOException {BluetoothAdapter adapter=adapter();if(!BluetoothAdapter.checkBluetoothAddress(address))throw new IOException("Select a paired Bluetooth device");BluetoothDevice device=adapter.getRemoteDevice(address);if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Pair the device in Android settings first");BluetoothSocket socket=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));try{socket.connect();return socket;}catch(IOException e){try{socket.close();}catch(IOException ignored){}throw e;}}
    private void sendBluetooth(String address,byte[] bytes)throws Exception {try(BluetoothSocket socket=openBluetooth(address)){OutputStream stream=socket.getOutputStream();for(int i=0;i<bytes.length;i+=512){stream.write(bytes,i,Math.min(512,bytes.length-i));stream.flush();Thread.sleep(20);}Thread.sleep(150);}}
    private void bluetoothOperation(int id,String kind,JSONObject a){if(kind.equals("rawLabel")){rawLabel(id,a);return;}io.execute(()->{try{switch(kind){case "pairedDevices": {JSONArray rows=new JSONArray();for(BluetoothDevice d:adapter().getBondedDevices())rows.put(new JSONObject().put("name",d.getName()==null?d.getAddress():d.getName()).put("address",d.getAddress()));reply(id,true,rows);return;}case "btTest":try(BluetoothSocket socket=openBluetooth(a.optString("address"))){}break;case "btDrawer":sendBluetooth(a.optString("address"),new byte[]{27,112,0,25,(byte)250});break;case "rawReceipt":sendBluetooth(a.optString("address"),receiptBytes(a));break;default:throw new IOException("Unknown Bluetooth operation");}reply(id,true,true);}catch(Exception e){reply(id,false,e.getMessage()==null?"Bluetooth operation failed":e.getMessage());}});}
    private byte[] receiptBytes(JSONObject a)throws Exception {
        int width=a.optInt("width",384);if(width!=384&&width!=576)throw new IOException("Invalid receipt width");
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(new byte[]{27,64,27,97,0,29,76,0,0});
        feed(out,a.optInt("top",0));JSONObject r=a.getJSONObject("receipt");JSONArray rows=r.getJSONArray("rows");if(rows.length()>2000)throw new IOException("Receipt too long");
        String logo=r.optString("logo");if(logo.startsWith("data:image/")&&logo.contains(",")){byte[] raw=Base64.decode(logo.substring(logo.indexOf(',')+1),Base64.DEFAULT);Bitmap src=BitmapFactory.decodeByteArray(raw,0,raw.length);if(src!=null){int w=Math.min(width/2,src.getWidth()),h=Math.max(1,Math.min(120,Math.round(src.getHeight()*(float)w/src.getWidth())));Bitmap b=Bitmap.createBitmap(width,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(Color.WHITE);c.drawBitmap(src,null,new Rect((width-w)/2,0,(width+w)/2,h),new Paint(Paint.FILTER_BITMAP_FLAG));raster(out,b);b.recycle();src.recycle();}}
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);JSONArray cells=row.getJSONArray("cells");int count=cells.length();if(count<1||count>4)throw new IOException("Invalid receipt row");TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setColor(Color.BLACK);paint.setTextSize(row.optBoolean("large")?29:width==384?19:23);paint.setTypeface(Typeface.create(Typeface.DEFAULT,row.optBoolean("bold")?Typeface.BOLD:Typeface.NORMAL));StaticLayout[] layouts=new StaticLayout[count];int[] offsets=new int[count];int x=4,h=0;for(int k=0;k<count;k++){int cw=count==4?(k==0?(width-8)*39/100:k==1?(width-8)*13/100:k==2?(width-8)*22/100:width-4-x):count==2?(k==0?(width-8)/2:width-4-x):width-8;offsets[k]=x;x+=cw;Layout.Alignment align=count==1&&row.optBoolean("center")?Layout.Alignment.ALIGN_CENTER:k==0?Layout.Alignment.ALIGN_NORMAL:Layout.Alignment.ALIGN_OPPOSITE;String text=cells.optString(k);if(text.length()>1000)text=text.substring(0,1000);layouts[k]=StaticLayout.Builder.obtain(text,0,text.length(),paint,Math.max(1,cw-3)).setAlignment(align).setIncludePad(false).build();h=Math.max(h,layouts[k].getHeight());}Bitmap b=Bitmap.createBitmap(width,Math.max(1,h+5),Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);canvas.drawColor(Color.WHITE);for(int k=0;k<count;k++){canvas.save();canvas.translate(offsets[k],2);layouts[k].draw(canvas);canvas.restore();}raster(out,b);b.recycle();}
        feed(out,a.optInt("bottom",3));out.write(new byte[]{10,10});return out.toByteArray();
    }
    private static void feed(ByteArrayOutputStream out,int mm)throws IOException{int dots=Math.max(0,Math.min(100,mm))*8;while(dots>0){int n=Math.min(255,dots);out.write(new byte[]{27,74,(byte)n});dots-=n;}}
    private static void raster(ByteArrayOutputStream out,Bitmap b)throws IOException{int w=b.getWidth(),stride=w/8;for(int y=0;y<b.getHeight();y+=24){int rows=Math.min(24,b.getHeight()-y);byte[] bits=new byte[stride*rows];int[] pixels=new int[w*rows];b.getPixels(pixels,0,w,0,y,w,rows);for(int i=0;i<pixels.length;i++){int c=pixels[i];if(Color.red(c)*299+Color.green(c)*587+Color.blue(c)*114<160000)bits[i/8]|=(byte)(128>>(i%8));}out.write(new byte[]{29,118,48,0,(byte)stride,(byte)(stride>>8),(byte)rows,(byte)(rows>>8)});out.write(bits);}}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){super.onRequestPermissionsResult(code,permissions,results);if(code==CAMERA_PERMISSION&&cameraId>=0){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)launchScanner();else{int id=cameraId;cameraId=-1;reply(id,false,"Camera permission denied. Allow Camera in Android Settings > Apps > Easy Billing POS > Permissions.");}return;}if(code==BT&&bluetoothId>=0){int id=bluetoothId;JSONObject a=bluetoothArgs;String kind=bluetoothKind;bluetoothId=-1;if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)bluetoothOperation(id,kind,a);else reply(id,false,"Bluetooth permission denied");}}
    @Override public void onBackPressed(){if(web!=null)web.evaluateJavascript("(()=>{let d=document.querySelector('dialog[open]');if(d){let b=d.querySelector('.dialog-close');if(b)b.click();else d.close();return;}let aside=document.querySelector('aside.expanded');if(aside){aside.classList.remove('expanded');return;}let b=document.querySelector('#backPage:not([disabled])');if(b)b.click();})()",null);}
    @Override protected void onDestroy(){io.shutdown();for(WebView p:printViews)p.destroy();if(web!=null){web.removeJavascriptInterface("AndroidPOS");web.destroy();web=null;}super.onDestroy();}
}
