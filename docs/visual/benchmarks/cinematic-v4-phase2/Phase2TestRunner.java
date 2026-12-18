import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.engine.JupiterTestEngine;
import org.junit.platform.engine.*;
import org.junit.platform.engine.discovery.DiscoverySelectors;

public class Phase2TestRunner {
    public static void main(String[] args) {
        List<DiscoverySelector> selectors = Arrays.stream(args).map(DiscoverySelectors::selectClass)
                .map(DiscoverySelector.class::cast).toList();
        ConfigurationParameters configuration=new ConfigurationParameters() {
            public Optional<String> get(String k){return Optional.empty();}
            public Optional<Boolean> getBoolean(String k){return Optional.empty();}
            public int size(){return 0;}
            public Set<String> keySet(){return Set.of();}
        };
        var provider=new org.junit.platform.engine.reporting.OutputDirectoryProvider(){
            public java.nio.file.Path getRootDirectory(){return java.nio.file.Path.of("target/phase2-test-output");}
            public java.nio.file.Path createOutputDirectory(TestDescriptor d) throws java.io.IOException {
                return java.nio.file.Files.createDirectories(getRootDirectory().resolve(Integer.toHexString(d.getUniqueId().hashCode())));
            }
        };
        EngineDiscoveryRequest request=new EngineDiscoveryRequest(){
            public <T extends DiscoverySelector> List<T> getSelectorsByType(Class<T> t){
                return selectors.stream().filter(t::isInstance).map(t::cast).toList();
            }
            public <T extends DiscoveryFilter<?>> List<T> getFiltersByType(Class<T> t){return List.of();}
            public ConfigurationParameters getConfigurationParameters(){return configuration;}
            public org.junit.platform.engine.reporting.OutputDirectoryProvider getOutputDirectoryProvider(){return provider;}
        };
        var engine=new JupiterTestEngine();
        TestDescriptor root=engine.discover(request,UniqueId.forEngine(engine.getId()));
        AtomicInteger passed=new AtomicInteger(), failed=new AtomicInteger(), skipped=new AtomicInteger(), aborted=new AtomicInteger(), containerFailures=new AtomicInteger();
        engine.execute(ExecutionRequest.create(root,new EngineExecutionListener(){
            public void executionSkipped(TestDescriptor d,String reason) {
                if(d.isTest()){skipped.incrementAndGet(); System.out.println("SKIP "+d.getUniqueId()+" "+reason);}
                else System.out.println("SKIPPED_CONTAINER "+d.getUniqueId()+" "+reason);
            }
            public void executionFinished(TestDescriptor d,TestExecutionResult r) {
                if(d.isTest()) {
                    switch(r.getStatus()) {
                        case SUCCESSFUL -> passed.incrementAndGet();
                        case FAILED -> failed.incrementAndGet();
                        case ABORTED -> aborted.incrementAndGet();
                    }
                    System.out.println(r.getStatus()+" "+d.getUniqueId());
                } else if(r.getStatus()==TestExecutionResult.Status.FAILED) {
                    containerFailures.incrementAndGet();
                    System.out.println("FAILED_CONTAINER "+d.getUniqueId());
                }
                if(r.getStatus()==TestExecutionResult.Status.FAILED)r.getThrowable().ifPresent(t->t.printStackTrace(System.out));
            }
        },configuration,provider));
        System.out.printf("PASS=%d FAIL=%d SKIP=%d ABORT=%d CONTAINER_FAIL=%d%n",passed.get(),failed.get(),skipped.get(),aborted.get(),containerFailures.get());
        if(failed.get()+containerFailures.get()>0||passed.get()==0)System.exit(1);
    }
}
