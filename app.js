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
 const put=(id,v)=>{const e=$(id);if(e&&v!==undefined&&v!==null&&String(v).trim()!=="")e.textContent=String(v);};
 function xmlValues(s){const d=new DOMParser().parseFromString(s,"text/xml");if(d.querySelector("parsererror"))return{};const o={};d.querySelectorAll("*").forEach(n=>{if(!n.children.length&&n.textContent.trim())o[n.tagName.toUpperCase()]=n.textContent.trim();});return o;}
 function find(o,n){for(const x of n){const k=Object.keys(o).find(y=>y===x.toUpperCase());if(k&&o[k]!=="")return o[k];}return"";}
 function bandsFromExplicitText(raw){if(!raw)return[];const m=[...String(raw).matchAll(/(?:LTE\s*)?B(?:AND\s*)?(\d{1,2})/gi)];return [...new Set(m.map(x=>"B"+x[1]))];}
 function showBands(list){const box=$("supported-bands");box.replaceChildren();if(!list.length){box.textContent="داده دریافت شد، اما قالب NVM_BAND_SUPPORT برای تبدیل مطمئن به نام باند هنوز تأیید نشده است.";return;}list.forEach(v=>{const e=document.createElement("span");e.className="band-chip";e.textContent=v;box.appendChild(e);});}
 function logLine(label,state){log.push(label+" — "+state);$("endpoint-log").innerHTML=log.map(x=>"<div>"+x.replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]))+"</div>").join("");}
 async function read(label,path){try{const r=await fetch(BASE+path,{method:"GET",credentials:"include",cache:"no-store"});if(!r.ok){logLine(label,"HTTP "+r.status);return{};}const body=await r.text();logLine(label,"پاسخ دریافت شد");return xmlValues(body);}catch(e){logLine(label,e&&e.name==="TypeError"?"دسترسی مرورگر مسدود شد (CORS / Mixed Content / Private Network Access)":String(e));return{};}}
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
 async function refresh(){
  const b=$("refresh-btn");b.disabled=true;b.textContent="در حال بررسی…";log.length=0;$("endpoint-log").replaceChildren();
  $("diagnostic-message").textContent="در حال خواندن وضعیت مودم؛ فقط درخواست‌های GET ارسال می‌شوند.";
  const data=await Promise.all(endpoints.map(x=>read(x[0],x[1])));apply(data);
  const ok=log.some(x=>x.includes("پاسخ دریافت شد"));
  put("last-update","آخرین بررسی: "+new Date().toLocaleString("fa-IR"));
  $("diagnostic-message").textContent=ok?"پاسخ اولیه دریافت شد؛ برای تطبیق دقیق فیلدها باید نمونه XML همین Firmware بررسی شود.":"مرورگر ممکن است دسترسی مستقیم به IP محلی مودم را مسدود کرده باشد؛ در این صورت رابط وب را با پوسته اندرویدی سبک متصل می‌کنیم.";
  b.disabled=false;b.textContent="↻ بروزرسانی اطلاعات";
 }
 $("refresh-btn").addEventListener("click",refresh);
 if("serviceWorker"in navigator&&location.protocol.startsWith("http"))navigator.serviceWorker.register("./sw.js").catch(()=>{});
})();