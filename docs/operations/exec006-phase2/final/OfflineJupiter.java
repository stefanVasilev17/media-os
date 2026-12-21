import java.util.*;
import org.junit.platform.engine.*;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.jupiter.engine.JupiterTestEngine;
class OfflineJupiter {
 public static void main(String[] args) {
  var config=new ConfigurationParameters(){
    public Optional<String> get(String k){return Optional.empty();}
    public Optional<Boolean> getBoolean(String k){return Optional.empty();}
    public int size(){return 0;}
    public Set<String> keySet(){return Set.of();}
  };
  List<DiscoverySelector> selectors=Arrays.stream(args).map(DiscoverySelectors::selectClass).map(x->(DiscoverySelector)x).toList();
  var output=new org.junit.platform.engine.reporting.OutputDirectoryProvider(){
   public java.nio.file.Path getRootDirectory(){return java.nio.file.Path.of("target/offline-junit-output");}
   public java.nio.file.Path createOutputDirectory(TestDescriptor d) throws java.io.IOException {return java.nio.file.Files.createDirectories(getRootDirectory().resolve(Integer.toHexString(d.getUniqueId().hashCode())));}
  };
  var req=new EngineDiscoveryRequest(){
   public org.junit.platform.engine.reporting.OutputDirectoryProvider getOutputDirectoryProvider(){return output;}
   public <T extends DiscoverySelector> List<T> getSelectorsByType(Class<T> t){return selectors.stream().filter(t::isInstance).map(t::cast).toList();}
   public <T extends DiscoveryFilter<?>> List<T> getFiltersByType(Class<T> t){return List.of();}
   public ConfigurationParameters getConfigurationParameters(){return config;}
  };
  var engine=new JupiterTestEngine();var root=engine.discover(req,UniqueId.forEngine(engine.getId()));
  int[] count=new int[3];
  var listener=new EngineExecutionListener(){
   public void executionSkipped(TestDescriptor d,String why){System.out.println("SKIP "+d.getDisplayName()+" "+why);count[2]++;}
   public void executionFinished(TestDescriptor d,TestExecutionResult r){
     if(r.getStatus()==TestExecutionResult.Status.FAILED){count[1]++;System.out.println("FAIL "+d.getDisplayName());r.getThrowable().ifPresent(Throwable::printStackTrace);}
     else if(d.isTest()){count[0]++;System.out.println("PASS "+d.getDisplayName());}
   }
  };
  engine.execute(ExecutionRequest.create(root,listener,config,output));
  System.out.printf("RESULT pass=%d fail=%d skip=%d%n",count[0],count[1],count[2]);
  if(count[1]>0||count[0]==0)System.exit(1);
 }
}
