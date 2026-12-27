package com.architecturalthinking.mediaos.control;

import java.util.*;

final class UniversalSceneTimingChecks {
    static int run(){
        var first=Map.<String,Object>of("beatId","beat-1","anchor","first words","startFrame",3,"endFrame",20);
        var second=Map.<String,Object>of("beatId","beat-2","anchor","next words","startFrame",20,"endFrame",40);
        var timing=UniversalSceneTiming.fromFactory(40,List.of(first,second));
        int passed=0;
        if(timing.cues().getFirst().endFrame()!=19)throw new AssertionError();passed++;
        if(timing.cues().getLast().endFrame()!=39)throw new AssertionError();passed++;
        if(!timing.ids().equals(Set.of("beat-1","beat-2")))throw new AssertionError();passed++;
        if(!timing.permits("beat-1",3,19))throw new AssertionError();passed++;
        if(timing.permits("beat-1",3,20)||timing.permits("beat-2",19,25)||timing.permits("fake",3,4))throw new AssertionError();passed++;
        for(Object raw:List.of(List.of(first),List.of(second,first),List.of(first,first),List.of(first,Map.of("beatId","beat-2","anchor","next","startFrame",21,"endFrame",40)),List.of(first,Map.of("beatId","beat-2","anchor","next","startFrame",20.5,"endFrame",40)))){
            try{UniversalSceneTiming.fromFactory(40,raw);throw new AssertionError("Invalid cue accepted");}
            catch(IllegalArgumentException ex){passed++;}
        }
        return passed;
    }
    public static void main(String[] args){System.out.println("UniversalSceneTimingChecks PASS "+run());}
}
