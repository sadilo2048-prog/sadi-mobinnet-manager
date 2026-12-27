(() => {
 "use strict";
 const BASE = "http://192.168.1.1";
 const endpoints = [
  ["سیگنال و آیکون‌ها","/cgi-bin/topicons.cgi?Command=getTopIcons"],
  ["اطلاعات سیستم و باندهای پشتیبانی‌شده","/cgi-bin/systeminfo.cgi?Command=GetSetting"],
  ["وضعیت LTE و Wi-Fi","/cgi-bin/wirelessstatus.cgi?Command=GetWireless"],
  ["وضعیت شبکه محلی","/cgi-bin/laninfo.cgi?Command=getLocalNetworkStatusASP"],
  ["وضعیت لینک LAN","/cgi-bin/laninfo.cgi?Command=getLocalNetworkLinkStatus"],
  ["اطلاعات اینترنت و APN","/cgi-bin/pdn_info.cgi?Command=getPDNInfo"],
  ["سرعت و ترافیک","/cgi-bin/throughput.cgi?Command=getThroughput"]
 ];
 const $ = id => document.getElementById(id);
 const log = [];
 const put = (id,value) => { const el=$(id); if(el && value!==undefined && value!==null && String(value).trim()!=="") el.textContent=String(value); };
 const clean = v => String(v ?? "").trim().replace(/^\s+|\s+$/g,"");
 function xmlValues(text) {
  const doc = new DOMParser().parseFromString(text,"text/xml");
  if(doc.querySelector("parsererror")) return {};
  const out={};
  doc.querySelectorAll("*").forEach(n=>{
   if(n.children.length===0 && n.textContent.trim()) out[n.tagName.toUpperCase()] = clean(n.textContent);
  });
  return out;
 }
 function find(o,names) {
  const keys=Object.keys(o);
  for(const name of names){const k=keys.find(x=>x===name.toUpperCase());if(k && o[k]!== "") return o[k];}
  return "";
 }
 function bandNames(raw) {
  if(!raw) return [];
  const s=String(raw);
  const found=[...s.matchAll(/(?:LTE\s*)?B(?:AND\s*)?(\d{1,2})/gi)].map(m=>"B"+m[1]);
  if(found.length) return [...new Set(found)];
  const n=Number(s);
  if(Number.isFinite(n) && n>0 && n<65536){
   const bits=[];for(let i=0;i<16;i++) if(n & (1<<i)) bits.push("B"+(i+1));
   return bits;
  }
  return [];
 }
 function showBands(bands) {
  const box=$("supported-bands"); if(!box)return;
  box.innerHTML="";
  if(!bands.length){box.textContent="پاسخ مودم دریافت شد، اما قالب فهرست باندها هنوز شناسایی نشده است.";return;}
  bands.forEach(b=>{const el=document.createElement("span");el.className="band-chip";el.textContent=b;box.appendChild(el);});
 }
 function logLine(label,state){log.push(label+" — "+state);$("endpoint-log").innerHTML=log.map(x=>"<div>"+x.replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]))+"</div>").join("");}
 async function readEndpoint(label,path){
  try{
   const response=await fetch(BASE+path,{method:"GET",credentials:"include",cache:"no-store"});
   if(!response.ok){logLine(label,"HTTP "+response.status);return {};}
   const body=await response.text();logLine(label,"پاسخ دریافت شد");
   return xmlValues(body);
  }catch(err){
   const msg=(err && err.name==="TypeError")?"مرورگر دسترسی شبکه را مسدود کرد (احتمال CORS / Mixed Content / Private Network Access)":String(err);
   logLine(label,msg);return {};
  }
 }
 function applyData(all){
  const merged=Object.assign({},...all);
  const map={
   "signal-quality":["SINR","CINR","LTE_SINR"],rsrp:["RSRP","LTE_RSRP"],rsrq:["RSRQ","LTE_RSRQ"],
   rssi:["RSSI","LTE_RSSI"],sinr:["SINR","CINR","LTE_SINR"],pci:["PCI","LTE_PCI"],
   "cell-id":["CELL_ID","CELLID","LTE_CELL_ID"],earfcn:["EARFCN","LTE_EARFCN"],"lte-band":["LTE_BAND","BAND","BAND_NAME"],
   cqi:["CQI","LTE_CQI"],bandwidth:["BANDWIDTH","LTE_BANDWIDTH"],ca:["CA","CA_STATUS","SCC"],
   "tx-power":["TX_POWER","TXPOWER"],"sim-state":["SIM_STATUS","SIM_STATE"],plmn:["PLMN","OPERATOR"],
   "rrc-state":["RRC_STATE","RRC"],"rrc-state-2":["RRC_STATE","RRC"],"wan-ip":["WAN_IP","IP_ADDRESS"],
   apn:["APN"],firmware:["FIRMWARE_VERSION","FW_VERSION","SOFTWARE_VERSION"],
   "download-speed":["DOWNLOAD_SPEED","DL_RATE","DOWNLINK"],"upload-speed":["UPLOAD_SPEED","UL_RATE","UPLINK"]
  };
  Object.entries(map).forEach(([id,names])=>put(id,find(merged,names)));
  put("rsrp-2",find(merged,["RSRP","LTE_RSRP"]));put("rsrq-2",find(merged,["RSRQ","LTE_RSRQ"]));
  const sinr=Number(find(merged,["SINR","CINR","LTE_SINR"]));
  if(Number.isFinite(sinr)) $("signal-meter").style.width=Math.max(0,Math.min(100,(sinr+10)*4))+"%";
  const rawBand=find(merged,["NVM_BAND_SUPPORT","LTE_BAND_SUPPORT","BAND_SUPPORT"]);
  if(rawBand) showBands(bandNames(rawBand));
  $("connection-label").textContent=Object.keys(merged).length?"داده از مودم دریافت شد":"پاسخ قابل استفاده دریافت نشد";
 }
 async function refresh(){
  const btn=$("refresh-btn");btn.disabled=true;btn.textContent="در حال بررسی…";log.length=0;$("endpoint-log").innerHTML="";
  $("diagnostic-message").textContent="در حال تلاش برای خواندن اطلاعات مودم؛ هیچ درخواست تغییردهنده‌ای ارسال نمی‌شود.";
  const results=await Promise.all(endpoints.map(([label,path])=>readEndpoint(label,path)));
  applyData(results);
  const ok=log.some(x=>x.includes("پاسخ دریافت شد"));
  put("last-update", "آخرین بررسی: "+new Date().toLocaleString("fa-IR"));
  $("diagnostic-message").textContent=ok?"پاسخ اولیه دریافت شد. اگر بعضی فیلدها خالی‌اند، باید قالب XML واقعی مودم بررسی شود.":"اتصال مستقیم از این صفحه ممکن است به‌دلیل سیاست امنیتی مرورگر مسدود باشد. برای اتصال پایدار احتمالاً به پوسته اندرویدی سبک یا واسط محلی نیاز داریم.";
  btn.disabled=false;btn.textContent="↻ بروزرسانی اطلاعات";
 }
 $("refresh-btn").addEventListener("click",refresh);
 if("serviceWorker" in navigator && location.protocol.startsWith("http")) navigator.serviceWorker.register("./sw.js").catch(()=>{});
})();