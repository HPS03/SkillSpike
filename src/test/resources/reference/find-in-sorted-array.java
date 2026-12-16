import java.util.*; import java.io.*;
public class Main { public static void main(String[] args) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  int[] x = new int[n]; for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());
  int t = Integer.parseInt(br.readLine().trim()); int lo = 0, hi = n - 1, ans = -1;
  while (lo <= hi) { int m = (lo + hi) >>> 1; if (x[m] == t) { ans = m; break; } if (x[m] < t) lo = m + 1; else hi = m - 1; }
  System.out.println(ans);
}}
