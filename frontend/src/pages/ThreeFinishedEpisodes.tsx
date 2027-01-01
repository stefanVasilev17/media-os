import {useState} from 'react';
import {Download} from 'lucide-react';
import '../styles/library.css';

type EpisodeKey='EP001'|'EP002'|'EP003';
type Props={episode:EpisodeKey};
const films=[
 {episode:'EP001' as const,title:'What Really Happens When You Click Login?',
  renderId:'904b3075-c5ee-49a3-9d3b-7d4a36f8fbf8',duration:'20:56'},
 {episode:'EP002' as const,title:'Why Login Fails Even When the Server Is Healthy',
  renderId:'56c2a4b7-8bc0-465b-baea-80fa3707e709',duration:'13:01'},
 {episode:'EP003' as const,title:'What Happens When One Database Is No Longer Enough?',
  renderId:'63827ce6-2ea8-4853-a61b-8549fe8db967',duration:'21:26'}
] as const;
export function ThreeFinishedEpisodes({episode}:Props){
 const [mediaError,setMediaError]=useState(false);
 const selected=films.find(x=>x.episode===episode)??films[0];
 const url='/api/v1/remotion/renders/'+selected.renderId+'/video';
 return <main className="media-os-page library">
   <nav aria-label="Finished episodes" className="library-nav">
     {films.map(f=><a key={f.episode} href={'#/library/'+f.episode}
       aria-current={f.episode===episode?'page':undefined}>{f.episode}</a>)}
   </nav>
   <h1>{selected.title}</h1>
   <video key={selected.renderId} controls playsInline preload="metadata" src={url}
     onError={()=>setMediaError(true)} onLoadedData={()=>setMediaError(false)}
     aria-label={selected.episode+' full video'}/>
   {mediaError&&<p role="alert" className="library-error">The video could not load. Reload the page or sign in again.</p>}
   <p className="library-meta"><span>{selected.duration}</span>
     <a href={url} download={selected.episode+'.mp4'}><Download size={16} aria-hidden="true"/> Download MP4</a></p>
 </main>;
}
