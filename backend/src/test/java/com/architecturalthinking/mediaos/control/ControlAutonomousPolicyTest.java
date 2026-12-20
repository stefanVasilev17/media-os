package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ControlAutonomousPolicyTest {
    @Test void deterministicPlanValidationAllowsOrderedDependencyAwareDecomposition(){
        String javaPath="backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Scoped.java";
        String frontPath="frontend/src/styles/controlCenter.css";
        var catalog=java.util.List.of(javaPath,frontPath);
        String example=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","java","instruction","Add a bounded helper and document its return contract","paths",java.util.List.of(javaPath),"dependsOn",java.util.List.of()),
                java.util.Map.of("role","frontend","instruction","Use the verified helper contract in the existing UI","paths",java.util.List.of(frontPath),"dependsOn",java.util.List.of("java")))));
        var validated=ControlAutonomousPolicy.plan(example,catalog,2);
        assertEquals(java.util.List.of("java","frontend"),validated.stream().map(ControlAutonomousPolicy.Assignment::role).toList());
        assertEquals(java.util.List.of("java"),validated.get(1).dependsOn());
        assertEquals(validated,ControlAutonomousPolicy.plan(ControlAutonomousPolicy.planJson(validated),catalog,2));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(example,catalog,4));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(example,catalog,1));
        String outOfRole=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","java","instruction","Edit UI","paths",java.util.List.of(frontPath),"dependsOn",java.util.List.of()))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(outOfRole,catalog,1));
        String forwardDependency=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","java","instruction","Implement helper","paths",java.util.List.of(javaPath),"dependsOn",java.util.List.of("frontend")),
                java.util.Map.of("role","frontend","instruction","Use helper","paths",java.util.List.of(frontPath),"dependsOn",java.util.List.of()))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(forwardDependency,catalog,2));
        String noImplementation=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","security","instruction","Review risk","paths",java.util.List.of(javaPath),"dependsOn",java.util.List.of()))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(noImplementation,catalog,1));
        String emptyPaths=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","java","instruction","Implement helper","paths",java.util.List.of(),"dependsOn",java.util.List.of()))));
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.plan(emptyPaths,catalog,1));
        String testPath="backend/src/test/java/com/architecturalthinking/mediaos/control/extension/ScopedTest.java";
        String overlapping=ControlAutonomousPolicy.json(java.util.Map.of("assignments",java.util.List.of(
                java.util.Map.of("role","java","instruction","Propose helper tests","paths",java.util.List.of(testPath),"dependsOn",java.util.List.of()),
                java.util.Map.of("role","test","instruction","Propose matching test","paths",java.util.List.of(testPath),"dependsOn",java.util.List.of("java")))));
        var overlapPlan=ControlAutonomousPolicy.plan(overlapping,java.util.List.of(testPath),2);
        var first=new ControlAutonomousPolicy.Change("java",testPath,"class First {}",null);
        var second=new ControlAutonomousPolicy.Change("test",testPath,"class Second {}",null);
        assertEquals(2,overlapPlan.size());
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.combine(java.util.List.of(first,second)),"Duplicate path changes from different stages cannot consolidate into a candidate");
    }

    @Test void dependencyHandoffRejectsSilentTruncationAndMissingResults() {
        String result=ControlAutonomousPolicy.json(java.util.Map.of("handoff","verified prerequisite"));
        assertEquals("java: verified prerequisite", ControlAutonomousPolicy.dependencyContext("java", result, 4000));
        String boundary=ControlAutonomousPolicy.json(java.util.Map.of("handoff","x".repeat(2000-"frontend: ".length())));
        assertEquals(2000, ControlAutonomousPolicy.dependencyContext("frontend", boundary, 2000).length());
        String tooLarge=ControlAutonomousPolicy.json(java.util.Map.of("handoff","x".repeat(2001-"frontend: ".length())));
        assertThrows(IllegalArgumentException.class,
                () -> ControlAutonomousPolicy.dependencyContext("frontend", tooLarge, 2000));
        assertThrows(IllegalArgumentException.class,
                () -> ControlAutonomousPolicy.dependencyContext("java", null, 4000));
        assertThrows(IllegalArgumentException.class,
                () -> ControlAutonomousPolicy.dependencyContext(" ", result, 4000));
        assertThrows(IllegalArgumentException.class,
                () -> ControlAutonomousPolicy.dependencyContext("java", "not-json", 4000));
        assertNull(ControlAutonomousPolicy.handoffFromResult("{\"handoff\":\"ok\",\"handoff\":\"tampered\"}"));
    }
}
