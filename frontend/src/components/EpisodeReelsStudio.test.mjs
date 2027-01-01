import {describe,it,expect} from 'vitest';
import {readFileSync} from 'node:fs';
const studio=readFileSync(new URL('./EpisodeReelsStudio.tsx',import.meta.url),'utf8');
const page=readFileSync(new URL('../pages/DirectorQuietEpisodePage.tsx',import.meta.url),'utf8');
describe('Direct Reels Studio',()=>{
  it('uses the existing content-first workspace, no nested menu',()=>{
    expect(page).toContain('<EpisodeReelsStudio key={packageId} packageId={packageId}/>');
    expect(page).toContain("['REELS','Reels']");
    expect(studio).toContain('Recommended cuts');
    expect(studio).toContain('Other SHOTs to review');
    expect(studio).toContain('Minimum 3, cut from the Full Video in 16:9.');
    expect(studio).not.toContain('localStorage');
  });
  it('previews source intervals but only exports and locks actual verified clips',()=>{
    expect(studio).toContain('not exported yet');
    expect(studio).toContain('masterSha256:data.master.sha256');
    expect(studio).toContain('startFrame:s.startFrame,endFrame:s.endFrame');
    expect(studio).toContain("r.state==='READY'&&!old");
    expect(studio).toContain("r.state==='LOCKED'");
    expect(studio).toContain('?download=true');
    expect(studio).toContain('For YouTube Shorts, use Vertical packaging');
    expect(studio).toContain('No new animation, voice, or aspect-ratio change');
  });
});
const vertical=readFileSync(new URL('./VerticalReelsPanel.tsx',import.meta.url),'utf8');
describe('AT Vertical V1',()=>{it('keeps original and technical packaging separate with explicit consent and actual review',()=>{expect(studio).toContain('<VerticalReelsPanel root={root} sources={current}/>');expect(vertical).toContain("s.state==='LOCKED'");expect(vertical).toContain('directorMutation');expect(vertical).toContain('window.confirm');expect(vertical).toContain("r?.state==='READY'");expect(vertical).toContain("r?.state==='LOCKED'");expect(vertical).toContain('1080 × 1920');});});

 it('selects only V2 while preserving earlier previews',()=>{expect(vertical).toContain('AT_VERTICAL_V2');expect(vertical).toContain('v.templateVersion===VERSION');expect(vertical).toContain('Earlier packaging');});

const shorts=readFileSync(new URL('./ShortsPublishingPanel.tsx',import.meta.url),'utf8');
describe('Shorts publishing',()=>{
  it('uses the existing Reels tab and keeps the catalog compact with an isolated reader',()=>{
    expect(studio).toContain('<ShortsPublishingPanel root={root}/>');
    expect(shorts).toContain('publicationPage(data?.items??[],page,columns)');
    expect(shorts).toContain('<dialog');expect(shorts).toContain('Copy title');expect(shorts).toContain('Copy description');
    expect(shorts).toContain('directorMutation');expect(shorts).toContain('expectedRevision:m.revision');
    expect(shorts).toContain('verticalSha256:selected.verticalSha256');expect(shorts).not.toContain('localStorage');
    expect(shorts).not.toContain('/vertical/package');expect(shorts).not.toContain('/extract');
    expect(shorts).toContain('Public link not recorded');expect(shorts).toContain('does not publish');
  });
  it('shows the active V2 template in the packaging header',()=>{
    expect(vertical).toContain('AT Vertical V2 · 1080 × 1920');expect(vertical).not.toContain('AT Vertical V1 · 1080');
  });
});
