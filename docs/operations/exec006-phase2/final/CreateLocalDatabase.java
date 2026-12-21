import java.sql.*;
class CreateLocalDatabase {
 public static void main(String[] args) throws Exception {
   try(var c=DriverManager.getConnection("jdbc:postgresql://127.0.0.1:55449/postgres","media_os","media_os");var s=c.createStatement()) {
      s.execute("CREATE DATABASE mediaos_unified_ci");
      s.execute("CREATE DATABASE mediaos_exec006");
   }
 }
}
