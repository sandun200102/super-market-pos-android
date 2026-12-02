package lk.aurevix.easybilling;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.*;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.*;
import java.util.Arrays;
import java.util.List;

public class BarcodeCaptureActivity extends Activity {
    private DecoratedBarcodeView scanner;
    private boolean finished;
    private void fail(String message, Exception error) {
        if(finished) return;
        finished=true;
        if(error!=null) Log.e("EasyBillingCamera",message,error);
        setResult(RESULT_CANCELED,new Intent().putExtra("camera_error",message));
        finish();
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
                fail("Camera permission not granted. Allow Camera in Android app settings.",null); return;
            }
            LinearLayout layout=new LinearLayout(this);
            layout.setOrientation(LinearLayout.VERTICAL);
            scanner=new DecoratedBarcodeView(this);
            layout.addView(scanner,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
            Button cancel=new Button(this); cancel.setText("Cancel scan"); cancel.setOnClickListener(v->finish());
            layout.addView(cancel); setContentView(layout);
            scanner.setStatusText("Align the product barcode inside the frame");
            scanner.getBarcodeView().setDecoderFactory(new DefaultDecoderFactory(Arrays.asList(BarcodeFormat.CODE_128,BarcodeFormat.CODE_39,BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,BarcodeFormat.UPC_A,BarcodeFormat.UPC_E,BarcodeFormat.QR_CODE)));
            scanner.getBarcodeView().addStateListener(new CameraPreview.StateListener(){
                public void previewSized(){} public void previewStarted(){} public void previewStopped(){} public void cameraClosed(){}
                public void cameraError(Exception error){fail("Camera could not start: "+error.getMessage(),error);}
            });
            scanner.decodeSingle(new BarcodeCallback(){
                public void barcodeResult(BarcodeResult result){if(finished||result==null)return;finished=true;setResult(RESULT_OK,new Intent().putExtra("barcode_value",result.getText()));finish();}
                public void possibleResultPoints(List<ResultPoint> points){}
            });
        } catch(Exception error){fail("Camera initialization failed: "+error.getMessage(),error);}
    }
    @Override protected void onResume(){super.onResume();if(scanner!=null&&!finished)try{scanner.resume();}catch(Exception error){fail("Camera could not start: "+error.getMessage(),error);}}
    @Override protected void onPause(){if(scanner!=null)try{scanner.pause();}catch(Exception error){Log.e("EasyBillingCamera","Camera pause failed",error);}super.onPause();}
}
