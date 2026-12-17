export type Timestamp = bigint;
export type ListId = bigint;
export type ChannelId = bigint;
export type CategoryId = bigint;
export interface ParsedChannel { url:string; tvgId:string; referrer?:string; logo:string; name:string; groupTitle:string; userAgent?:string }
export interface ChannelHeaders { userAgent:string; referrer:string }
export interface Channel { id:ChannelId; url:string; categoryId:CategoryId; tvgId:string; categoryName:string; logo:string; name:string; headers:ChannelHeaders; listId:ListId }
export interface Category { id:CategoryId; name:string; channelCount:bigint; listId:ListId }
export interface ListInfo { id:ListId; status:ListStatus; kind:ListKind; name:string; channelCount:bigint; lastUpdated?:Timestamp; serverUrl:string; categoryCount:bigint; lastError?:string }
export interface CatalogSummary { hasGuide:boolean; channelCount:bigint; lastUpdated?:Timestamp; listCount:bigint; hasPlaylistUrl:boolean; categoryCount:bigint; playlistName:string }
export interface PlaylistConfig { defaultReferrer?:string; playlistUrl:string; defaultUserAgent?:string; guideUrl?:string; playlistName:string }
export interface EpgProgramme { title:string; channelTvgId:string; stop:Timestamp; description:string; start:Timestamp }
export interface ChannelEpg { channelTvgId:string; next?:EpgProgramme; current?:EpgProgramme }
export type EpgStatus = {__kind__:"noGuide";noGuide:null}|{__kind__:"guideAvailable";guideAvailable:{lastUpdated:Timestamp;programmeCount:bigint}}
export interface EpgChannelResult { epg?:ChannelEpg; status:EpgStatus }
export type AdminError = {__kind__:"invalidM3uContent";invalidM3uContent:string}|{__kind__:"downloadFailed";downloadFailed:string}|{__kind__:"emptyPlaylist";emptyPlaylist:null}|{__kind__:"invalidUrl";invalidUrl:string}|{__kind__:"xtreamUnreachable";xtreamUnreachable:string}|{__kind__:"xtreamAuthFailed";xtreamAuthFailed:string}|{__kind__:"listNotFound";listNotFound:ListId}|{__kind__:"invalidPin";invalidPin:null}|{__kind__:"parseFailed";parseFailed:string}|{__kind__:"tooLarge";tooLarge:string}|{__kind__:"invalidXtreamUrl";invalidXtreamUrl:string}|{__kind__:"tooManyLists";tooManyLists:bigint}
export type ListResult={__kind__:"ok";ok:ListInfo}|{__kind__:"err";err:AdminError};
export type PinResult={__kind__:"ok";ok:null}|{__kind__:"err";err:AdminError};
export type AdminResult={__kind__:"ok";ok:CatalogSummary}|{__kind__:"err";err:AdminError};
export enum ListKind { xtream="xtream", m3uUrl="m3uUrl", m3uFile="m3uFile" }
export enum ListStatus { error="error", ready="ready" }
export enum UserRole { admin="admin", user="user", guest="guest" }

type StoredList={id:string;name:string;kind:ListKind;serverUrl:string;channels:ParsedChannel[];guideUrl?:string;username?:string;password?:string;updated:number};
type Stored={lists:StoredList[];pin:string;epg:Record<string,EpgProgramme[]>};
const KEY="pampatv.local.v1";
const empty=():Stored=>({lists:[],pin:"",epg:{}});
function load():Stored { try { const raw=localStorage.getItem(KEY); if(!raw)return empty(); const v=JSON.parse(raw,(_k,value)=>value&&typeof value==="object"&&"__pampaBigInt" in value?BigInt(value.__pampaBigInt):value); return {...empty(),...v}; } catch { return empty(); } }
function save(v:Stored){localStorage.setItem(KEY,JSON.stringify(v,(_k,value)=>typeof value==="bigint"?{__pampaBigInt:value.toString()}:value));}
function parseM3u(text:string):ParsedChannel[]{
 const lines=text.replace(/^\uFEFF/,"").split(/\r?\n/); const out:ParsedChannel[]=[]; let meta="";
 for(const raw of lines){const line=raw.trim();if(!line)continue;if(line.startsWith("#EXTINF")){meta=line;continue;}if(line.startsWith("#"))continue;
 const attr=(key:string)=>meta.match(new RegExp(`${key}=["']([^"']*)["']`,"i"))?.[1]??"";
 const title=meta.includes(",")?meta.slice(meta.lastIndexOf(",")+1).trim():"Canal";
 out.push({url:line,tvgId:attr("tvg-id"),logo:attr("tvg-logo"),groupTitle:attr("group-title")||"Otros",name:title||"Canal"});meta="";
 } return out;
}
function allChannels(s=load()):Channel[]{let id=0;const categoryIds=new Map<string,bigint>();return s.lists.flatMap(l=>l.channels.map(c=>{const group=c.groupTitle||"Otros";const key=`${l.id}:${group}`;if(!categoryIds.has(key))categoryIds.set(key,BigInt(categoryIds.size+1));return{id:BigInt(++id),url:c.url,categoryId:categoryIds.get(key)!,tvgId:c.tvgId,categoryName:group,logo:c.logo,name:c.name,headers:{userAgent:c.userAgent??"",referrer:c.referrer??""},listId:BigInt(l.id)}}));}
function hash(s:string){let h=0;for(let i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))>>>0;return h;}
function listInfo(l:StoredList):ListInfo{const cats=new Set(l.channels.map(c=>c.groupTitle||"Otros"));return{id:BigInt(l.id),status:ListStatus.ready,kind:l.kind,name:l.name,channelCount:BigInt(l.channels.length),lastUpdated:BigInt(l.updated)*1000000n,serverUrl:l.serverUrl,categoryCount:BigInt(cats.size)}}
function summary(s=load()):CatalogSummary{const channels=s.lists.reduce((n,l)=>n+l.channels.length,0);const cats=new Set(s.lists.flatMap(l=>l.channels.map(c=>c.groupTitle||"Otros")));return{hasGuide:Object.keys(s.epg).length>0||s.lists.some(l=>!!l.guideUrl),channelCount:BigInt(channels),lastUpdated:BigInt(Math.max(0,...s.lists.map(l=>l.updated)))*1000000n,listCount:BigInt(s.lists.length),hasPlaylistUrl:s.lists.some(l=>!!l.serverUrl),categoryCount:BigInt(cats.size),playlistName:s.lists[0]?.name??"PampaTV"}}
function okPin():boolean{return true}
function parseXmltv(xml:string):Record<string,EpgProgramme[]>{const doc=new DOMParser().parseFromString(xml,"application/xml");const result:Record<string,EpgProgramme[]>={};for(const n of Array.from(doc.querySelectorAll("programme"))){const id=n.getAttribute("channel")||"";const parse=(v:string|null)=>{if(!v)return 0;const m=v.match(/^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})/);return m?Date.UTC(+m[1],+m[2]-1,+m[3],+m[4],+m[5],+m[6]):Date.parse(v)};const p={title:n.querySelector("title")?.textContent||"Sin título",description:n.querySelector("desc")?.textContent||"",channelTvgId:id,start:BigInt(parse(n.getAttribute("start")))*1000000n,stop:BigInt(parse(n.getAttribute("stop")))*1000000n};(result[id]??=[]).push(p);}return result}
async function fetchText(url:string){const r=await fetch(url);if(!r.ok)throw new Error(`HTTP ${r.status}`);return r.text()}

/** Agrega la lista argentina incluida en la app la primera vez que se inicia. */
export async function initializeDefaultPlaylist(): Promise<void> {
  const DEFAULT_LIST_ID = "2026121701";
  const current = load();
  if (current.lists.some((list) => list.id === DEFAULT_LIST_ID)) return;
  try {
    const response = await fetch(`${import.meta.env.BASE_URL}Canales_Argentina.m3u8`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const content = await response.text();
    const channels = parseM3u(content);
    if (channels.length === 0) throw new Error("La lista incluida no contiene canales válidos");
    const latest = load();
    if (latest.lists.some((list) => list.id === DEFAULT_LIST_ID)) return;
    latest.lists.unshift({
      id: DEFAULT_LIST_ID,
      name: "Canales de Argentina",
      kind: ListKind.m3uFile,
      serverUrl: "",
      channels,
      updated: Date.now(),
    });
    save(latest);
  } catch (error) {
    console.warn("No se pudo cargar la lista argentina incluida:", error);
  }
}

export const localBackend={
 async getCatalogSummary(){return summary()},
 async listCategories(listId:ListId|null){const ch=allChannels().filter(c=>listId===null||c.listId===listId);const m=new Map<string,Category>();for(const c of ch){const key=`${c.listId}:${c.categoryName}`;const old=m.get(key);if(old)old.channelCount++;else m.set(key,{id:c.categoryId,name:c.categoryName,channelCount:1n,listId:c.listId});}return [...m.values()]},
 async listChannels(categoryId:CategoryId|null,listId:ListId|null){return allChannels().filter(c=>(categoryId===null||c.categoryId===categoryId)&&(listId===null||c.listId===listId))},
 async getChannel(id:ChannelId){return allChannels().find(c=>c.id===id)??null},
 async listPlaylists(){return load().lists.map(listInfo)},
 async getEpgStatus(){const s=load();const count=Object.values(s.epg).reduce((n,a)=>n+a.length,0);return count?{__kind__:"guideAvailable" as const,guideAvailable:{lastUpdated:BigInt(Date.now())*1000000n,programmeCount:BigInt(count)}}:{__kind__:"noGuide" as const,noGuide:null}},
 async getChannelEpg(tvgId:string){const s=load();const now=Date.now();const arr=s.epg[tvgId]??[];const current=arr.find(p=>Number(p.start/1000000n)<=now&&Number(p.stop/1000000n)>now);const next=arr.find(p=>Number(p.start/1000000n)>now);return{status:await this.getEpgStatus(),epg:arr.length?{channelTvgId:tvgId,current,next}:undefined}},
 async addM3uList(_pin:string,name:string,channels:ParsedChannel[],guideUrl:string|null,defaultUserAgent:string|null,defaultReferrer:string|null):Promise<ListResult>{if(!channels.length)return{__kind:"err",err:{__kind:"emptyPlaylist",emptyPlaylist:null}};const s=load();const id=String(Date.now());s.lists.push({id,name,kind:ListKind.m3uFile,serverUrl:"",channels:channels.map(c=>({...c,userAgent:c.userAgent||defaultUserAgent||undefined,referrer:c.referrer||defaultReferrer||undefined})),guideUrl:guideUrl||undefined,updated:Date.now()});save(s);if(guideUrl)void this.refreshGuide("");return{__kind:"ok",ok:listInfo(s.lists[s.lists.length-1])}},
 async savePlaylist(_pin:string,cfg:PlaylistConfig):Promise<AdminResult>{try{const text=await fetchText(cfg.playlistUrl);const channels=parseM3u(text);if(!channels.length)return{__kind:"err",err:{__kind:"emptyPlaylist",emptyPlaylist:null}};const s=load();s.lists.push({id:String(Date.now()),name:cfg.playlistName,kind:ListKind.m3uUrl,serverUrl:cfg.playlistUrl,channels:channels.map(c=>({...c,userAgent:c.userAgent||cfg.defaultUserAgent,referrer:c.referrer||cfg.defaultReferrer})),guideUrl:cfg.guideUrl,updated:Date.now()});save(s);return{__kind:"ok",ok:summary(s)}}catch(e){return{__kind:"err",err:{__kind:"downloadFailed",downloadFailed:e instanceof Error?e.message:"No se pudo descargar. El servidor puede bloquear CORS."}}}},
 async addXtreamList(_pin:string,name:string,serverUrl:string,username:string,password:string):Promise<ListResult>{try{const base=serverUrl.replace(/\/+$/,"");const u=`${base}/player_api.php?username=${encodeURIComponent(username)}&password=${encodeURIComponent(password)}&action=get_live_streams`;const data=await fetch(u).then(r=>{if(!r.ok)throw Error(`HTTP ${r.status}`);return r.json()});if(!Array.isArray(data))throw Error("Respuesta Xtream inválida");const channels:ParsedChannel[]=data.map((x:any)=>({url:`${base}/live/${encodeURIComponent(username)}/${encodeURIComponent(password)}/${x.stream_id}.${x.container_extension||"ts"}`,tvgId:x.epg_channel_id||"",logo:x.stream_icon||"",name:x.name||"Canal",groupTitle:x.category_name||"Otros"}));const s=load();s.lists.push({id:String(Date.now()),name,kind:ListKind.xtream,serverUrl:base,username,password,channels,updated:Date.now()});save(s);return{__kind:"ok",ok:listInfo(s.lists[s.lists.length-1])}}catch(e){return{__kind:"err",err:{__kind:"xtreamUnreachable",xtreamUnreachable:e instanceof Error?e.message:"No se pudo conectar. Puede ser CORS."}}}},
 async deleteList(_pin:string,id:ListId):Promise<PinResult>{const s=load();s.lists=s.lists.filter(l=>BigInt(l.id)!==id);save(s);return{__kind:"ok",ok:null}},
 async refreshXtreamList(_pin:string,id:ListId):Promise<ListResult>{const l=load().lists.find(x=>BigInt(x.id)===id);return l?{__kind:"ok",ok:listInfo(l)}:{__kind:"err",err:{__kind:"listNotFound",listNotFound:id}}},
 async changePin(){return{__kind:"ok",ok:null}},
 async refreshGuide(_pin:string){const s=load();for(const l of s.lists){if(l.guideUrl){try{const xml=await fetchText(l.guideUrl);s.epg={...s.epg,...parseXmltv(xml)}}catch{}}}save(s);return this.getEpgStatus()},
 async isCallerAdmin(){return true},
 async getCallerUserRole(){return UserRole.admin},
 async _initialize_access_control(){},
 async _internet_identity_sign_in_start(){return new Uint8Array()},
 async _internet_identity_sign_in_finish(){return{__kind:"ok",ok:null}},
 async assignCallerUserRole(){},
 async execute(){return{hasMore:false,rows:[]}},
 async getApiDoc(){return "PampaTV local"},
 async schema(){return "{}"},
 async transform(input:any){return input.response}
};
