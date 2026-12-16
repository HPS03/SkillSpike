import java.util.*; import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  long best = Long.MIN_VALUE, cur = 0;
  for (int i = 0; i < n; i++) { long v = Long.parseLong(st.nextToken()); cur = Math.max(v, cur + v); best = Math.max(best, cur); }
  System.out.println(best);
}}
