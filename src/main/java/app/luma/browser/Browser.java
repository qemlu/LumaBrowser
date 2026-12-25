package app.luma.browser;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.util.Locale;
import java.util.Scanner;

public class Browser extends Activity {
    static final String HOME="https://group.gorkor.com/?new=1";
    static final int AUTO=0, START_HOME=1, CUSTOM=2;
    SharedPreferences prefs;
    LinearLayout main, bar;
    WebView web;
    TextView domain;
    ProgressBar progress;
    String script,nightScript,pullScript;
    ContextThemeWrapper webContext;
    boolean pageDark,engineDark;
    int bg, ink, accent, soft;
    boolean dark;
    Dialog sheet,confirmation;
    FrameLayout viewport;
    View pageCover, forwardButton;
    long navigation;
    boolean waitingForStart;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable pill(int color,int radius){
        GradientDrawable g=new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    LinearLayout row(boolean column){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(column?1:0);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    TextView label(String text,int size,int color){
        TextView t=new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setIncludeFontPadding(false);
        return t;
    }
    View icon(String title,int kind,Runnable action){
        View v=new View(this){
            protected void onDraw(Canvas c){
                c.scale(getWidth()/48f,getHeight()/48f);
                Paint p=new Paint(1);
                p.setColor(ink);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.1f);
                p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
                Path path=new Path();
                if(kind==0){
                    path.moveTo(27,15);path.lineTo(18,24);path.lineTo(27,33);
                } else if(kind==2){
                    p.setStrokeWidth(1.9f);
                    c.drawCircle(24,24,3.6f,p);
                    for(int i=0;i<8;i++){
                        for(int j=0;j<4;j++){
                            double angle=Math.toRadians(45*i+new int[]{-7,7,13,32}[j]);
                            float r=j<2?11:8.6f;
                            float x=24+r*(float)Math.cos(angle), y=24+r*(float)Math.sin(angle);
                            if(i==0 && j==0)path.moveTo(x,y);else path.lineTo(x,y);
                        }
                    }
                    path.close();
                } else {
                    p.setStyle(Paint.Style.FILL);
                    for(int x=16;x<=32;x+=8)c.drawCircle(x,24,1.9f,p);
                }
                c.drawPath(path,p);
            }
        };
        v.setContentDescription(title);
        android.content.res.ColorStateList touch=android.content.res.ColorStateList.valueOf(
                dark?0x30c79ab1:0x24096e60);
        v.setBackground(new android.graphics.drawable.RippleDrawable(touch,null,pill(Color.WHITE,24)));
        v.setDefaultFocusHighlightEnabled(false);
        v.setOnClickListener(a->action.run());
        return v;
    }
    void systemBars(Window window,int bottom){
        // Transparent system bars expose the window and the padded root on edge-to-edge devices.
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bg));
        if(Build.VERSION.SDK_INT<35){
            window.setStatusBarColor(bg);
            window.setNavigationBarColor(bottom);
        }
        View decor=window.getDecorView();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController controller=window.getInsetsController();
            if(controller!=null){
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                         WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark?0:mask,mask);
                return;
            }
        }
        decor.setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                                          View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    private void applyPalette(){
        int mode=prefs.getInt("theme",0);
        dark=mode==2 || (mode==0 && (getResources().getConfiguration().uiMode&48)==32);
        bg=dark?0xff151519:0xfffafcfb;
        ink=dark?0xffe3e3e7:0xff193632;
        soft=dark?0xff26262e:0xffe8f1ee;
        accent=dark?0xffc79ab1:0xff096e60;
        systemBars(getWindow(),bg);
    }
    void theme(){
        applyPalette();
        root.setBackgroundColor(bg);
        main.setBackgroundColor(bg);
        pageCover.setBackgroundColor(bg);
        bar.removeAllViews();
        bar.addView(icon("后退",0,this::back),dp(48),dp(48));
        forwardButton=icon("前进",0,()->{
            if(web.canGoForward())web.goForward();
        });
        forwardButton.setScaleX(-1f);
        bar.addView(forwardButton,dp(48),dp(48));
        domain=label("",16,ink);
        domain.setSingleLine();domain.setEllipsize(TextUtils.TruncateAt.END);
        domain.setPadding(dp(8),0,dp(8),0);
        domain.setBackground(pill(soft,20));
        domain.setOnClickListener(v->address());
        bar.addView(domain,new LinearLayout.LayoutParams(0,dp(38),1));
        bar.addView(icon("设置",2,this::settings),dp(48),dp(48));
        bar.addView(icon("菜单",1,this::menu),dp(48),dp(48));
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        update(web.getUrl());
        if(startPage!=null)showStart();
        reading();
    }
    private String pageTitle;
    void update(String url){
        boolean forward=web.canGoForward();
        forwardButton.setEnabled(forward);
        forwardButton.setAlpha(forward?1f:0.32f);
        String host=url==null?null:Uri.parse(url).getHost();
        String name="网页";
        if(community(url))name="过客岛";
        else if("www.gorkor.com".equalsIgnoreCase(host))name=url.contains("/h5/login.html")?"过客登录":"过客";
        else if("page.gorkor.com".equalsIgnoreCase(host))name="过客";
        else if(!TextUtils.isEmpty(pageTitle) && !pageTitle.contains("://") && !pageTitle.equalsIgnoreCase(host))
            name=pageTitle;
        if(host!=null && !community(url) && !"www.gorkor.com".equalsIgnoreCase(host)
                && !"page.gorkor.com".equalsIgnoreCase(host)){
            if("www.baidu.com".equalsIgnoreCase(host)||"m.baidu.com".equalsIgnoreCase(host))name="百度";
            else if("网页".equals(name))name=host;
        }
        domain.setText(name);
        domain.setContentDescription(name+"，查看网址");
    }
    private FrameLayout barSlot;
    private android.animation.ValueAnimator slide;
    private boolean autoBar, collapsed, edgeTap, tracking, moved, keyboard;
    private float downX, downY, pivotY, lowestY;
    private long keepVisibleUntil;
    private int motion;
    private String lastAddress;

    private void revealBar(){
        motion++;
        tracking=false;
        if(collapsed)setCollapsed(false);
    }
    private void setCollapsed(boolean hide){
        if(collapsed==hide || barSlot==null)return;
        collapsed=hide;
        if(!hide)keepVisibleUntil=SystemClock.uptimeMillis()+800;
        if(slide!=null)slide.cancel();
        int height=hide?0:dp(56);
        slide=android.animation.ValueAnimator.ofInt(barSlot.getLayoutParams().height,height);
        slide.setDuration(hide?220:160);
        slide.setInterpolator(new android.view.animation.DecelerateInterpolator());
        slide.addUpdateListener(a->{
            ViewGroup.LayoutParams lp=barSlot.getLayoutParams();
            lp.height=(Integer)a.getAnimatedValue();
            barSlot.setLayoutParams(lp);
        });
        slide.start();
    }
    void placeBar(){
        revealBar();
        if(slide!=null)slide.cancel();
        autoBar=prefs.getBoolean("autoBar",false);
        if(barSlot==null)barSlot=new FrameLayout(this);
        main.removeView(barSlot);
        barSlot.removeAllViews();
        boolean bottom=prefs.getBoolean("bottom",false);
        int anchor=bottom?Gravity.TOP:Gravity.BOTTOM;
        FrameLayout.LayoutParams controls=new FrameLayout.LayoutParams(-1,dp(54),anchor);
        if(bottom)controls.topMargin=dp(2);else controls.bottomMargin=dp(2);
        barSlot.addView(bar,controls);
        barSlot.addView(progress,new FrameLayout.LayoutParams(-1,dp(2),anchor));
        main.addView(barSlot,bottom?1:0,new LinearLayout.LayoutParams(-1,dp(56)));
    }
    private void tryCollapse(){
        if(collapsed || keyboard || startPage!=null || !autoBar ||
           SystemClock.uptimeMillis()<keepVisibleUntil || pageCover.getVisibility()==View.VISIBLE)return;
        int id=motion;
        WebView source=web;
        // Check the actual scroll container, including nested island lists.
        source.evaluateJavascript("(function(){var check=window[Symbol.for('app.luma.canHide')];"+
                "return typeof check==='function' && check()})()",result->{
            if(id==motion && autoBar && !keyboard && source==web && startPage==null &&
               hasWindowFocus() && "true".equals(result))setCollapsed(true);
        });
    }
    private boolean barTouch(View view,MotionEvent event){
        if(!autoBar)return false;
        int action=event.getActionMasked();
        float x=event.getRawX(), y=event.getRawY();
        if(action==MotionEvent.ACTION_DOWN){
            motion++;
            downX=x;downY=pivotY=lowestY=y;
            moved=false;
            float edge=prefs.getBoolean("bottom",false)?view.getHeight()-event.getY():event.getY();
            edgeTap=collapsed && edge<=dp(10);
            tracking=!edgeTap;
            return edgeTap;
        }
        if(edgeTap){
            if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                edgeTap=false;
                if(action==MotionEvent.ACTION_UP && Math.hypot(x-downX,y-downY)<dp(10))
                    revealBar();
            }
            return true;
        }
        if(!tracking)return false;
        if(event.getPointerCount()!=1 || action==MotionEvent.ACTION_CANCEL){
            tracking=false;motion++;return false;
        }
        if(action==MotionEvent.ACTION_MOVE){
            float dx=Math.abs(x-downX),dy=Math.abs(y-downY);
            if(!moved){
                if(event.getEventTime()-event.getDownTime()>=ViewConfiguration.getLongPressTimeout()){
                    tracking=false;return false;
                }
                if(Math.max(dx,dy)<dp(6))return false;
                if(dx>dy){tracking=false;return false;}
                moved=true;
            }
            lowestY=Math.min(lowestY,y);
            if(y-lowestY>=dp(12)){
                // Cancel any pending scroll check when the user reverses direction.
                motion++;
                lowestY=pivotY=y;
                if(collapsed)revealBar();
            }else if(!collapsed){
                pivotY=Math.max(pivotY,y);
                if(pivotY-y>=dp(48)){
                    pivotY=y;
                    tryCollapse();
                }
            }
        }
        if(action==MotionEvent.ACTION_UP){
            tracking=false;
            if(collapsed && !moved){
                // An external keyboard may leave the window at its original height.
                final int id=motion;
                view.postDelayed(()->{
                    if(id!=motion || !collapsed || view!=web)return;
                    web.evaluateJavascript("!!document.querySelector('input:focus,textarea:focus,[contenteditable]:focus')",
                        result->{if(id==motion && view==web && "true".equals(result))revealBar();});
                },120);
            }
        }
        return false;
    }
    private void checkKeyboard(){
        if(!autoBar || web==null)return;
        Rect frame=new Rect();
        root.getWindowVisibleDisplayFrame(frame);
        keyboard=getWindow().getDecorView().getHeight()-frame.bottom>dp(100);
        if(keyboard && collapsed)revealBar();
    }
    boolean darkPage(String url){
        return dark && (!community(url) || prefs.getBoolean("night",true));
    }
    void preparePage(String url){
        boolean wantDark=darkPage(url);
        if(pageDark!=wantDark){
            pageDark=wantDark;
            webContext.setTheme(wantDark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
            Configuration config=new Configuration(getResources().getConfiguration());
            config.uiMode=(config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) |
                (wantDark?Configuration.UI_MODE_NIGHT_YES:Configuration.UI_MODE_NIGHT_NO);
            web.dispatchConfigurationChanged(config);
        }
        boolean algorithm=wantDark && !community(url);
        if(Build.VERSION.SDK_INT>=33 && algorithm!=engineDark){
            try{
                WebSettings.class.getMethod("setAlgorithmicDarkeningAllowed",boolean.class)
                    .invoke(web.getSettings(),algorithm);
                engineDark=algorithm;
            }catch(ReflectiveOperationException unavailable){engineDark=false;}
        }
        web.setBackgroundColor(wantDark?0xff101115:Color.WHITE);
    }
    void reading(){reading(null);}
    void readThenReveal(WebView source,String url){
        long id=navigation;
        reading(ignored->{if(id==navigation)revealPage(source,url);});
    }
    void reading(ValueCallback<String> ready){
        String url=web.getUrl();
        preparePage(url);
        if(origin(url)==null){
            if(ready!=null)ready.onReceiveValue(null);
            return;
        }
        boolean smart=darkPage(url);
        String site=origin(url).toLowerCase(Locale.ROOT).replaceFirst(":443$","");
        web.evaluateJavascript(pullScript+"("+smart+","+org.json.JSONObject.quote(site)+","+autoBar+")",null);
        if(community(url)){
            web.evaluateJavascript(script+"("+smart+","+prefs.getBoolean("space",true)+")",ready);
        }else if(!engineDark){
            web.evaluateJavascript(nightScript+"("+smart+","+org.json.JSONObject.quote(site)+")",ready);
        }else if(ready!=null)ready.onReceiveValue(null);
    }
    void back(){
        revealBar();
        if(startPage==null && pageCover.getVisibility()==View.VISIBLE){
            web.stopLoading();
            showStart();
            return;
        }
        if(startPage!=null){
            finish();
        }else if(web.canGoBack()) web.goBack(); else showStart();
    }
    FrameLayout root;
    LinearLayout startPage;
    EditText startField;
    void hideStart(){
        if(startPage==null)return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(startField.getWindowToken(),0);
        root.removeView(startPage);
        startPage=null;
        startField=null;
        main.setVisibility(View.VISIBLE);
    }
    void visit(String url){
        revealBar();
        // Cover the previous compositor frame before making the browser visible.
        String previous=web.getUrl();
        boolean fragmentOnly=previous!=null && !url.equals(previous)
                && url.split("#",2)[0].equals(previous.split("#",2)[0]);
        navigation++;
        // Hash navigation does not start a new document or emit a commit callback.
        waitingForStart=!fragmentOnly;
        pageCover.setVisibility(fragmentOnly?View.GONE:View.VISIBLE);
        pageTitle=null;
        update(url);
        progress.setProgress(0);
        progress.setVisibility(fragmentOnly?View.INVISIBLE:View.VISIBLE);
        hideStart();
        web.requestFocus();
        preparePage(url);
        web.loadUrl(url);
    }
    void revealPage(WebView source,String url){
        if(source!=web || waitingForStart || pageCover.getVisibility()!=View.VISIBLE ||
                url==null || !url.equals(source.getUrl()))return;
        source.postVisualStateCallback(navigation,new WebView.VisualStateCallback(){
            public void onComplete(long id){
                if(source==web && id==navigation && startPage==null)
                    pageCover.setVisibility(View.GONE);
            }
        });
    }
    private void addBrand(LinearLayout card){
        View logo=new View(this){
            protected void onDraw(Canvas c){
                c.scale(getWidth()/80f,getHeight()/80f);
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(dark?0xffffd5ba:0xffffdd99);
                c.drawCircle(51,24,9,p);
                p.setColor(dark?0xff371f30:0xffedfffa);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4.5f);p.setStrokeCap(Paint.Cap.ROUND);
                for(int y:new int[]{41,54}){
                    Path wave=new Path();wave.moveTo(15,y);
                    wave.cubicTo(33,y-16,47,y+16,65,y);c.drawPath(wave,p);
                }
            }
        };
        logo.setBackground(pill(accent,21));
        card.addView(logo,dp(72),dp(72));
        TextView brand=label(getApplicationInfo().loadLabel(getPackageManager()).toString(),25,ink);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(.06f);
        card.addView(brand,-1,dp(64));
    }
    void showStart(){
        revealBar();
        navigation++;
        waitingForStart=false;
        pageCover.setVisibility(View.GONE);
        String saved=startField==null?"":startField.getText().toString();
        if(startPage!=null)root.removeView(startPage);
        main.setVisibility(View.GONE);
        startPage=row(true);
        startPage.setBackgroundColor(bg);
        LinearLayout nav=row(false);
        nav.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        nav.addView(icon("设置",2,this::settings),dp(48),dp(48));
        nav.addView(icon("菜单",1,this::menu),dp(48),dp(48));
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body=row(true);
        body.setGravity(Gravity.CENTER);
        body.setPadding(dp(22),dp(16),dp(22),dp(32));
        scroll.addView(body,-1,-2);
        int width=Math.min(dp(480),getResources().getDisplayMetrics().widthPixels-dp(44));
        LinearLayout card=row(true);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(card,Math.max(dp(180),width),-2);
        addBrand(card);
        LinearLayout entry=row(false);
        entry.setBackground(pill(soft,19));
        entry.setPadding(dp(16),dp(6),dp(6),dp(6));
        EditText field=new EditText(this);
        startField=field;
        field.setBackground(null);field.setSingleLine();
        field.setTextColor(ink);field.setTextSize(16);
        field.setHintTextColor(dark?0xffaaaab4:0xff56756d);
        field.setHint("搜索或输入网址");field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        field.setImeOptions(EditorInfo.IME_ACTION_GO);
        field.setText(saved);field.setSelection(saved.length());
        entry.addView(field,new LinearLayout.LayoutParams(0,dp(48),1));
        Runnable go=()->{
            String url=destination(field);
            if(url!=null)visit(url);
        };
        field.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN)go.run();
            return true;
        });
        TextView open=label("前往",15,bg);
        open.setBackground(pill(accent,14));open.setOnClickListener(v->go.run());
        entry.addView(open,dp(66),dp(46));
        card.addView(entry,-1,-2);
        shortcuts(card);
        startPage.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        startPage.addView(nav,prefs.getBoolean("bottom",false)?1:0,new LinearLayout.LayoutParams(-1,dp(54)));
        root.addView(startPage,-1,-1);
    }
    String destination(EditText field){
        String q=field.getText().toString().trim();
        if(q.isEmpty()){field.setError("请输入网址或搜索词");return null;}
        if(q.contains("://") || q.matches("(?i)^[a-z][a-z0-9+.-]*:.*") ||
                (!q.matches(".*\\s.*") && (q.contains(".") || q.contains("/") || q.startsWith("["))))
            return webAddress(field);
        return (prefs.getBoolean("bing",false)?"https://www.bing.com/search?q=":"https://www.baidu.com/s?wd=")+Uri.encode(q);
    }
    String webAddress(EditText field){
        String url=field.getText().toString().trim();
        if(!url.contains("://"))url="https://"+url;
        Uri uri=Uri.parse(url);
        if(origin(url)==null || !"https".equals(uri.getScheme()) || TextUtils.isEmpty(uri.getHost()) ||
                uri.getUserInfo()!=null || url.matches(".*[\\s\\\\].*")){
            field.requestFocus();field.setError("请输入有效的 HTTPS 网址");return null;
        }
        if(url.equalsIgnoreCase("https://group.gorkor.com") || url.equalsIgnoreCase("https://group.gorkor.com/"))return HOME;
        return url;
    }
    public void onBackPressed(){if(web==null)finish();else back();}
    public void onConfigurationChanged(Configuration c){
        revealBar();
        super.onConfigurationChanged(c);
        if(web==null){
            if(!isFinishing() && !accepted())recreate();
            return;
        }
        theme();
        if(settingsScroll!=null && sheet!=null && sheet.isShowing())renderSettings();
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("local",0);
        if(!accepted()){
            welcome();
            return;
        }
        startBrowser();
    }
    private void startBrowser(){
        if(!prefs.contains("startMode")){
            int legacy=prefs.getInt("startup",-1);
            int mode=legacy==2?CUSTOM:legacy==0?START_HOME:AUTO;
            prefs.edit().putInt("startMode",mode).remove("startup").remove("last").apply();
        }
        // RC2 stored per-host exceptions. Automatic mode no longer needs these host names.
        SharedPreferences.Editor cleanup=prefs.edit().remove("webMode");
        for(String key:prefs.getAll().keySet())if(key.startsWith("appearance:"))cleanup.remove(key);
        cleanup.apply();
        try(Scanner in=new Scanner(getAssets().open("reading.js"),"UTF-8")){
            script=in.useDelimiter("\\A").next();
        }catch(Exception e){throw new IllegalStateException(e);}
        try(Scanner in=new Scanner(getAssets().open("night.js"),"UTF-8")){
            nightScript=in.useDelimiter("\\A").next();
        }catch(Exception e){throw new IllegalStateException(e);}
        try(Scanner in=new Scanner(getAssets().open("pull.js"),"UTF-8")){
            pullScript=in.useDelimiter("\\A").next();
        }catch(Exception e){throw new IllegalStateException(e);}
        main=row(true);
        bar=row(false);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff36ad96));
        root=new FrameLayout(this);
        root.addView(main,-1,-1);
        root.setFitsSystemWindows(true);
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::checkKeyboard);
        setContentView(root);
        newWeb();
        viewport=new FrameLayout(this);
        viewport.addView(web,-1,-1);
        pageCover=new View(this);
        pageCover.setClickable(true);
        pageCover.setVisibility(View.GONE);
        viewport.addView(pageCover,-1,-1);
        main.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        placeBar();
        progress.setVisibility(View.INVISIBLE);
        theme();
        if(skipStartup)showStart();
        else {
            String dest=prefs.getString("custom","");
            if(prefs.getInt("startMode",AUTO)==CUSTOM && origin(dest)!=null)visit(dest);
            else showStart();
        }
        skipStartup=false;

    }
    void newWeb(){
        engineDark=false;
        int appearance=prefs.getInt("theme",0);
        pageDark=(appearance==2 || appearance==0 && (getResources().getConfiguration().uiMode&48)==32);
        webContext=new ContextThemeWrapper(this,pageDark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        web=new WebView(webContext);
        web.setOnTouchListener(this::barTouch);
        web.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
            // Expanding the viewport can itself clamp a short page to zero.
            if(collapsed && oldY>0 && y==0 && v.canScrollVertically(1))revealBar();
        });
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,prefs.getBoolean("third",false));
        WebSettings s=web.getSettings();
        s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        s.setTextZoom(prefs.getInt("zoom",100));
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onReceivedTitle(WebView v,String title){
                if(v!=web)return;
                pageTitle=title==null?null:title.trim();
                update(v.getUrl());
            }
            @Override public boolean onJsPrompt(WebView v,String url,String message,String value,JsPromptResult result){
                if(v!=web){result.cancel();return true;}
                if(!deleteQuestion(url,message) && prefs.getBoolean("reply",true) && community(url) && community(v.getUrl()) && message!=null &&
                   (message.contains("回复") || message.contains("评论") || isReplyTarget(message))) openReply(message,value,result);
                else webCard(url,message,value,result,WebDialog.PROMPT);
                return true;
            }
            @Override public boolean onJsConfirm(WebView v,String url,String message,JsResult result){
                if(v!=web){result.cancel();return true;}
                webCard(url,message,null,result,WebDialog.CONFIRM);
                return true;
            }
            @Override public boolean onJsAlert(WebView v,String url,String message,JsResult result){
                if(v!=web){result.cancel();return true;}
                webCard(url,message,null,result,WebDialog.ALERT);
                return true;
            }
            public void onProgressChanged(WebView v,int n){
                if(v!=web)return;
                progress.setProgress(n);progress.setVisibility(n==100?View.INVISIBLE:View.VISIBLE);
            }
        });
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                if(!req.isForMainFrame() || "https".equals(req.getUrl().getScheme()))return false;
                toast("仅支持 HTTPS 网页");return true;
            }
            public void onPageStarted(WebView v,String url,Bitmap b){
                if(v!=web)return;
                revealBar();
                lastAddress=url;
                navigation++;
                waitingForStart=false;
                if(startPage==null && community(url) && darkPage(url))
                    pageCover.setVisibility(View.VISIBLE);
                pageTitle=null;preparePage(url);update(url);
            }
            public void onPageCommitVisible(WebView v,String url){
                if(v==web && url!=null && url.equals(v.getUrl())){
                    rememberIsland(url);
                    readThenReveal(v,url);
                }
            }
            public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){
                if(v!=web || !request.isForMainFrame() || pageCover.getVisibility()!=View.VISIBLE)return;
                if(!request.getUrl().toString().equals(v.getUrl()))return;
                showStart();
                toast("网页加载失败，请检查网络后重试");
            }
            public void doUpdateVisitedHistory(WebView v,String url,boolean reload){
                if(v!=web)return;
                if(!TextUtils.equals(lastAddress,url))revealBar();
                lastAddress=url;
                update(url);
            }
            public void onPageFinished(WebView v,String url){
                if(v!=web)return;
                update(v.getUrl());
                readThenReveal(v,url);
            }
            public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){
                if(v!=web){v.destroy();return true;}
                finishWebDialog(null);
                viewport.removeView(v); v.destroy(); web=null; recreate(); return true;
            }
        });
    }
    void destroyWeb(){
        if(web==null)return;
        viewport.removeView(web);
        web.destroy();
        web=null;
    }
    public void onDestroy(){
        if(slide!=null)slide.cancel();
        if(policyPage!=null)policyPage.dismiss();
        finishWebDialog(null);
        if(confirmation!=null)confirmation.dismiss();
        if(sheet!=null)sheet.dismiss();
        destroyWeb();
        super.onDestroy();
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}

    private Dialog reply;
    private JsResult pendingWebResult;
    private enum WebDialog { ALERT, CONFIRM, PROMPT }
    private WebDialog pendingKind;
    private boolean deleteQuestion(String url,String message){
        return community(url) && community(web.getUrl()) && message!=null &&
            message.replaceAll("\\s+","").matches("(是否|确认|确定)(要)?删除(此|这条|该)?(动态|帖子|评论|回复)[?？]?");
    }
    private void rememberIsland(String url){
        if(clearing || startPage!=null || prefs.getInt("startMode",AUTO)!=AUTO)return;
        Uri u=Uri.parse(url);
        // A signed-out visit can land directly on the official login page.
        boolean login="https://www.gorkor.com".equalsIgnoreCase(origin(url))
                && "/h5/login.html".equals(u.getPath()) && community(u.getQueryParameter("redirect_uri"));
        if(!community(url) && !login)return;
        prefs.edit().putInt("startMode",CUSTOM).putString("custom",HOME).apply();
        if(settingsScroll!=null && sheet!=null && sheet.isShowing())renderSettings();
    }
    private boolean community(String url){
        if(url==null)return false;
        Uri u=Uri.parse(url);
        return "https".equals(u.getScheme()) && "group.gorkor.com".equalsIgnoreCase(u.getHost())
                && (u.getPort()==-1 || u.getPort()==443);
    }
    private void finishWebDialog(String text){
        if(pendingWebResult==null)return;
        JsResult result=pendingWebResult;
        pendingWebResult=null;
        reply.dismiss();
        reply=null;
        if(text==null) result.cancel();
        else if(pendingKind==WebDialog.PROMPT) ((JsPromptResult)result).confirm(text);
        else result.confirm();
    }
    private void webCard(String url,String message,String value,JsResult result,WebDialog kind){
        revealBar();
        if(isFinishing() || isDestroyed() || pendingWebResult!=null){result.cancel();return;}
        pendingWebResult=result;
        Dialog dialog=new Dialog(this,dark?android.R.style.Theme_Material_Dialog_NoActionBar:
                                            android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        reply=dialog;
        // WebView may supply a JsPromptResult subclass for a plain confirm.
        pendingKind=kind;
        boolean alert=kind==WebDialog.ALERT;
        boolean deleting=!alert && deleteQuestion(url,message);
        boolean prompt=kind==WebDialog.PROMPT && !deleting;
        String note=message==null?"":message.trim();
        boolean islandPrompt=prompt && community(url);
        boolean search=islandPrompt && note.equals("请输入岛名");
        boolean rename=islandPrompt && (note.equals("更新岛名") || note.equals("修改岛名"));
        boolean islandName=search || rename;
        String host=url==null?null:Uri.parse(url).getHost();
        LinearLayout box=row(true);
        box.setPadding(dp(20),dp(20),dp(20),dp(15));
        box.setBackground(pill(dark?0xff1b1b21:bg,24));
        TextView origin=label(TextUtils.isEmpty(host)?"网页":host,12,accent);
        origin.setSingleLine();
        origin.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        origin.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        box.addView(origin,-1,dp(20));
        TextView title=label(deleting?"确认删除":search?"搜索过客岛":rename?"更新岛名":prompt?"输入内容":alert?"提示":"请确认",20,ink);
        title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title,-1,dp(44));
        ScrollView scroll=new ScrollView(this){
            protected void onMeasure(int width,int height){
                int cap=getResources().getDisplayMetrics().heightPixels/4;
                super.onMeasure(width,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));
            }
        };
        TextView body=label(note,15,ink);
        body.setGravity(Gravity.START);
        body.setLineSpacing(dp(3),1);
        body.setPadding(0,0,0,dp(10));
        scroll.addView(body,-1,-2);
        if(!islandName && !note.isEmpty())box.addView(scroll,-1,-2);
        EditText field=prompt?new EditText(dialog.getContext()):null;
        Runnable submit=()->{
            String text=prompt?field.getText().toString():deleting && value!=null?value:"";
            if(islandName && text.trim().isEmpty()){field.requestFocus();return;}
            finishWebDialog(islandName?text.trim():text);
        };
        if(prompt){
            field.setSingleLine();
            field.setTextSize(16);
            field.setTextColor(ink);
            field.setHintTextColor(dark?0xffa7a7b1:0xff627970);
            field.setHint(search?"请输入岛名":rename?"请输入新岛名":"请输入内容");
            field.setText(value);
            field.selectAll();
            field.setPadding(dp(15),0,dp(15),0);
            GradientDrawable surface=pill(dark?0xff111116:0xfff1f7f5,14);
            surface.setStroke(dp(1),dark?0xff705462:0xff8ab9af);
            field.setBackground(surface);
            field.setImeOptions(search?EditorInfo.IME_ACTION_SEARCH:EditorInfo.IME_ACTION_DONE);
            field.setOnEditorActionListener((v,id,event)->{
                if(event==null || event.getAction()==KeyEvent.ACTION_DOWN)submit.run();
                return true;
            });
            box.addView(field,-1,dp(52));
        }
        LinearLayout actions=row(false);
        actions.setPadding(0,dp(12),0,0);
        if(!alert){
            button(actions,"取消",false,()->finishWebDialog(null));
            actions.addView(new View(this),dp(6),1);
        }
        button(actions,deleting?"删除":search?"搜索":rename?"更新":alert?"知道了":"确定",true,submit);
        box.addView(actions,-1,-2);
        ScrollView viewport=new ScrollView(this);
        viewport.addView(box,-1,-2);
        dialog.setContentView(viewport);
        Window w=dialog.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setDimAmount(dark?.62f:.32f);
        w.setLayout(Math.min(dp(400),getResources().getDisplayMetrics().widthPixels-dp(40)),-2);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnCancelListener(d->{if(reply==dialog)finishWebDialog(alert?"":null);});
        if(prompt){
            field.requestFocus();
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                               WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        dialog.show();
    }
    private boolean isReplyTarget(String message){
        return message.replaceAll("[\\s\\p{Z}]+","").matches("(?i)[@＠]过客ID[:：]?[0-9]+[:：]?");
    }
    private void openReply(String message,String value,JsPromptResult result){
        revealBar();
        if(isFinishing() || isDestroyed() || pendingWebResult!=null){result.cancel();return;}
        pendingKind=WebDialog.PROMPT;
        pendingWebResult=result;
        Dialog dialog=new Dialog(this,dark?android.R.style.Theme_Material_NoActionBar:
                                           android.R.style.Theme_Material_Light_NoActionBar);
        reply=dialog;
        int paper=dark?0xff0e0e11:0xffffffff;
        LinearLayout page=row(true),header=row(false);
        page.setBackgroundColor(paper);
        header.setBackgroundColor(bg);
        TextView cancel=label("取消",16,dark?0xffa2a2ab:0xff667570);
        boolean targeted=isReplyTarget(message);
        TextView title=label(targeted || message.contains("回复")?"回复":"评论",18,ink);
        TextView add=label("添加",16,accent);
        header.addView(cancel,dp(80),-1);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        header.addView(add,dp(80),-1);
        page.addView(header,-1,dp(56));
        View line=new View(this);
        line.setBackgroundColor(dark?0xff2b2b31:0xffe3e9e7);
        page.addView(line,-1,1);
        // Keep focus off the editor until the user taps it.
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        EditText input=new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setGravity(Gravity.TOP|Gravity.START);
        input.setBackgroundColor(paper);
        input.setTextSize(17);
        input.setTextColor(ink);
        input.setHintTextColor(dark?0xff818187:0xff828b88);
        input.setHint(!targeted && message.length()>2?message:"请输入"+title.getText()+"内容");
        input.setPadding(dp(20),dp(18),dp(20),dp(18));
        input.setLineSpacing(dp(3),1);
        input.setText(value);
        input.setSelection(input.length());
        page.addView(input,new LinearLayout.LayoutParams(-1,0,1));
        cancel.setOnClickListener(v->finishWebDialog(null));
        dialog.setOnCancelListener(d->{if(reply==dialog)finishWebDialog(null);});
        add.setOnClickListener(v->{
            String text=input.getText().toString();
            if(text.trim().isEmpty()){toast("请先输入内容");return;}
            finishWebDialog(text);
        });
        page.setFitsSystemWindows(true);
        dialog.setContentView(page);
        Window w=dialog.getWindow();
        w.setLayout(-1,-1);
        systemBars(w,paper);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                           WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
    }

    LinearLayout panel(String title){
        if(sheet!=null)sheet.dismiss();
        sheet=new Dialog(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        return bottomPanel(sheet,title);
    }
    LinearLayout bottomPanel(Dialog dialog,String title){
        Window w=dialog.getWindow();
        w.setBackgroundDrawableResource(android.R.color.transparent);
        w.setGravity(Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout box=row(true);
        box.setBackground(pill(bg,24));
        box.setPadding(dp(18),dp(14),dp(18),dp(18));
        TextView h=label(title,19,ink);
        h.setTypeface(Typeface.DEFAULT_BOLD);h.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(h,-1,dp(46));
        ScrollView scroll=new ScrollView(this);
        scroll.addView(box);
        FrameLayout frame=new FrameLayout(this);
        frame.setPadding(dp(10),0,dp(10),dp(10));
        frame.addView(scroll,-1,-2);
        dialog.setContentView(frame);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
        w.setLayout(Math.min(dp(500),getResources().getDisplayMetrics().widthPixels),-2);
        return box;
    }
    void button(LinearLayout line,String name,boolean selected,Runnable action){
        TextView b=label(name,15,selected?bg:ink);
        b.setBackground(pill(selected?accent:soft,14));
        b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);
        lp.setMargins(dp(2),dp(5),dp(2),dp(5));
        line.addView(b,lp);
    }
    void menu(){
        LinearLayout box=panel(getApplicationInfo().loadLabel(getPackageManager()).toString());
        modes(box,false);
        LinearLayout nav=row(false);box.addView(nav,-1,-2);
        button(nav,"过客岛",false,()->{sheet.dismiss();visit(HOME);});
        button(nav,"首页",false,()->{sheet.dismiss();showStart();});
        button(nav,"刷新",false,()->{
            sheet.dismiss();
            if(startPage==null)web.reload();else showStart();
        });
    }
    void modes(LinearLayout box,boolean full){
        LinearLayout modes=row(false);box.addView(modes,-1,-2);
        String[] names={"随系统","日间","夜间"};
        for(int i=0;i<3;i++){
            final int n=i;
            button(modes,names[i],prefs.getInt("theme",0)==i,()->{
                prefs.edit().putInt("theme",n).apply();
                if(!full)sheet.dismiss();
                theme();
                if(full)renderSettings();
            });
        }
    }
    TextView caption(String name,int size,int color){
        TextView t=label(name,size,color);
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        return t;
    }
    LinearLayout group(LinearLayout list,String title){
        TextView heading=caption(title,14,accent);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setPadding(dp(6),dp(8),0,0);
        list.addView(heading,-1,dp(42));
        LinearLayout box=row(true);
        box.setPadding(dp(14),dp(6),dp(14),dp(8));
        box.setBackground(pill(dark?0xff1e1e24:0xffffffff,20));
        list.addView(box,-1,-2);
        return box;
    }
    void settingLabel(LinearLayout box,String title){
        TextView t=caption(title,15,ink);
        t.setPadding(dp(3),0,0,0);
        box.addView(t,-1,dp(30));
    }
    void separator(LinearLayout box){
        View line=new View(this);
        line.setBackgroundColor(dark?0xff313138:0xffe5eeeb);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);
        lp.setMargins(dp(3),dp(6),dp(3),dp(4));
        box.addView(line,lp);
    }
    void settings(){
        revealBar();
        sheet=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        sheet.setCanceledOnTouchOutside(false);
        renderSettings();
        sheet.show();
    }
    private ScrollView settingsScroll;
    void renderSettings(){
        int offset=settingsScroll==null?0:settingsScroll.getScrollY();
        LinearLayout page=row(true),header=row(false),list=row(true);
        page.setBackgroundColor(dark?0xff101014:0xfff1f6f4);
        header.setBackgroundColor(bg);
        header.addView(icon("返回网页",0,()->sheet.dismiss()),dp(48),dp(48));
        TextView title=label("设置",18,ink);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        header.addView(new View(this),dp(48),dp(48));
        page.addView(header,-1,dp(54));
        ScrollView scroll=new ScrollView(this);
        settingsScroll=scroll;
        scroll.setVerticalScrollBarEnabled(false);
        list.setPadding(dp(16),0,dp(16),dp(28));
        scroll.addView(list,-1,-2);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout general=group(list,"通用设置");
        settingLabel(general,"外观");
        modes(general,true);
        separator(general);
        settingLabel(general,"搜索引擎");
        LinearLayout engines=row(false);general.addView(engines,-1,-2);
        for(boolean bing:new boolean[]{false,true}){
            button(engines,bing?"必应":"百度",prefs.getBoolean("bing",false)==bing,()->{
                prefs.edit().putBoolean("bing",bing).apply();renderSettings();
            });
        }
        separator(general);
        settingLabel(general,"导航栏位置");
        LinearLayout positions=row(false);general.addView(positions,-1,-2);
        for(boolean bottom:new boolean[]{false,true}){
            button(positions,bottom?"底部":"顶部",prefs.getBoolean("bottom",false)==bottom,()->{
                prefs.edit().putBoolean("bottom",bottom).apply();
                placeBar();if(startPage!=null)showStart();renderSettings();
            });
        }
        separator(general);
        toggle(general,"自动隐藏导航栏","autoBar",false);
        TextView hint=caption("上滑收起，下滑或轻点原位置的屏幕边缘唤出",12,dark?0xffaaaab5:0xff607570);
        hint.setPadding(dp(3),0,dp(3),dp(10));
        general.addView(hint,-1,-2);
        separator(general);
        settingLabel(general,"网页字号");
        LinearLayout zooms=row(false);general.addView(zooms,-1,-2);
        for(int zoom:new int[]{90,100,110,125}){
            button(zooms,zoom+"%",prefs.getInt("zoom",100)==zoom,()->{
                prefs.edit().putInt("zoom",zoom).apply();
                web.getSettings().setTextZoom(zoom);renderSettings();
            });
        }
        startupOptions(general);
        LinearLayout box=group(list,"网站适配 · 过客岛");
        toggle(box,"评论防遮挡","space",true);
        toggle(box,"网页夜间配色","night",true);
        toggle(box,"全屏回复编辑","reply",true);
        privacyOptions(list);
        page.setFitsSystemWindows(true);
        sheet.setContentView(page);
        Window w=sheet.getWindow();
        w.setLayout(-1,-1);
        systemBars(w,bg);
        sheet.setOnDismissListener(d->{if(settingsScroll==scroll)settingsScroll=null;});
        scroll.post(()->scroll.scrollTo(0,offset));
    }
    EditText editor(LinearLayout box){
        return editor(box,sheet);
    }
    EditText editor(LinearLayout box,Dialog dialog){
        EditText e=new EditText(this);
        e.setBackground(pill(soft,14));e.setTextColor(ink);
        e.setHintTextColor(accent);e.setTextSize(16);e.setPadding(dp(14),dp(12),dp(14),dp(12));
        e.setGravity(Gravity.TOP|Gravity.START);
        box.addView(e,-1,-2);
        e.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return e;
    }
    void address(){
        LinearLayout box=panel("搜索或输入网址");
        String site=origin(web.getUrl());
        if(site!=null)paragraph(box,site);
        EditText e=editor(box);e.setSingleLine();e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        e.setText(web.getUrl());e.selectAll();
        Runnable go=()->{
            String url=destination(e);
            if(url!=null){sheet.dismiss();visit(url);}
        };
        e.setImeOptions(EditorInfo.IME_ACTION_GO);
        e.setOnEditorActionListener((v,id,k)->{go.run();return true;});
        LinearLayout line=row(false);box.addView(line,-1,-2);
        button(line,"取消",false,()->sheet.dismiss());button(line,"前往",true,go);
    }
    private boolean clearing;
    private static boolean skipStartup;
    private String origin(String url){
        if(url==null)return null;
        try{
            java.net.URI u=new java.net.URI(url);
            if(!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null || u.getRawUserInfo()!=null || u.getPort()>65535)return null;
            return "https://"+u.getRawAuthority();
        }catch(Exception e){return null;}
    }
    private java.util.ArrayList<String> sites(){
        java.util.ArrayList<String> list=new java.util.ArrayList<>();
        for(String site:prefs.getString("sites","https://group.gorkor.com\nhttps://www.baidu.com").split("\n"))
            if(origin(site)!=null)list.add(site);
        return list;
    }
    private String siteName(String site){
        if(community(site))return "过客岛";
        if(site.equals("https://www.baidu.com"))return "百度";
        return Uri.parse(site).getAuthority();
    }
    private void shortcuts(LinearLayout card){
        LinearLayout head=row(false);
        TextView h=caption("常用网站",14,ink);
        head.addView(h,new LinearLayout.LayoutParams(0,-1,1));
        TextView edit=label("管理",14,accent);
        edit.setOnClickListener(v->manageSites());
        head.addView(edit,dp(48),-1);
        card.addView(head,-1,dp(56));
        LinearLayout line=null;
        int index=0;
        for(String site:sites()){
            if(index++%2==0){line=row(false);card.addView(line,-1,-2);}
            TextView link=label(siteName(site),15,ink);
            link.setSingleLine();link.setEllipsize(TextUtils.TruncateAt.END);
            link.setBackground(pill(soft,15));link.setPadding(dp(14),0,dp(10),0);
            link.setOnLongClickListener(v->{toast(site);return true;});
            link.setOnClickListener(v->visit(community(site)?HOME:site));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(50),1);
            lp.setMargins(dp(3),dp(3),dp(3),dp(3));line.addView(link,lp);
        }
        if(index%2==0){line=row(false);card.addView(line,-1,-2);}
        button(line,"＋ 添加网站",false,()->editSite(false));
        TextView tip=label("长按网站名称查看地址",12,accent);
        if(index!=0)card.addView(tip,-1,dp(38));
    }
    private void manageSites(){
        LinearLayout box=panel("常用网站");
        java.util.ArrayList<String> saved=sites();
        for(String site:saved){
            LinearLayout line=row(false);
            TextView name=caption(Uri.parse(site).getAuthority(),15,ink);
            name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            name.setOnClickListener(v->{sheet.dismiss();visit(community(site)?HOME:site);});
            line.addView(name,new LinearLayout.LayoutParams(0,-1,1));
            TextView remove=label("移除",14,accent);
            remove.setOnClickListener(v->{
                saved.remove(site);
                prefs.edit().putString("sites",TextUtils.join("\n",saved)).apply();
                if(startPage!=null)showStart();
                manageSites();
            });
            line.addView(remove,dp(52),-1);box.addView(line,-1,dp(50));
        }
        LinearLayout actions=row(false);box.addView(actions,-1,-2);
        button(actions,"完成",false,()->sheet.dismiss());
        button(actions,"添加网站",true,()->editSite(false));
    }
    private void editSite(boolean startup){
        Dialog prompt=startup?settingsPrompt():null;
        if(startup && prompt==null)return;
        LinearLayout box=startup?bottomPanel(prompt,"自定义启动页"):panel("添加常用网站");
        Dialog dialog=startup?prompt:sheet;
        EditText field=editor(box,dialog);
        field.setSingleLine();field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        field.setHint("输入 HTTPS 网址");
        String current=origin(web.getUrl());
        field.setText(startup?prefs.getString("custom",""):startPage==null?current:"");
        field.setSelection(0);
        TextView note=caption(startup?"自填网址仅保存域名和路径":"仅保存网站域名和端口",13,accent);
        box.addView(note,-1,dp(40));
        LinearLayout actions=row(false);box.addView(actions,-1,-2);
        button(actions,"取消",false,dialog::dismiss);
        button(actions,"保存",true,()->{
            String url=webAddress(field);
            if(url==null)return;
            String site=origin(url);
            if(startup){
                String path=Uri.parse(url).getEncodedPath();
                String dest=HOME.equals(url)?HOME:site+(path==null?"":path);
                prefs.edit().putInt("startMode",CUSTOM).putString("custom",dest).apply();
                dialog.dismiss();renderSettings();
            }else{
                java.util.ArrayList<String> saved=sites();
                if(saved.contains(site)){field.setError("这个网站已添加");return;}
                saved.add(site);
                prefs.edit().putString("sites",TextUtils.join("\n",saved)).apply();
                sheet.dismiss();if(startPage!=null)showStart();else manageSites();
            }
        });
    }
    private void startupOptions(LinearLayout box){
        separator(box);settingLabel(box,"启动时打开");
        LinearLayout line=row(false);box.addView(line,-1,-2);
        String[] names={"默认","首页","自定义"};
        int mode=prefs.getInt("startMode",AUTO);
        for(int i=0;i<3;i++){
            final int n=i;
            button(line,names[i],mode==i,()->{
                if(n==CUSTOM){editSite(true);return;}
                prefs.edit().putInt("startMode",n).remove("custom").apply();
                renderSettings();
            });
        }
        if(mode!=START_HOME){
            TextView note=caption(mode==AUTO?"首次访问过客岛后，自动设为启动页":prefs.getString("custom",""),13,accent);
            note.setSingleLine();note.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(note,-1,dp(32));
        }
    }
    private void toggle(LinearLayout box,String name,String key,boolean initial){
        Switch sw=new Switch(this);
        sw.setText(name);sw.setTextColor(ink);sw.setTextSize(15);
        sw.setPadding(dp(3),0,dp(3),0);
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{accent,dark?0xffaaaaaf:0xfff9fafa}));
        sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{(accent&0xffffff)|0x55000000,dark?0xff47474f:0xffbccac6}));
        sw.setChecked(prefs.getBoolean(key,initial));
        sw.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean(key,on).apply();
            if(key.equals("autoBar")){
                autoBar=on;
                revealBar();
                checkKeyboard();
            }
            if(key.equals("third"))CookieManager.getInstance().setAcceptThirdPartyCookies(web,on);
            else reading();
        });
        box.addView(sw,-1,dp(48));
    }

    private void option(LinearLayout box,String title,Runnable action){
        LinearLayout line=row(false);
        line.setPadding(dp(4),0,dp(4),0);
        line.addView(caption(title,15,ink),new LinearLayout.LayoutParams(0,-1,1));
        line.addView(label("›",23,accent),dp(24),-1);
        line.setOnClickListener(v->action.run());
        box.addView(line,-1,dp(48));
    }
    private void privacyOptions(LinearLayout list){
        LinearLayout privacy=group(list,"隐私与安全");
        toggle(privacy,"允许第三方 Cookie","third",false);
        option(privacy,"清除浏览记录",()->clearData(0));
        option(privacy,"清除网页缓存",()->clearData(1));
        option(privacy,"清除网站数据并退出登录",()->clearData(2));
        LinearLayout about=group(list,"关于微澜 · 2.0");
        option(about,"隐私政策",()->document(0));
        option(about,"用户协议",()->document(1));
        option(about,"第三方网站声明",()->document(2));
        option(about,"联系与投诉反馈",()->document(3));
        if(!Publisher.FILING.isEmpty())option(about,Publisher.FILING,()->{sheet.dismiss();visit("https://beian.miit.gov.cn/");});
    }
    private Dialog settingsPrompt(){
        if(confirmation!=null && confirmation.isShowing())return null;
        Dialog prompt=new Dialog(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        confirmation=prompt;
        prompt.setOnDismissListener(d->{if(confirmation==prompt)confirmation=null;});
        return prompt;
    }
    private void clearData(int kind){
        String[] titles={"清除浏览记录","清除网页缓存","清除网站数据"};
        String[] notes={"关闭当前网页并清除前进、后退记录。常用网站、启动页和登录状态保留。",
            "删除网页资源缓存。再次访问时需要重新下载。",
            "关闭当前网页，清除所有网站的 Cookie、网页存储和缓存。需要重新登录，未提交的内容可能丢失。"};
        Dialog prompt=settingsPrompt();
        if(prompt==null)return;
        LinearLayout box=bottomPanel(prompt,titles[kind]);
        paragraph(box,notes[kind]);
        LinearLayout actions=row(false);box.addView(actions,-1,-2);
        button(actions,"取消",false,prompt::dismiss);
        button(actions,"清除",true,()->{
            prompt.dismiss();
            if(kind==1){web.clearCache(true);toast("已清除网页缓存");return;}
            clearing=true;
            web.stopLoading();
            web.clearHistory();
            if(kind==0){skipStartup=true;recreate();return;}
            main.setVisibility(View.GONE);
            if(startPage!=null)startPage.setVisibility(View.GONE);
            web.clearCache(true);
            web.clearFormData();
            destroyWeb();
            WebStorage.getInstance().deleteAllData();
            CookieManager.getInstance().removeAllCookies(removed->{
                CookieManager.getInstance().flush();
                if(!isFinishing() && !isDestroyed()){skipStartup=true;recreate();}
            });
        });
    }
    private void paragraph(LinearLayout box,String text){
        TextView t=caption(text,15,ink);
        t.setLineSpacing(dp(5),1);t.setPadding(0,dp(6),0,dp(14));
        t.setTextIsSelectable(true);
        box.addView(t,-1,-2);
    }
    // Bump this independently of the APK version for material policy changes.
    private static final int POLICY_VERSION=1;
    private Dialog policyPage;
    private boolean accepted(){
        return prefs.getInt("acceptedPolicyVersion",0)==POLICY_VERSION &&
               prefs.getLong("acceptedAt",0)>0;
    }
    private void document(int i){
        String[] titles={"隐私政策","用户协议","第三方网站声明","联系与投诉反馈"};
        String owner=Publisher.NAME+"\n"+Publisher.ISSUES;
        String[] pages={
            owner+"\n\n微澜浏览器 2.0\n\n访问网页时，系统 WebView 直接向你选择的网站及其加载的资源服务请求数据，对方可收到 IP 地址、浏览器信息、Cookie 及你提交的内容。网站按各自政策处理数据。\n\n您点击「同意并继续」后，微澜仅在本机记录协议版本和确认时间，用于判断是否需要再次提示。清除应用全部数据或卸载后，记录将被删除。\n\n为显示网页、保持登录和记住偏好，设备本地可保存网站 Cookie、缓存、网页存储、常用网站与设置。后退历史保留在当前浏览会话。默认模式下首次访问过客岛会在本机将过客岛入口设为自定义启动页。选择首页可关闭此行为。手动设置的网址仅保存域名和路径。站点数据保留至网站设定的有效期、系统回收或你主动清除。设置和常用网站保留到修改、移除或清除应用数据。\n\n搜索词只在主动提交时发送到选择的搜索引擎。第三方 Cookie 默认关闭。夜间模式会在本机适配网页颜色。过客岛全屏回复只在你点击添加后把内容交回网页。应用没有广告、统计 SDK 或开发者数据上传服务。\n\n在常用网站管理、设置的隐私与安全中可查看、调整或清除相关数据。清除全部应用数据可重置本地偏好。联系与投诉反馈入口可用于提出隐私问题。GitHub Issues 中的账号名和提交内容会公开，请勿填写个人资料、登录凭证或私密内容。",
            "微澜浏览器提供 HTTPS 网页浏览、本机偏好设置及可选的显示辅助。请合法使用，尊重他人隐私、知识产权及所访问网站的服务协议。\n\n第三方页面的登录、内容发布、交易及账号管理由对应网站提供。提交内容前请检查网址和接收方。网站更新可能影响适配效果，可随时关闭适配。未成年人请在监护人指导下使用。\n\n你可以停止使用并卸载应用。发生问题可通过设置中的联系与投诉反馈入口联系我们。你的法定权利不受影响。",
            "微澜是独立浏览器，与过客岛、百度等网站没有隶属或官方合作关系。网站名称仅用于标识访问目的地。常用网站可移除，不会在本地首页预加载。\n\n网站内容由对应网站及其用户提供，相关权利归各权利人所有。网页配色、评论留白和回复编辑可在设置中关闭。",
            owner+"\n\nGitHub Issues 公开可见，可提交产品建议、适配问题或仅说明需要联系维护者。请勿在公开反馈中提供个人资料。请描述问题发生的页面和操作，避免发送账号凭证、个人私信或未打码的截图。"
        };
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout page=row(true),head=row(false),box=row(true);
        page.setFitsSystemWindows(true);page.setBackgroundColor(bg);
        head.addView(icon("返回",0,d::dismiss),dp(48),dp(48));
        head.addView(caption(titles[i],18,ink),-1,-1);
        page.addView(head,-1,dp(56));
        ScrollView scroll=new ScrollView(this);
        box.setPadding(dp(22),dp(10),dp(22),dp(30));
        if(i<2){
            long time=prefs.getLong("acceptedAt",0);
            String state="协议版本 "+POLICY_VERSION;
            if(accepted())state+="  ·  "+(i==0?"知悉于 ":"同意于 ")+
                    new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.CHINA).format(new java.util.Date(time));
            box.addView(caption(state,13,accent),-1,-2);
        }
        paragraph(box,pages[i]);
        if(i==3)option(box,"打开 GitHub Issues",()->{
            Intent view=new Intent(Intent.ACTION_VIEW,Uri.parse(Publisher.ISSUES));
            try{startActivity(view);}
            catch(ActivityNotFoundException e){d.dismiss();sheet.dismiss();visit(Publisher.ISSUES);}
        });
        scroll.addView(box,-1,-2);page.addView(scroll,-1,-1);
        d.setContentView(page);d.getWindow().setLayout(-1,-1);
        systemBars(d.getWindow(),bg);
        policyPage=d;
        d.setOnDismissListener(ignored->{if(policyPage==d)policyPage=null;});
        d.show();
    }
    private void welcome(){
        // Show local content only. WebView and startup navigation wait for acceptance.
        applyPalette();
        LinearLayout splash=row(true);
        splash.setBackgroundColor(bg);
        splash.setGravity(Gravity.CENTER_HORIZONTAL);
        splash.setPadding(0,getResources().getDisplayMetrics().heightPixels/11,0,0);
        splash.setFitsSystemWindows(true);
        addBrand(splash);
        setContentView(splash);
        LinearLayout box=panel("欢迎使用"+getApplicationInfo().loadLabel(getPackageManager()));
        sheet.setCanceledOnTouchOutside(false);
        sheet.setOnCancelListener(d->finish());
        paragraph(box,"微澜是一款独立开发的轻量浏览器。首页和偏好设置保存在本机。访问网页时，网站会收到网络请求，并可能保存登录状态。");
        option(box,"用户协议",()->document(1));
        separator(box);
        option(box,"隐私政策",()->document(0));
        TextView note=caption("点击「同意并继续」，即表示您同意《用户协议》，并已知悉《隐私政策》。",14,ink);
        note.setLineSpacing(dp(4),1);
        note.setPadding(dp(3),dp(8),dp(3),dp(12));
        box.addView(note,-1,-2);
        LinearLayout actions=row(false);
        box.addView(actions,-1,-2);
        button(actions,"不同意并退出",false,this::finish);
        button(actions,"同意并继续",true,()->{
            if(isFinishing() || web!=null)return;
            prefs.edit().putInt("acceptedPolicyVersion",POLICY_VERSION)
                    .putLong("acceptedAt",System.currentTimeMillis()).remove("noticed").apply();
            sheet.dismiss();
            sheet=null;
            startBrowser();
        });
    }
}
