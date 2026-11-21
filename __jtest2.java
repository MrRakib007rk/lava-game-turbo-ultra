import java.io.*;
public class __jtest2 {
  static void probe(String p) {
    File f = new File(p);
    System.out.println(p + " -> exists=" + f.exists() + " dir=" + f.isDirectory() + " canWrite=" + f.canWrite() + " canRead=" + f.canRead());
  }
  public static void main(String[] a) {
    probe("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard");
    probe("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/LavaGamingDashboard");
    probe("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/.gradle-home");
    probe("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/LavaGamingDashboard/app");
    probe("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/LavaGamingDashboard/build");
    probe(System.getProperty("java.io.tmpdir"));
  }
}