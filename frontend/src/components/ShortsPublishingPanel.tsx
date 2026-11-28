import {useEffect,useRef,useState} from 'react';
import {Check,Copy,Download,RefreshCw,X} from 'lucide-react';
import {directorMutation} from '../auth/localSession';
import {publicationColumns,publicationPage} from '../lib/distributionPublication';
import '../styles/episodeDistributionStudio.css';

type Metadata={revision:number;title:string;description:string;hashtags:string;priority:number|null;launchDay:number|null;approved:boolean};
type Short={reelId:string;sourceTitle:string;verticalSha256:string;frames:number;videoUrl:string;metadata:Metadata};
type View={episodeKey:string;relatedTitle:string;publicVideoUrl:string|null;items:Short[]};
const duration=(frames:number)=>{const s=Math.ceil(frames/30);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');};
const day=(n:number|null)=>n===null?'Not planned':n===0?'Launch day':'Day +'+n;
const errorText=(e:unknown)=>e instanceof Error?e.message:String(e);
async function read(r:Response):Promise<View>{
  if(!r.ok)throw Error('Request failed ('+r.status+'). '+(await r.text()).slice(0,250));
  if(!(r.headers.get('content-type')||'').includes('application/json'))throw Error('Sign in again.');
  return r.json() as Promise<View>;
}
export function ShortsPublishingPanel({root}:{root:string}){
  const [data,setData]=useState<View|null>(null),[error,setError]=useState(''),[notice,setNotice]=useState(''),[busy,setBusy]=useState(false);
  const [selectedId,setSelectedId]=useState<string|null>(null),[edit,setEdit]=useState<Metadata|null>(null);
  const [columns,setColumns]=useState(4),[page,setPage]=useState(0);
  const catalog=useRef<HTMLElement>(null),dialog=useRef<HTMLDialogElement>(null),seq=useRef(0);
  const selected=data?.items.find(s=>s.reelId===selectedId);
  const visible=publicationPage(data?.items??[],page,columns);
  useEffect(()=>{
    const node=catalog.current;if(!node)return;
    const measure=()=>setColumns(publicationColumns(node.clientWidth));
    measure();const observer=new ResizeObserver(measure);observer.observe(node);
    return()=>observer.disconnect();
  },[]);
  useEffect(()=>{
    if(selectedId&&!dialog.current?.open)dialog.current?.showModal();
    if(!selectedId&&dialog.current?.open)dialog.current.close();
  },[selectedId]);
  async function refresh(){
    const n=++seq.current;setError('');setBusy(true);
    try{const value=await read(await fetch(root+'/publishing',{cache:'no-store'}));
      if(n===seq.current)setData(value);}
    catch(e){if(n===seq.current)setError(errorText(e));}
    finally{if(n===seq.current)setBusy(false);}
  }
  useEffect(()=>{void refresh();return()=>{seq.current++;};},[root]);
  function open(s:Short){setSelectedId(s.reelId);setEdit(null);setNotice('');setError('');}
  function close(){if(busy)return;if(edit&&!window.confirm('Discard unsaved metadata edits?'))return;
    setSelectedId(null);setEdit(null);setNotice('');setError('');}
  async function copy(value:string){
    try{await navigator.clipboard.writeText(value);setNotice('Copied.');setError('');}
    catch(e){setError('Copy failed. Select and copy the text manually.');}
  }
  async function save(m:Metadata,approve:boolean){
    if(!selected||busy)return;
    if(approve&&!window.confirm('Approve this exact metadata for manual publishing preparation? This does not publish the Short or approve channel eligibility.'))return;
    setBusy(true);setError('');setNotice('');const n=++seq.current;
    try{const value=await read(await directorMutation(root+'/'+selected.reelId+'/publishing',{
      method:'POST',headers:{'Content-Type':'application/json'},
      body:JSON.stringify({verticalSha256:selected.verticalSha256,expectedRevision:m.revision,title:m.title,description:m.description,
        hashtags:m.hashtags,priority:m.priority,launchDay:m.launchDay,approve,confirm:true})}));
      if(n===seq.current){setData(value);setEdit(null);setNotice(approve?'Metadata approved.':'Draft saved.');}}
    catch(e){if(n===seq.current)setError(errorText(e));}
    finally{if(n===seq.current)setBusy(false);}
  }
  const m=selected?.metadata;
  const complete=(x:Metadata)=>!!x.title.trim()&&!!x.description.trim()&&!!x.hashtags.trim()&&x.priority!==null&&x.launchDay!==null;
  const copyDescription=(x:Metadata)=>[x.description,x.hashtags].filter(Boolean).join('\n\n');
  return <section ref={catalog} className="shorts-publishing" aria-label="Shorts Publishing">
    <div className="reels-row"><h3>Shorts publishing</h3><div className="reels-actions">
      {data&&<span className="director-minimal-muted">{data.items.filter(s=>s.metadata.approved).length}/{data.items.length} metadata approved</span>}
      <button type="button" className="publishing-text-button" disabled={busy} onClick={()=>void refresh()}><RefreshCw size={15}/> Refresh</button>
    </div></div>
    {!selectedId&&error&&<p role="alert" className="director-minimal-error">{error}</p>}
    {!data&&!error&&<p className="director-minimal-muted">Loading locked Shorts…</p>}
    {data&&visible.count>1&&<div className="distribution-pagination">
      <button type="button" className="director-minimal-subtle" disabled={visible.index===0} onClick={()=>setPage(visible.index-1)}>Previous</button>
      <span>Page {visible.index+1} of {visible.count}</span>
      <button type="button" className="director-minimal-subtle" disabled={visible.index+1===visible.count} onClick={()=>setPage(visible.index+1)}>Next</button>
    </div>}
    {data&&<div className="distribution-publications" style={{gridTemplateColumns:'repeat('+columns+',minmax(0,1fr))'}}>
      {visible.items.map(s=><button type="button" key={s.reelId} className="distribution-publication short-publication" onClick={()=>open(s)} aria-label={'Open '+s.metadata.title}>
        <span className="short-publication-meta"><span className="distribution-publication-platform">YouTube Short · {duration(s.frames)}</span><span>{s.metadata.priority===null?'':String(s.metadata.priority).padStart(2,'0')}</span></span>
        <span className="distribution-catalog-title">{s.metadata.title}</span>
        <span className="distribution-catalog-description">{s.metadata.description||'Metadata not prepared.'}</span>
        <span className="distribution-catalog-link">{s.metadata.approved?'Approved':s.metadata.description?'Draft':'Needs metadata'} <span aria-hidden="true">→</span></span>
      </button>)}
      {!data.items.length&&<p className="director-minimal-muted">Lock a vertical V2 clip from the current Full Video first.</p>}
    </div>}
    <dialog ref={dialog} className="publishing-dialog distribution-dialog distribution-reader shorts-reader" aria-label="Short publishing details" onCancel={e=>{e.preventDefault();close();}}>
      {selected&&m&&<>
        <div className="distribution-reader-toolbar"><span className="distribution-publication-platform">YouTube Short · {duration(selected.frames)} · {m.approved?'Metadata approved':'Draft'}</span>
          <div className="distribution-actions">
            <a className="reels-download" href={selected.videoUrl+'&download=true'}><Download size={15}/> MP4</a>
            <button type="button" className="publishing-icon-button" disabled={busy} onClick={close} aria-label="Close Short"><X size={21}/></button>
          </div></div>
        {error&&<p role="alert" className="director-minimal-error">{error}</p>}
        {notice&&<p role="status" className="director-minimal-success">{notice}</p>}
        {edit?<div className="distribution-form">
          <label>YouTube title<input maxLength={100} value={edit.title} onChange={e=>setEdit({...edit,title:e.target.value})}/></label>
          <label>Description<textarea rows={5} maxLength={4500} value={edit.description} onChange={e=>setEdit({...edit,description:e.target.value})}/></label>
          <label>Hashtags<input maxLength={500} value={edit.hashtags} onChange={e=>setEdit({...edit,hashtags:e.target.value})}/></label>
          <div className="reels-cut-inputs"><label>Publishing order<input type="number" min={1} max={1000} value={edit.priority??''} onChange={e=>setEdit({...edit,priority:e.target.value===''?null:Number(e.target.value)})}/></label>
          <label>Days after Full Video launch<input type="number" min={0} max={365} value={edit.launchDay??''} onChange={e=>setEdit({...edit,launchDay:e.target.value===''?null:Number(e.target.value)})}/></label></div>
          <div className="distribution-actions"><button type="button" disabled={busy||!edit.title.trim()} className="director-minimal-primary" onClick={()=>void save(edit,false)}>Save draft</button>
          <button type="button" disabled={busy||!complete(edit)} className="director-minimal-subtle" onClick={()=>void save(edit,true)}><Check size={15}/> Approve metadata</button>
          <button type="button" disabled={busy} className="publishing-text-button" onClick={()=>setEdit(null)}>Cancel</button></div>
        </div>:<>
          <div className="distribution-publication-field"><div className="reels-row"><span className="distribution-publication-label">YouTube title</span><button type="button" className="publishing-text-button" onClick={()=>void copy(m.title)}><Copy size={15}/> Copy title</button></div><h3>{m.title}</h3></div>
          <div className="distribution-publication-field"><div className="reels-row"><span className="distribution-publication-label">Description & hashtags</span><button type="button" className="publishing-text-button" disabled={!m.description&&!m.hashtags} onClick={()=>void copy(copyDescription(m))}><Copy size={15}/> Copy description</button></div><p>{m.description||'Not prepared.'}</p>{m.hashtags&&<p className="short-hashtags">{m.hashtags}</p>}</div>
          <div className="distribution-publication-field"><span className="distribution-publication-label">Related video</span><p>{data?.relatedTitle}</p>
            {data?.publicVideoUrl?<a href={data.publicVideoUrl} target="_blank" rel="noreferrer">Recorded Full Video URL</a>:<span className="director-minimal-muted">Public link not recorded. Publish the Full Video first.</span>}
          </div>
          <div className="reels-cut-inputs"><div className="distribution-publication-field"><span className="distribution-publication-label">Publishing order</span><p>{m.priority??'Not planned'}</p></div><div className="distribution-publication-field"><span className="distribution-publication-label">Proposed schedule</span><p>{day(m.launchDay)}</p></div></div>
          <div className="distribution-actions"><button type="button" className="director-minimal-subtle" onClick={()=>{setEdit({...m});setNotice('');}}>Edit metadata</button>
            {!m.approved&&<button type="button" disabled={busy||!complete(m)} className="director-minimal-primary" onClick={()=>void save(m,true)}><Check size={15}/> Approve metadata</button>}</div>
          <details className="reels-other short-policy"><summary>Publishing checks</summary><p>Vertical V2 · 1080 × 1920 · up to 3 minutes. Check actual YouTube classification, rights and Content ID before release. Related Video requires Advanced Features and a public or unlisted target. Shorts description URLs are not clickable. Relative days are proposals; exact dates and times belong to the launch plan. Approval here does not publish anything.</p><a href="https://support.google.com/youtube/answer/14075157" target="_blank" rel="noreferrer">Related Video rules</a> · <a href="https://support.google.com/youtube/answer/15424877" target="_blank" rel="noreferrer">Shorts rules</a></details>
        </>}
      </>}
    </dialog>
  </section>;
}
