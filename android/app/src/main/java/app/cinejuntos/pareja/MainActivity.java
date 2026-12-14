package app.cinejuntos.pareja;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private EditText roomInput;
    private String currentRoom = "CINE-2026";

    private static final String DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B0D14"));

        // Compact Top Bar (CineJuntos + Room Code + Join + Home)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setBackgroundColor(Color.parseColor("#11141F"));
        topBar.setPadding(24, 18, 24, 18);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView brand = new TextView(this);
        brand.setText("▶ CineJuntos");
        brand.setTextColor(Color.parseColor("#F8FAFC"));
        brand.setTextSize(15f);
        brand.setPadding(0, 0, 18, 0);
        topBar.addView(brand);

        roomInput = new EditText(this);
        roomInput.setText(currentRoom);
        roomInput.setHint("Código sala");
        roomInput.setTextColor(Color.WHITE);
        roomInput.setHintTextColor(Color.parseColor("#94A3B8"));
        roomInput.setBackgroundColor(Color.parseColor("#1E2438"));
        roomInput.setPadding(20, 12, 20, 12);
        roomInput.setSingleLine(true);
        roomInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inputLp.setMargins(0, 0, 12, 0);
        topBar.addView(roomInput, inputLp);

        Button joinBtn = new Button(this);
        joinBtn.setText("Unir");
        joinBtn.setTextColor(Color.WHITE);
        joinBtn.setBackgroundColor(Color.parseColor("#E11D48"));
        joinBtn.setPadding(24, 8, 24, 8);
        joinBtn.setOnClickListener(v -> {
            String code = roomInput.getText().toString().trim().toUpperCase();
            if (!code.isEmpty()) {
                currentRoom = code;
                injectSyncScript(currentRoom);
            }
        });
        topBar.addView(joinBtn);

        Button homeBtn = new Button(this);
        homeBtn.setText("Netflix");
        homeBtn.setTextColor(Color.WHITE);
        homeBtn.setBackgroundColor(Color.parseColor("#8B5CF6"));
        homeBtn.setPadding(20, 8, 20, 8);
        LinearLayout.LayoutParams homeLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        homeLp.setMargins(10, 0, 0, 0);
        homeBtn.setOnClickListener(v -> webView.loadUrl("https://www.netflix.com/browse"));
        topBar.addView(homeBtn, homeLp);

        root.addView(topBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Embedded Native Android WebView with Widevine DRM support (Rave architecture)
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUserAgentString(DESKTOP_UA);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    // Grant Protected Media ID (Widevine DRM) so Netflix plays natively inside app!
                    request.grant(request.getResources());
                });
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    return false;
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                injectSyncScript(currentRoom);
            }
        });

        root.addView(webView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        webView.loadUrl("https://www.netflix.com/browse");
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private void injectSyncScript(String room) {
        String safe = room.replace("'", "").replace("\"", "");
        String js =
            "(() => {" +
            "  window.__CJ_ROOM = '" + safe + "';" +
            "  if (window.__CJ_MOBILE_SYNC) {" +
            "    if (window.__CJ_RECONNECT) window.__CJ_RECONNECT('" + safe + "');" +
            "    return;" +
            "  }" +
            "  window.__CJ_MOBILE_SYNC = true;" +
            "  const BROKERS = ['wss://broker.emqx.io:8084/mqtt', 'wss://broker.hivemq.com:8884/mqtt'];" +
            "  const ORIGIN = 'and-' + Math.random().toString(36).slice(2, 10);" +
            "  let ws = null, bIdx = 0, seq = 1, remoteUntil = 0, pingT = null;" +
            "  function eu(s){return new TextEncoder().encode(s);}" +
            "  function du(u){return new TextDecoder().decode(u);}" +
            "  function es(s){const b=eu(s),o=new Uint8Array(2+b.length);o[0]=(b.length>>8)&255;o[1]=b.length&255;o.set(b,2);return o;}" +
            "  function er(l){const a=[];do{let d=l%128;l=Math.floor(l/128);if(l>0)d|=128;a.push(d);}while(l>0);return new Uint8Array(a);}" +
            "  function pk(t,ps){const bl=ps.reduce((a,b)=>a+b.length,0),rm=er(bl),r=new Uint8Array(1+rm.length+bl);r[0]=t;r.set(rm,1);let o=1+rm.length;for(const p of ps){r.set(p,o);o+=p.length;}return r;}" +
            "  const pill = document.createElement('div');" +
            "  Object.assign(pill.style,{position:'fixed',bottom:'14px',right:'14px',zIndex:'2147483647',background:'rgba(13,16,28,0.9)',color:'#F8FAFC',border:'1px solid #e11d48',borderRadius:'14px',padding:'8px 12px',fontFamily:'sans-serif',fontSize:'12px',maxWidth:'260px'});" +
            "  pill.innerHTML = '<div id=\"cjm-st\" style=\"color:#34d399;font-weight:700;\">● Sincronizando...</div><div id=\"cjm-log\" style=\"max-height:70px;overflow-y:auto;margin:4px 0;font-size:11px;\"></div><div style=\"display:flex;gap:4px;\"><input id=\"cjm-in\" placeholder=\"Chat...\" style=\"flex:1;background:#0b0d14;color:#fff;border:1px solid #334155;border-radius:6px;padding:4px 6px;font-size:12px;\" /><button id=\"cjm-btn\" style=\"background:#e11d48;color:#fff;border:none;border-radius:6px;padding:4px 8px;\">♥</button></div>';" +
            "  (document.body||document.documentElement).appendChild(pill);" +
            "  const stEl = pill.querySelector('#cjm-st'), logEl = pill.querySelector('#cjm-log'), inEl = pill.querySelector('#cjm-in');" +
            "  function addMsg(w,t){const d=document.createElement('div');d.textContent=w+': '+t;logEl.appendChild(d);logEl.scrollTop=logEl.scrollHeight;}" +
            "  function getPlayer(){try{const vp=window.netflix?.appContext?.state?.playerApp?.getAPI?.()?.videoPlayer;if(!vp)return null;const ids=vp.getAllPlayerSessionIds?.()||[];return ids.length?vp.getVideoPlayerBySessionId(ids.find(i=>i.startsWith('watch-'))||ids[0]):null;}catch(_){return null;}}" +
            "  function getWatchId(){const m=location.pathname.match(/\\/watch\\/(\\d+)/);return m?m[1]:'';}" +
            "  function pub(msg){if(!ws||ws.readyState!==1)return;const topic='cinejuntos/v1/rooms/'+window.__CJ_ROOM;ws.send(pk(0x30,[es(topic),eu(JSON.stringify({origin:ORIGIN,room:window.__CJ_ROOM,msg}))]));}" +
            "  function applyState(s,srvMs){" +
            "    if(!s||(s.seq&&s.seq<seq))return; if(s.seq)seq=s.seq;" +
            "    const cw=getWatchId(); if(s.watch_id&&cw&&s.watch_id!==cw){location.href='https://www.netflix.com/watch/'+s.watch_id;return;}" +
            "    const v=document.querySelector('video'); if(!v)return;" +
            "    const now=Date.now(), el=s.playing?Math.max(0,(now-(srvMs||s.updated_at_ms||now))/1000):0;" +
            "    const exp=(s.position_secs||0)+el*(s.playback_rate||1), drift=exp-v.currentTime;" +
            "    remoteUntil=now+750;" +
            "    const p=getPlayer();" +
            "    if(Math.abs(drift)>0.65){if(p&&p.seek)p.seek(Math.max(0,Math.round(exp*1000)));else v.currentTime=Math.max(0,exp);}" +
            "    if(s.playing&&v.paused){if(p&&p.play)p.play();else v.play().catch(()=>{});}" +
            "    else if(!s.playing&&!v.paused){if(p&&p.pause)p.pause();else v.pause();}" +
            "    stEl.textContent='● Sala '+window.__CJ_ROOM+' ('+Math.round(Math.abs(drift)*1000)+' ms)';" +
            "  }" +
            "  function emit(){if(Date.now()<remoteUntil)return;const v=document.querySelector('video');if(!v)return;seq++;pub({type:'sync_state',sender:'Android',server_time_ms:Date.now(),state:{url:location.href,watch_id:getWatchId(),title:document.title.replace(' - Netflix',''),playing:!v.paused,position_secs:v.currentTime||0,duration_secs:v.duration||3420,playback_rate:v.playbackRate||1,updated_at_ms:Date.now(),control_mode:'both',seq}});}" +
            "  setInterval(()=>{const v=document.querySelector('video');if(v&&!v.__cjH){v.__cjH=true;v.addEventListener('play',emit);v.addEventListener('pause',emit);v.addEventListener('seeked',emit);}},1000);" +
            "  function connect(){" +
            "    if(ws){try{ws.close();}catch(_){}}" +
            "    ws=new WebSocket(BROKERS[bIdx++%BROKERS.length],['mqtt']); ws.binaryType='arraybuffer';" +
            "    ws.onopen=()=>{ws.send(pk(0x10,[es('MQTT'),new Uint8Array([4,2,0,45]),es('cj-'+ORIGIN+'-'+(Date.now()%9999))]));};" +
            "    ws.onmessage=(ev)=>{const d=new Uint8Array(ev.data);let i=0;while(i<d.length){const pt=d[i++]>>4;let m=1,r=0;while(i<d.length){const b=d[i++];r+=(b&127)*m;if((b&128)===0)break;m*=128;}const pay=d.subarray(i,i+r);i+=r;if(pt===2){ws.send(pk(0x82,[new Uint8Array([0,1]),es('cinejuntos/v1/rooms/'+window.__CJ_ROOM),new Uint8Array([0])]));stEl.textContent='● Sala '+window.__CJ_ROOM+' · Chile ↔ CO';clearInterval(pingT);pingT=setInterval(()=>{if(ws.readyState===1)ws.send(new Uint8Array([0xc0,0]));},20000);}else if(pt===3){const tl=(pay[0]<<8)|pay[1];try{const e=JSON.parse(du(pay.subarray(2+tl)));if(e&&e.origin!==ORIGIN&&e.msg){if(e.msg.type==='sync_state')applyState(e.msg.state,e.msg.server_time_ms);else if(e.msg.type==='chat'&&e.msg.text!=='__COUNTDOWN_321__')addMsg(e.msg.sender||'Pareja',e.msg.text);}}catch(_){}}}};" +
            "    ws.onclose=()=>{clearInterval(pingT);setTimeout(connect,2500);};" +
            "    ws.onerror=()=>{try{ws.close();}catch(_){}};" +
            "  }" +
            "  window.__CJ_RECONNECT=(r)=>{window.__CJ_ROOM=r;connect();};" +
            "  pill.querySelector('#cjm-btn').onclick=()=>{const t=inEl.value.trim();if(!t)return;inEl.value='';addMsg('Tú',t);pub({type:'chat',sender:'Móvil',text:t,timestamp:''});};" +
            "  connect();" +
            "})();";
        webView.evaluateJavascript(js, null);
    }
}
