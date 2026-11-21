public class __jtest {
  public static void main(String[] a) throws Exception {
    java.io.File d = new java.io.File("C:/Users/Rakib_RK007/Downloads/LavaGamingDashboard/LavaGamingDashboard");
    System.out.println("exists=" + d.exists() + " isDir=" + d.isDirectory() + " canWrite=" + d.canWrite());
    java.io.File f = new java.io.File(d, "__jprobe__.txt");
    System.out.println("create=" + f.createNewFile());
    System.out.println("delete=" + f.delete());
    System.out.println("user.dir=" + System.getProperty("user.dir"));
  }
}