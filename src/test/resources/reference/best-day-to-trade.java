import java.util.*; import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  int lo = Integer.MAX_VALUE, best = 0;
  for (int i = 0; i < n; i++) { int p = Integer.parseInt(st.nextToken()); lo = Math.min(lo, p); best = Math.max(best, p - lo); }
  System.out.println(best);
}}
