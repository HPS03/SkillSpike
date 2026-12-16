import java.util.*; import java.io.*;
public class Main {
  static class T { int v; T l, r; T(int v) { this.v = v; } }
  public static void main(String[] a) throws IOException {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    int k = Integer.parseInt(br.readLine().trim()); String line = br.readLine();
    String[] t = (line == null || k == 0) ? new String[0] : line.trim().split("\\s+");
    T root = null;
    if (k > 0 && !t[0].equals("null")) {
      root = new T(Integer.parseInt(t[0])); ArrayDeque<T> q = new ArrayDeque<>(); q.add(root); int i = 1;
      while (!q.isEmpty() && i < t.length) { T c = q.poll();
        if (i < t.length && !t[i].equals("null")) { c.l = new T(Integer.parseInt(t[i])); q.add(c.l); } i++;
        if (i < t.length && !t[i].equals("null")) { c.r = new T(Integer.parseInt(t[i])); q.add(c.r); } i++; }
    }
    StringBuilder sb = new StringBuilder(); ArrayDeque<T> st = new ArrayDeque<>(); T cur = root;
    while (cur != null || !st.isEmpty()) { while (cur != null) { st.push(cur); cur = cur.l; } cur = st.pop();
      if (sb.length() > 0) sb.append(' '); sb.append(cur.v); cur = cur.r; }
    System.out.println(sb);
  }
}
