(() => {
 "use strict";
 const BASE="http://192.168.1.1";
 const endpoints=[
 ["سیگنال و آیکون‌ها","/cgi-bin/topicons.cgi?Command=getTopIcons"],
 ["اطلاعات سیستم و باندهای پشتیبانی‌شده","/cgi-bin/systeminfo.cgi?Command=GetSetting"],
 ["وضعیت LTE و Wi-Fi","/cgi-bin/wirelessstatus.cgi?Command=GetWireless"],
 ["وضعیت شبکه محلی","/cgi-bin/laninfo.cgi?Command=getLocalNetworkStatusASP"],
 ["وضعیت لینک LAN","/cgi-bin/laninfo.cgi?Command=getLocalNetworkLinkStatus"],
 ["اطلاعات اینترنت و APN","/cgi-bin/pdn_info.cgi?Command=getPDNInfo"],
 ["سرعت و ترافیک","/cgi-bin/throughput.cgi?Command=getThroughput"]
 ];
 const $=id=>document.getElementById(id), log=[];
 const DIAGNOSTIC_BUILD="2026.12.27-diag5";
 const put=(id,v)=>{const e=$(id);if(e&&v!==undefined&&v!==null&&String(v).trim()!=="")e.textContent=String(v);};
 function parseXml(body){
  if(!body||!body.trim())return null;
  const d=new DOMParser().parseFromString(body,"text/xml");
  if(d.querySelector("parsererror")||!d.documentElement||/^(HTML|!DOCTYPE)/i.test(d.documentElement.nodeName))return null;
  const o={};d.querySelectorAll("*").forEach(n=>{if(!n.children.length&&n.textContent.trim())o[n.tagName.toUpperCase()]=n.textContent.trim();});
  return Object.keys(o).length?o:null;
 }
 function find(o,n){for(const x of n){const k=Object.keys(o).find(y=>y===x.toUpperCase());if(k&&o[k]!=="")return o[k];}return"";}
 function bandsFromExplicitText(raw){if(!raw)return[];const m=[...String(raw).matchAll(/(?:LTE\s*)?B(?:AND\s*)?(\d{1,2})/gi)];return [...new Set(m.map(x=>"B"+x[1]))];}
 function showBands(list){const box=$("supported-bands");box.replaceChildren();if(!list.length){box.textContent="داده دریافت شد، اما قالب NVM_BAND_SUPPORT برای تبدیل مطمئن به نام باند هنوز تأیید نشده است.";return;}list.forEach(v=>{const e=document.createElement("span");e.className="band-chip";e.textContent=v;box.appendChild(e);});}
 function logLine(label,state){log.push({label,state});const row=document.createElement("div");row.textContent=label+" — "+state;$("endpoint-log").appendChild(row);}
 async function read(label,path){
  try{
   const r=await fetch(BASE+path,{method:"GET",credentials:"include",cache:"no-store"});
   const cookie=r.headers.get("X-Sadi-Cookie-Present")==="true";
   const login=r.headers.get("X-Sadi-Login-Redirect")==="true";
   const bridgeHeader=r.headers.has("X-Sadi-Cookie-Present");
   if(login){
    logLine(label,bridgeHeader
      ? (cookie?"درخواست در نشست مشترک WebView به صفحه ورود هدایت شد؛ کوکی نشست موجود است.":"درخواست به صفحه ورود هدایت شد و کوکی نشست موجود نیست.")
      : "درخواست به صفحه ورود هدایت شد؛ سربرگ تشخیصی پل دریافت نشد.");
    return{};
   }
   if(r.status===303){
    const state=!bridgeHeader?"HTTP 303 — پاسخ تشخیصی پل اندروید دریافت نشد؛ وضعیت نسخه/پل در سربرگ گزارش آمده است.":
      (login?"مودم مسیر ورود را برگرداند. ":"مودم به مسیر دیگری هدایت کرد. ")+
      (cookie?"کوکی نشست همراه درخواست ارسال شده بود؛ بااین‌حال مودم آن را برای این درخواست نپذیرفت یا نشست کامل نیست.":"هیچ کوکی نشستی همراه درخواست ارسال نشده بود؛ ورود در پنل مودم و ذخیره نشست را بررسی می‌کنیم.");
    logLine(label,state);return{};
   }
   if(!r.ok){logLine(label,"خطای HTTP "+r.status);return{};}
   const body=await r.text(), parsed=parseXml(body);
   if(!parsed){logLine(label,"پاسخ خالی یا نامعتبر (XML قابل‌خواندن نیست)");return{};}
   logLine(label,"پاسخ XML دریافت شد");return parsed;
  }catch(e){
   const state=e&&e.name==="TypeError"?"خطای شبکه یا محدودیت دسترسی مرورگر (جزئیات دقیق در مرورگر قابل تشخیص نیست)":"خطا هنگام درخواست؛ نوع خطا: "+(e&&e.name==="AbortError"?"مهلت درخواست":"نامشخص");
   logLine(label,state);return{};
  }
 }
 function apply(all){
  const o=Object.assign({},...all), fields={
   "signal-quality":["SINR","CINR","LTE_SINR"],rsrp:["RSRP","LTE_RSRP"],rsrq:["RSRQ","LTE_RSRQ"],
   rssi:["RSSI","LTE_RSSI"],sinr:["SINR","CINR","LTE_SINR"],pci:["PCI","LTE_PCI"],
   "cell-id":["CELL_ID","CELLID","LTE_CELL_ID"],earfcn:["EARFCN","LTE_EARFCN"],"lte-band":["LTE_BAND","BAND","BAND_NAME"],
   cqi:["CQI","LTE_CQI"],bandwidth:["BANDWIDTH","LTE_BANDWIDTH"],ca:["CA","CA_STATUS","SCC"],
   "tx-power":["TX_POWER","TXPOWER"],"sim-state":["SIM_STATUS","SIM_STATE"],plmn:["PLMN","OPERATOR"],
   "rrc-state":["RRC_STATE","RRC"],"rrc-state-2":["RRC_STATE","RRC"],"wan-ip":["WAN_IP","IP_ADDRESS"],
   apn:["APN"],firmware:["FIRMWARE_VERSION","FW_VERSION","SOFTWARE_VERSION"],
   "download-speed":["DOWNLOAD_SPEED","DL_RATE","DOWNLINK"],"upload-speed":["UPLOAD_SPEED","UL_RATE","UPLINK"]
  };
  Object.entries(fields).forEach(([id,n])=>put(id,find(o,n)));
  put("rsrp-2",find(o,["RSRP","LTE_RSRP"]));put("rsrq-2",find(o,["RSRQ","LTE_RSRQ"]));
  const s=find(o,["SINR","CINR","LTE_SINR"]);if(s!==""&&Number.isFinite(Number(s)))$("signal-meter").style.width=Math.max(0,Math.min(100,(Number(s)+10)*4))+"%";
  const raw=find(o,["NVM_BAND_SUPPORT","LTE_BAND_SUPPORT","BAND_SUPPORT"]);if(raw)showBands(bandsFromExplicitText(raw));
  $("connection-label").textContent=Object.keys(o).length?"داده از مودم دریافت شد":"پاسخ قابل استفاده دریافت نشد";
 }
 function reportText(){
  const lines=["SADI Mobinnet Manager — گزارش امن عیب‌یابی","نسخه تشخیصی: "+DIAGNOSTIC_BUILD,"پل اندروید: "+(window.SADI_NATIVE_BRIDGE_STATUS||"بارگذاری‌نشده")+" / "+(window.SADI_NATIVE_BRIDGE_BUILD||"نامشخص"),"زمان: "+new Date().toLocaleString("fa-IR"),"نتایج درخواست‌های خواندنی:"];
  log.forEach(x=>lines.push("• "+x.label+" — "+x.state));
  lines.push("یادآوری: مقادیر مودم، پاسخ خام، نشانی درخواست، کوکی و توکن نشست در این گزارش درج نمی‌شوند.");
  return lines.join("\n");
 }
 async function copyReport(){
  const btn=$("copy-diagnostics-btn"),status=$("copy-status"),value=reportText();
  btn.disabled=true;status.textContent="در حال کپی…";
  try{
   if(navigator.clipboard&&navigator.clipboard.writeText){await navigator.clipboard.writeText(value);}
   else{
    const area=document.createElement("textarea");area.value=value;area.setAttribute("readonly","");
    area.style.position="fixed";area.style.opacity="0";document.body.appendChild(area);area.select();
    const copied=document.execCommand("copy");area.remove();if(!copied)throw new Error("clipboard unavailable");
   }
   status.textContent="گزارش عیب‌یابی با موفقیت کپی شد.";
  }catch(_){status.textContent="کپی خودکار ممکن نشد؛ مرورگر اجازه دسترسی به کلیپ‌بورد نداد.";}
  finally{btn.disabled=false;}
 }
 async function refresh(){
  const b=$("refresh-btn");b.disabled=true;b.textContent="در حال بررسی…";log.length=0;$("endpoint-log").replaceChildren();$("copy-status").textContent="";
  $("diagnostic-message").textContent="در حال خواندن وضعیت مودم؛ فقط درخواست‌های GET ارسال می‌شوند.";
  const data=[];\n  for(const item of endpoints.slice(0,1)){data.push(await read(item[0],item[1]));}\n  apply(data);
  const ok=log.some(x=>x.state==="پاسخ XML دریافت شد");
  put("last-update","آخرین بررسی: "+new Date().toLocaleString("fa-IR"));
  $("diagnostic-message").textContent=ok?"حداقل یک پاسخ XML دریافت شد؛ وضعیت هر درخواست در گزارش آمده است.":"هیچ پاسخ XML قابل‌استفاده‌ای دریافت نشد؛ جزئیات امن هر درخواست در گزارش آمده است.";
  b.disabled=false;b.textContent="↻ بروزرسانی اطلاعات";
 }
 $("refresh-btn").addEventListener("click",refresh);
 $("copy-diagnostics-btn").addEventListener("click",copyReport);
 if("serviceWorker"in navigator&&location.protocol.startsWith("http"))navigator.serviceWorker.register("./sw.js").catch(()=>{});
})();
