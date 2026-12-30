package com.limelight.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Use Android's document picker outside Game, which ends its stream in onStop. */
public final class ArrowProfileFiles extends Activity implements ArrowProfileMenu.Files {
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private ArrowProfileMenu menu;
    private String exportId;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if(saved!=null)exportId=saved.getString("export");
        menu=new ArrowProfileMenu(this,()->{},this);
        menu.show();
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putString("export",exportId);super.onSaveInstanceState(state);}
    @Override protected void onDestroy(){io.shutdown();if(menu!=null)menu.dismiss();super.onDestroy();}
    @Override public void read(){
        launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1);
    }
    @Override public void write(String id){
        exportId=id;
        String name=new ArrowProfiles(this).name(id).replaceAll("[^A-Za-z0-9 _.-]","_");
        launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE,"Arrow-"+name+".json"),2);
    }
    @Override public void edit(){startActivity(new Intent(this,ArrowOfflineEditor.class));}
    private void launch(Intent intent,int request){
        try {startActivityForResult(intent,request);}
        catch(android.content.ActivityNotFoundException e){message("No file picker available.");}
    }
    private void message(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||!"content".equals(data.getData().getScheme()))return;
        String id=exportId;
        io.execute(()->{
            try {
                if(request==1){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    try(InputStream in=getContentResolver().openInputStream(data.getData())){
                        byte[] buffer=new byte[4096];
                        int n;
                        while((n=in.read(buffer))!=-1){
                            if(bytes.size()+n>262144)throw new java.io.IOException();
                            bytes.write(buffer,0,n);
                        }
                    }
                    JSONObject copy=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
                    if(!"arrow-controls".equals(copy.getString("format"))||copy.getInt("version")!=1)
                        throw new java.io.IOException();
                    runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())menu.importCopy(copy,true);});
                }else if(request==2){
                    byte[] payload=new ArrowProfiles(this).export(id).toString(2).getBytes(StandardCharsets.UTF_8);
                    try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){out.write(payload);}
                    runOnUiThread(()->message("Profile exported"));
                }
            }catch(Exception|StackOverflowError bad){runOnUiThread(()->message(request==1?"Choose an Arrow profile JSON file.":"Could not write profile."));}
        });
    }
}
