package demo.kbd.editor;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;

/** Test APK only. Take a frame after each accepted touch in the blank demo editor. */
public final class Take extends Instrumentation {
    private static final int WIDTH = 1080, TOP = 1199, BOTTOM = 2034, STRIP_Y = 1262;
    private static final int ROW = 142, KEY = WIDTH/10;
    private static final int FIRST_ROW_Y = 1396, BOTTOM_ROW_Y = 1960;
    private static final int SYMBOL_ROW_Y = FIRST_ROW_Y+ROW;
    private static final String[] ROWS = {"1234567890","qwertyuiop","asdfghjkl","zxcvbnm"};
    private static final int[] INSET = {54,54,108,216};
    private static final int[] SLOT = {180,540,837};
    private static final int RELEASE_MS = 36, SETTLE_MS = 90;
    private final String[] offers = new String[3];
    private UiAutomation camera;
    private Editor editor;
    private File folder;
    private PrintWriter log;
    private String script;
    private int frame;

    @Override public void onCreate(Bundle args) {
        script=args.getString("lines");
        start();
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            camera=getUiAutomation();
            AccessibilityServiceInfo info=camera.getServiceInfo();
            info.flags|=AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            camera.setServiceInfo(info);
            Intent intent=new Intent(getTargetContext(), Editor.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            editor=(Editor)startActivitySync(intent);
            SystemClock.sleep(1500);
            for(String line:script.split(";")) {
                String[] items=line.split("~");
                record(items[0],Arrays.copyOfRange(items,1,items.length));
            }
            result.putString("status","done");
            finish(0,result);
        } catch(Exception failure) {
            result.putString("error",android.util.Log.getStackTraceString(failure));
            finish(1,result);
        }
    }

    private void record(String name,String[] items) throws Exception {
        if(!name.matches("[a-z]+")) throw new IllegalArgumentException(name);
        folder=new File(getTargetContext().getExternalFilesDir(null),name);
        folder.mkdirs();
        frame=0;
        runOnMainSync(()->editor.field.setText(""));
        SystemClock.sleep(240);
        try(PrintWriter writer=new PrintWriter(new File(folder,"trace"))) {
            log=writer;
            save("",0,0);
            for(String item:items) {
                if(item.startsWith("+")) complete(item.substring(1));
                else for(char key:item.toCharArray()) tap(key);
            }
        }
    }

    private void read(AccessibilityNodeInfo node) {
        if(node==null) return;
        Rect rect=new Rect();
        node.getBoundsInScreen(rect);
        if(node.getText()!=null && rect.contains(rect.centerX(),STRIP_Y)) {
            for(int i=0;i<SLOT.length;i++) if(rect.contains(SLOT[i],STRIP_Y)) offers[i]=node.getText().toString();
        }
        if(rect.bottom>TOP && rect.top<=STRIP_Y)
            for(int i=0;i<node.getChildCount();i++) read(node.getChild(i));
    }

    private void save(String key,int x,int y) throws Exception {
        SystemClock.sleep(SETTLE_MS);
        camera.clearCache();
        Arrays.fill(offers,"");
        boolean found=false;
        for(AccessibilityWindowInfo w:camera.getWindows()) {
            if(w.getType()!=AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            AccessibilityNodeInfo root=w.getRoot();
            if(root!=null && "uk.kbd.adaptive".contentEquals(root.getPackageName())) {
                found=true;
                read(root);
            }
        }
        if(!editor.hasWindowFocus() || !found) throw new IllegalStateException("Demo editor and Kbd required");
        Bitmap all=camera.takeScreenshot();
        Bitmap crop=Bitmap.createBitmap(all,0,TOP,WIDTH,BOTTOM-TOP);
        try(FileOutputStream out=new FileOutputStream(new File(folder,frame+".png"))) {
            crop.compress(Bitmap.CompressFormat.PNG,100,out);
        }
        all.recycle();
        crop.recycle();
        String[] text=new String[2];
        runOnMainSync(()->{
            text[0]=editor.field.getText().toString();
            text[1]=Integer.toString(editor.field.getSelectionStart());
        });
        log.println(new JSONObject().put("id",frame++).put("key",key).put("x",x).put("y",y-TOP)
            .put("text",text[0]).put("caret",Integer.parseInt(text[1])).put("row",new JSONArray(offers)));
        log.flush();
    }

    private void complete(String word) throws Exception {
        for(int n=0;n<word.length();n++) {
            for(int j:new int[]{1,0,2}) {
                if(word.equals(offers[j])) {
                    tap(j==1?'*':j==0?'[':']');
                    return;
                }
            }
            tap(word.charAt(n));
        }
    }

    private void tap(char c) throws Exception {
        if(Character.isUpperCase(c)) {
            tap('^');
            c=Character.toLowerCase(c);
        }
        for(int i=0;i<ROWS.length;i++) {
            int column=ROWS[i].indexOf(c);
            if(column>=0) {
                touch(c,INSET[i]+KEY*column,FIRST_ROW_Y+i*ROW);
                return;
            }
        }
        switch(c) {
            case '#': touch(c,KEY/2,BOTTOM_ROW_Y); break;
            case '(': touch(c,7*KEY+KEY/2,SYMBOL_ROW_Y); break;
            case ')': touch(c,8*KEY+KEY/2,SYMBOL_ROW_Y); break;
            // Long holds avoid switching panels for quotes and parentheses in prose.
            case '%': holdDigit(c,'2'); break;
            case '{': holdDigit(c,'9'); break;
            case '}': holdDigit(c,'0'); break;
            case '_': touch(c,WIDTH-KEY,FIRST_ROW_Y+2*ROW); break;
            case '|': touch(c,KEY/2,FIRST_ROW_Y); break;
            case '^': touch(c,80,1820); break;
            case '.': touch(c,918,BOTTOM_ROW_Y); break;
            case ' ': touch(c,480,BOTTOM_ROW_Y); break;
            case '<': touch(c,990,1820); break;
            case '[': touch(c,SLOT[0],STRIP_Y); break;
            case '*': touch(c,SLOT[1],STRIP_Y); break;
            case ']': touch(c,SLOT[2],STRIP_Y); break;
            case '?': touch(c,918,BOTTOM_ROW_Y,970,1044); break;
            case '>': touch(c,670,1950,620,567,501,558); break;
            default: throw new IllegalArgumentException(""+c);
        }
    }

    private void holdDigit(char key,char digit) throws Exception {
        int x=INSET[0]+KEY*ROWS[0].indexOf(digit);
        press(key,x,FIRST_ROW_Y,ViewConfiguration.getLongPressTimeout()+SETTLE_MS);
    }

    private void touch(char key,int x,int y,int... moves) throws Exception {
        press(key,x,y,RELEASE_MS,moves);
    }

    private void press(char key,int x,int y,int duration,int... moves) throws Exception {
        if(!editor.hasWindowFocus()) throw new IllegalStateException("Editor lost focus");
        long down=SystemClock.uptimeMillis();
        send(down,MotionEvent.ACTION_DOWN,x,y);
        SystemClock.sleep(duration);
        int last=x;
        for(int position:moves) {
            send(down,MotionEvent.ACTION_MOVE,position,y);
            last=position;
            SystemClock.sleep(RELEASE_MS);
        }
        send(down,MotionEvent.ACTION_UP,last,y);
        save(""+key,x,y);
    }

    private void send(long start,int action,int x,int y) {
        MotionEvent e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,x,y,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        if(!camera.injectInputEvent(e,true)) throw new IllegalStateException("Missed input");
        e.recycle();
    }
}
