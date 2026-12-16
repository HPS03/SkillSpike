import java.util.*; import java.io.*;
public class Main {
  static class Node { int val; Node next; Node(int v) { val = v; } }
  public static void main(String[] a) throws IOException {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    int n = Integer.parseInt(br.readLine().trim()); String line = br.readLine();
    StringTokenizer st = new StringTokenizer(line == null ? "" : line);
    Node d = new Node(0), t = d; for (int i = 0; i < n; i++) { t.next = new Node(Integer.parseInt(st.nextToken())); t = t.next; }
    Node prev = null, cur = d.next; while (cur != null) { Node nx = cur.next; cur.next = prev; prev = cur; cur = nx; }
    StringBuilder sb = new StringBuilder(); for (Node c = prev; c != null; c = c.next) { if (sb.length() > 0) sb.append(' '); sb.append(c.val); }
    System.out.println(sb);
  }
}
