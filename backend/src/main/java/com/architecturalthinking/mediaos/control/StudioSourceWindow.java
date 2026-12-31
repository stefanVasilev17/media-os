package com.architecturalthinking.mediaos.control;

import java.util.*;

/** Read-only, deterministic source pagination. No access to files, network or task grants. */
final class StudioSourceWindow {
    private StudioSourceWindow(){}
    private static final int WINDOW_LINES=120, WINDOW_CHARS=3500;

    static Map<String,Object> read(String path,String digest,String content,String start){
        if(start==null||!start.matches("[1-9][0-9]{0,6}")||content==null)
            throw new IllegalArgumentException("Invalid source window");
        int first=Integer.parseInt(start);
        String[] lines=content.split("\n",-1);
        if(first>lines.length)throw new IllegalArgumentException("Source line out of range");
        var selected=new ArrayList<String>();
        int used=0,cursor=first-1;
        while(cursor<lines.length&&selected.size()<WINDOW_LINES){
            String line=lines[cursor];
            int separator=selected.isEmpty()?0:1;
            if(line.length()>WINDOW_CHARS-used-separator)break;
            selected.add(line);used+=line.length()+separator;cursor++;
        }
        var result=new LinkedHashMap<String,Object>();
        result.put("path",path);result.put("digest",digest);result.put("totalLines",lines.length);
        result.put("firstLine",first);result.put("lastLine",cursor);
        result.put("lines",List.copyOf(selected));
        result.put("status",selected.isEmpty()?"LINE_TOO_LONG":"RETURNED");
        // Always make progress; signal a skipped oversized line explicitly.
        result.put("nextLine",cursor>=lines.length?0:selected.isEmpty()?(first<lines.length?first+1:0):cursor+1);
        return Collections.unmodifiableMap(result);
    }
}
